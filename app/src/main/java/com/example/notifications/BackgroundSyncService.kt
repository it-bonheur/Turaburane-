package com.example.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.calls.CallForegroundService
import com.example.data.CallSession
import com.example.data.NotificationItem
import com.example.data.SettingsStore
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

/**
 * Lightweight background foreground service that keeps Turaburane listening for
 * incoming notifications (including messages and re-ups) and incoming calls
 * while the user is outside the app.
 */
class BackgroundSyncService : Service() {

    private var notifRegistration: ListenerRegistration? = null
    private var callRegistration: ListenerRegistration? = null
    private var activeUid: String? = null
    private var notifBaselineReady = false
    private val alertedNotifIds = mutableSetOf<String>()
    private val alertedCallIds = mutableSetOf<String>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel(this)
        when (intent?.action) {
            ACTION_STOP -> {
                detachListeners()
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val uid = FirebaseAuth.getInstance().currentUser?.uid
                if (uid.isNullOrBlank()) {
                    detachListeners()
                    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                promoteToForeground(buildNotification())
                if (activeUid != uid) {
                    detachListeners()
                    activeUid = uid
                    notifBaselineReady = false
                    alertedNotifIds.clear()
                    alertedCallIds.clear()
                    attachListeners(uid)
                }
            }
        }
        return START_STICKY
    }

    private fun attachListeners(uid: String) {
        val db = FirebaseFirestore.getInstance()
        val settingsStore = SettingsStore(applicationContext)

        notifRegistration = db.collection("userProfiles")
            .document(uid)
            .collection("notifications")
            .addSnapshotListener { snap, error ->
                if (error != null || snap == null) return@addSnapshotListener
                val items = snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            NotificationItem::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.copy(id = doc.id)
                    }.getOrNull()
                }
                if (!notifBaselineReady) {
                    items.forEach { if (it.id.isNotBlank()) alertedNotifIds.add(it.id) }
                    notifBaselineReady = true
                    return@addSnapshotListener
                }
                val settings = settingsStore.settings.value
                items.forEach { item ->
                    if (item.id.isNotBlank() &&
                        !item.seen &&
                        item.actorId != uid &&
                        alertedNotifIds.add(item.id)
                    ) {
                        TuraburaneNotifier.showDeviceNotification(applicationContext, item, settings)
                    }
                }
            }

        callRegistration = db.collection("calls")
            .whereArrayContains("participantIds", uid)
            .whereEqualTo("status", "ringing")
            .addSnapshotListener { snap, error ->
                if (error != null || snap == null) return@addSnapshotListener
                snap.documents.forEach { doc ->
                    val call = runCatching {
                        doc.toObject(
                            CallSession::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.copy(id = doc.id)
                    }.getOrNull() ?: return@forEach
                    val cid = call.callId.ifBlank { call.id }
                    if (call.calleeId == uid && cid.isNotBlank() && alertedCallIds.add(cid)) {
                        CallForegroundService.showIncoming(
                            context = applicationContext,
                            callId = cid,
                            peerName = call.callerName.ifBlank { "Turaburane" },
                            peerAvatar = call.callerAvatar,
                            isVideo = call.isVideo()
                        )
                    }
                }
            }
    }

    private fun detachListeners() {
        notifRegistration?.remove()
        notifRegistration = null
        callRegistration?.remove()
        callRegistration = null
        activeUid = null
    }

    private fun promoteToForeground(notification: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to promote BackgroundSyncService to foreground", e)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            5101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_turaburane)
            .setContentTitle(getString(R.string.bg_sync_notif_title))
            .setContentText(getString(R.string.bg_sync_notif_text))
            .setContentIntent(openPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .build()
    }

    override fun onDestroy() {
        detachListeners()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "BackgroundSyncService"
        private const val CHANNEL_ID = "turaburane_bg_sync_v1"
        private const val NOTIFICATION_ID = 920_001

        private const val ACTION_START = "com.example.notifications.BG_SYNC_START"
        private const val ACTION_STOP = "com.example.notifications.BG_SYNC_STOP"

        fun start(context: Context) {
            val intent = Intent(context, BackgroundSyncService::class.java).apply {
                action = ACTION_START
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to start BackgroundSyncService", e)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, BackgroundSyncService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
                try {
                    context.stopService(Intent(context, BackgroundSyncService::class.java))
                } catch (_: Exception) {
                }
            }
        }

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(NotificationManager::class.java) ?: return
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        context.getString(R.string.bg_sync_channel_name),
                        NotificationManager.IMPORTANCE_MIN
                    ).apply {
                        setShowBadge(false)
                        setSound(null, null)
                        enableVibration(false)
                        lockscreenVisibility = Notification.VISIBILITY_SECRET
                    }
                    nm.createNotificationChannel(channel)
                }
            }
        }
    }
}
