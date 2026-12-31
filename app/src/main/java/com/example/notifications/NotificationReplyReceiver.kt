package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import com.example.R
import com.example.auth.AccountSessionManager
import com.example.data.AccountStore
import com.example.data.TuraburaneRepository
import com.example.data.UserProfile
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Handles inline "Reply" actions submitted directly from Android message notifications.
 */
class NotificationReplyReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != TuraburaneNotifier.ACTION_REPLY) return
        val replyText = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(TuraburaneNotifier.KEY_TEXT_REPLY)
            ?.toString()
            ?.trim()
            .orEmpty()
        val otherUserId = intent.getStringExtra(TuraburaneNotifier.EXTRA_ACTOR_ID).orEmpty()
        val otherUsername = intent.getStringExtra(TuraburaneNotifier.EXTRA_ACTOR_NAME).orEmpty()
        val otherAvatar = intent.getStringExtra(TuraburaneNotifier.EXTRA_ACTOR_AVATAR).orEmpty()
        val notificationId = intent.getIntExtra(TuraburaneNotifier.EXTRA_NOTIFICATION_ID, 0)

        if (replyText.isBlank() || otherUserId.isBlank()) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val accountStore = AccountStore(appContext)
                val resolved = AccountSessionManager.resolveStartupSession(
                    context = appContext,
                    savedAccounts = accountStore.accounts.value,
                    preferredActiveUid = accountStore.activeUid.value
                ) ?: return@launch
                val slotName = resolved.first
                val dbId = appContext.getString(R.string.firestore_database_id)
                val auth = AccountSessionManager.authForSlot(appContext, slotName)
                val user = auth.currentUser
                if (user != null) {
                    val db = AccountSessionManager.firestoreForSlot(appContext, slotName, dbId)
                    val snap = runCatching {
                        db.collection("userProfiles").document(user.uid).get().await()
                    }.getOrNull()
                    val senderProfile = snap?.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserProfile(
                        id = user.uid,
                        userId = user.uid,
                        username = user.displayName?.ifBlank { "member" } ?: "member",
                        displayName = user.displayName.orEmpty(),
                        avatarData = user.photoUrl?.toString().orEmpty()
                    )
                    val repo = TuraburaneRepository(db, auth)
                    repo.sendDirectMessage(
                        sender = senderProfile,
                        otherUserId = otherUserId,
                        otherUsername = otherUsername.ifBlank { "member" },
                        otherAvatar = otherAvatar,
                        text = replyText
                    )

                    if (notificationId != 0 && TuraburaneNotifier.hasNotificationPermission(appContext)) {
                        val me = Person.Builder().setName("You").setKey(user.uid).build()
                        val updated = NotificationCompat.Builder(appContext, TuraburaneNotifier.CHANNEL_MESSAGES)
                            .setSmallIcon(R.drawable.ic_stat_turaburane)
                            .setColor(android.graphics.Color.BLACK)
                            .setContentTitle(otherUsername.ifBlank { "Direct" })
                            .setContentText("You: $replyText")
                            .setStyle(
                                NotificationCompat.MessagingStyle(me)
                                    .addMessage(replyText, System.currentTimeMillis(), me)
                            )
                            .setAutoCancel(true)
                            .setOnlyAlertOnce(true)
                            .setTimeoutAfter(3_000L)
                            .build()
                        try {
                            NotificationManagerCompat.from(appContext).notify(notificationId, updated)
                        } catch (_: SecurityException) {
                        }
                    }
                }
            } catch (_: Exception) {
                // Keep notification intact if reply failed due to offline/auth state
            } finally {
                pendingResult.finish()
            }
        }
    }
}
