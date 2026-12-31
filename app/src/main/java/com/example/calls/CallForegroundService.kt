package com.example.calls

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Base64
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.notifications.TuraburaneNotifier

/**
 * Foreground VoIP service that keeps real-time audio/video calls alive when users switch
 * to other apps or lock the screen, and displays authentic Android CallStyle heads-up &
 * full-screen dialer notifications like Instagram / WhatsApp / Phone.
 */
class CallForegroundService : Service() {

    private var ringtone: Ringtone? = null
    private var isVibrating = false
    private var currentCallId: String = ""
    private var currentMode: String = MODE_NONE

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        ensureCallChannels(this)

        when (intent.action) {
            ACTION_STOP_RINGTONE -> {
                stopRingingEffects()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                stopRingingEffects()
                cancelNotification()
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SHOW_INCOMING, ACTION_SHOW_ONGOING -> {
                val callId = intent.getStringExtra(EXTRA_CALL_ID).orEmpty()
                val peerName = intent.getStringExtra(EXTRA_PEER_NAME).orEmpty().ifBlank { "Turaburane" }
                val peerAvatar = intent.getStringExtra(EXTRA_PEER_AVATAR).orEmpty()
                val isVideo = intent.getBooleanExtra(EXTRA_IS_VIDEO, false)
                val isMuted = intent.getBooleanExtra(EXTRA_IS_MUTED, false)
                val startedAtEpochMs = intent.getLongExtra(EXTRA_STARTED_AT_MS, 0L)
                val isIncoming = intent.action == ACTION_SHOW_INCOMING

                currentCallId = callId
                currentMode = if (isIncoming) MODE_INCOMING else MODE_ONGOING
                if (!isIncoming) {
                    stopRingingEffects()
                }

                val notification = buildCallNotification(
                    callId = callId,
                    peerName = peerName,
                    peerAvatar = peerAvatar,
                    isVideo = isVideo,
                    isIncoming = isIncoming,
                    isMuted = isMuted,
                    startedAtEpochMs = startedAtEpochMs
                )

                val fgsType = computeAllowedForegroundServiceType(this, isVideo, isIncoming)
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
                    } else {
                        startForeground(NOTIFICATION_ID, notification)
                    }
                } catch (e: SecurityException) {
                    Log.w(TAG, "Foreground service type rejected ($fgsType), falling back to notification", e)
                    try {
                        ServiceCompat.startForeground(
                            this,
                            NOTIFICATION_ID,
                            notification,
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST
                            } else {
                                0
                            }
                        )
                    } catch (inner: Exception) {
                        Log.w(TAG, "Fallback startForeground failed, posting standard notification", inner)
                        postStandardNotificationFallback(notification)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "startForeground failed", e)
                    postStandardNotificationFallback(notification)
                }

                if (isIncoming) {
                    startRingingEffects()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopRingingEffects()
        cancelNotification()
        super.onDestroy()
    }

    private fun postStandardNotificationFallback(notification: Notification) {
        try {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }

    private fun cancelNotification() {
        try {
            NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }

    private fun buildCallNotification(
        callId: String,
        peerName: String,
        peerAvatar: String,
        isVideo: Boolean,
        isIncoming: Boolean,
        isMuted: Boolean,
        startedAtEpochMs: Long
    ): Notification {
        val channelId = if (isIncoming) CHANNEL_CALLS_INCOMING else CHANNEL_CALLS_ONGOING
        val avatarBitmap = decodeCircularBitmap(peerAvatar)

        val personBuilder = Person.Builder()
            .setName(peerName)
            .setImportant(true)
        if (avatarBitmap != null) {
            personBuilder.setIcon(IconCompat.createWithBitmap(avatarBitmap))
        }
        val peerPerson = personBuilder.build()

        // Full-screen / tap intent opens straight into CallScreen over lock screen or external apps
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(TuraburaneNotifier.EXTRA_OPEN_ROUTE, TuraburaneNotifier.ROUTE_CALL)
            putExtra(TuraburaneNotifier.EXTRA_CALL_ID, callId)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN_CALL,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val acceptIntent = Intent(this, CallActionReceiver::class.java).apply {
            action = CallActionReceiver.ACTION_ACCEPT
            putExtra(EXTRA_CALL_ID, callId)
        }
        val acceptPendingIntent = PendingIntent.getBroadcast(
            this,
            REQ_ACCEPT,
            acceptIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineIntent = Intent(this, CallActionReceiver::class.java).apply {
            action = CallActionReceiver.ACTION_DECLINE
            putExtra(EXTRA_CALL_ID, callId)
        }
        val declinePendingIntent = PendingIntent.getBroadcast(
            this,
            REQ_DECLINE,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val hangUpIntent = Intent(this, CallActionReceiver::class.java).apply {
            action = CallActionReceiver.ACTION_HANGUP
            putExtra(EXTRA_CALL_ID, callId)
        }
        val hangUpPendingIntent = PendingIntent.getBroadcast(
            this,
            REQ_HANGUP,
            hangUpIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val muteIntent = Intent(this, CallActionReceiver::class.java).apply {
            action = CallActionReceiver.ACTION_TOGGLE_MUTE
            putExtra(EXTRA_CALL_ID, callId)
        }
        val mutePendingIntent = PendingIntent.getBroadcast(
            this,
            REQ_MUTE,
            muteIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = when {
            isIncoming && isVideo -> getString(R.string.call_incoming_video)
            isIncoming -> getString(R.string.call_incoming_audio)
            isVideo -> "${getString(R.string.call_video)} · ${getString(R.string.call_tap_to_return)}"
            else -> "${getString(R.string.call_audio)} · ${getString(R.string.call_tap_to_return)}"
        }

        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_stat_turaburane)
            .setColor(android.graphics.Color.BLACK)
            .setContentTitle(peerName)
            .setContentText(contentText)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(!isIncoming)
            .setPriority(
                if (isIncoming) NotificationCompat.PRIORITY_MAX
                else NotificationCompat.PRIORITY_HIGH
            )
            .setContentIntent(fullScreenPendingIntent)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        if (avatarBitmap != null) {
            builder.setLargeIcon(avatarBitmap)
        }

        if (isIncoming) {
            val callStyle = NotificationCompat.CallStyle.forIncomingCall(
                peerPerson,
                declinePendingIntent,
                acceptPendingIntent
            ).setIsVideo(isVideo)
            builder
                .setStyle(callStyle)
                .setFullScreenIntent(fullScreenPendingIntent, true)
                .setTimeoutAfter(60_000L)
        } else {
            val callStyle = NotificationCompat.CallStyle.forOngoingCall(
                peerPerson,
                hangUpPendingIntent
            ).setIsVideo(isVideo)
            builder
                .setStyle(callStyle)
                .addAction(
                    if (isMuted) android.R.drawable.ic_lock_silent_mode_off
                    else android.R.drawable.ic_btn_speak_now,
                    getString(if (isMuted) R.string.call_unmute else R.string.call_mute),
                    mutePendingIntent
                )
            if (startedAtEpochMs > 0L) {
                builder
                    .setWhen(startedAtEpochMs)
                    .setShowWhen(true)
                    .setUsesChronometer(true)
            }
        }

        return builder.build()
    }

    private fun startRingingEffects() {
        try {
            if (ringtone == null) {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ringtone = RingtoneManager.getRingtone(applicationContext, uri)?.apply {
                    audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        isLooping = true
                    }
                }
            }
            if (ringtone?.isPlaying != true) {
                ringtone?.play()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to play call ringtone", e)
        }

        try {
            if (!isVibrating) {
                val pattern = longArrayOf(0, 600, 600, 600)
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                if (vibrator?.hasVibrator() == true) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(pattern, 0)
                    }
                    isVibrating = true
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to vibrate for incoming call", e)
        }
    }

    private fun stopRingingEffects() {
        try {
            if (ringtone?.isPlaying == true) ringtone?.stop()
        } catch (_: Exception) {
        }
        ringtone = null

        if (isVibrating) {
            try {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                vibrator?.cancel()
            } catch (_: Exception) {
            }
            isVibrating = false
        }
    }

    private fun decodeCircularBitmap(raw: String): Bitmap? {
        if (raw.isBlank() || raw.startsWith("http://") || raw.startsWith("https://")) return null
        return try {
            val base64 = if (raw.contains(",")) raw.substringAfter(",") else raw
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val targetPx = 128
            var sample = 1
            while (bounds.outWidth / sample > targetPx * 2 || bounds.outHeight / sample > targetPx * 2) {
                sample *= 2
            }
            val decoded = BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return null
            val output = Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val radius = targetPx / 2f
            canvas.drawCircle(radius, radius, radius, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            val srcSize = minOf(decoded.width, decoded.height)
            val left = (decoded.width - srcSize) / 2
            val top = (decoded.height - srcSize) / 2
            canvas.drawBitmap(decoded, Rect(left, top, left + srcSize, top + srcSize), Rect(0, 0, targetPx, targetPx), paint)
            if (!decoded.isRecycled) decoded.recycle()
            output
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val TAG = "CallForegroundService"
        const val NOTIFICATION_ID = 910_001
        const val CHANNEL_CALLS_INCOMING = "turaburane_calls_incoming_v1"
        const val CHANNEL_CALLS_ONGOING = "turaburane_calls_ongoing_v1"

        const val ACTION_SHOW_INCOMING = "com.aistudio.turaburane.call.SHOW_INCOMING"
        const val ACTION_SHOW_ONGOING = "com.aistudio.turaburane.call.SHOW_ONGOING"
        const val ACTION_STOP_RINGTONE = "com.aistudio.turaburane.call.STOP_RINGTONE"
        const val ACTION_STOP = "com.aistudio.turaburane.call.STOP"

        const val EXTRA_CALL_ID = "call_id"
        const val EXTRA_PEER_NAME = "peer_name"
        const val EXTRA_PEER_AVATAR = "peer_avatar"
        const val EXTRA_IS_VIDEO = "is_video"
        const val EXTRA_IS_MUTED = "is_muted"
        const val EXTRA_STARTED_AT_MS = "started_at_ms"

        private const val MODE_NONE = "none"
        private const val MODE_INCOMING = "incoming"
        private const val MODE_ONGOING = "ongoing"

        private const val REQ_OPEN_CALL = 9101
        private const val REQ_ACCEPT = 9102
        private const val REQ_DECLINE = 9103
        private const val REQ_HANGUP = 9104
        private const val REQ_MUTE = 9105

        fun ensureCallChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val incomingChannel = NotificationChannel(
                CHANNEL_CALLS_INCOMING,
                context.getString(R.string.call_incoming_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.call_incoming_audio)
                setSound(
                    ringtoneUri,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 600, 600, 600)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
            }
            val ongoingChannel = NotificationChannel(
                CHANNEL_CALLS_ONGOING,
                context.getString(R.string.call_ongoing_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.call_ongoing_notification)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(false)
            }
            manager.createNotificationChannels(listOf(incomingChannel, ongoingChannel))
        }

        private fun computeAllowedForegroundServiceType(
            context: Context,
            isVideo: Boolean,
            isIncoming: Boolean
        ): Int {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return 0
            var type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
            } else {
                0
            }
            if (!isIncoming && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val hasMic = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                val hasCam = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (hasMic) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                if (isVideo && hasCam) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            }
            return type
        }

        fun showIncoming(
            context: Context,
            callId: String,
            peerName: String,
            peerAvatar: String,
            isVideo: Boolean
        ) {
            val intent = Intent(context, CallForegroundService::class.java).apply {
                action = ACTION_SHOW_INCOMING
                putExtra(EXTRA_CALL_ID, callId)
                putExtra(EXTRA_PEER_NAME, peerName)
                putExtra(EXTRA_PEER_AVATAR, peerAvatar.take(90_000))
                putExtra(EXTRA_IS_VIDEO, isVideo)
            }
            startSafely(context, intent)
        }

        fun showOngoing(
            context: Context,
            callId: String,
            peerName: String,
            peerAvatar: String,
            isVideo: Boolean,
            isMuted: Boolean,
            startedAtEpochMs: Long
        ) {
            val intent = Intent(context, CallForegroundService::class.java).apply {
                action = ACTION_SHOW_ONGOING
                putExtra(EXTRA_CALL_ID, callId)
                putExtra(EXTRA_PEER_NAME, peerName)
                putExtra(EXTRA_PEER_AVATAR, peerAvatar.take(90_000))
                putExtra(EXTRA_IS_VIDEO, isVideo)
                putExtra(EXTRA_IS_MUTED, isMuted)
                putExtra(EXTRA_STARTED_AT_MS, startedAtEpochMs)
            }
            startSafely(context, intent)
        }

        fun stopRingtoneOnly(context: Context) {
            val intent = Intent(context, CallForegroundService::class.java).apply {
                action = ACTION_STOP_RINGTONE
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, CallForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
                try {
                    context.stopService(Intent(context, CallForegroundService::class.java))
                } catch (_: Exception) {
                }
            }
        }

        private fun startSafely(context: Context, intent: Intent) {
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to start CallForegroundService", e)
            }
        }
    }
}
