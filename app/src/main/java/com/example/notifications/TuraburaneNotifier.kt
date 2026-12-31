package com.example.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StyleSpan
import android.util.Base64
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AppSettings
import com.example.data.MediaUtils
import com.example.data.NotificationItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL

object TuraburaneNotifier {

    const val CHANNEL_LIKES = "turaburane_likes_v2"
    const val CHANNEL_COMMENTS = "turaburane_comments_v2"
    const val CHANNEL_MESSAGES = "turaburane_messages_v2"
    const val CHANNEL_FOLLOWS = "turaburane_follows_v2"

    const val ACTION_REPLY = "com.example.notifications.ACTION_REPLY"
    const val KEY_TEXT_REPLY = "key_text_reply"
    const val EXTRA_NOTIFICATION_ID = "notification_id"

    private const val GROUP_ACTIVITY = "turaburane_activity_group"
    private const val SUMMARY_ID = 900_001

    const val EXTRA_OPEN_ROUTE = "open_route"
    const val EXTRA_POST_ID = "post_id"
    const val EXTRA_ACTOR_ID = "actor_id"
    const val EXTRA_ACTOR_NAME = "actor_name"
    const val EXTRA_ACTOR_AVATAR = "actor_avatar"
    const val EXTRA_CALL_ID = "call_id"

    const val ROUTE_NOTIFICATIONS = "notifications"
    const val ROUTE_CHAT = "chat"
    const val ROUTE_POST = "post"
    const val ROUTE_PROFILE = "profile"
    const val ROUTE_CALL = "call"

    private val notifierScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val avatarCache = object : LinkedHashMap<String, Bitmap>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean {
            return size > 24
        }
    }

    fun ensureChannels(context: Context) {
        com.example.calls.CallForegroundService.ensureCallChannels(context)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val vibrationPattern = longArrayOf(0, 140, 80, 140)

        fun buildChannel(id: String, name: String, desc: String): NotificationChannel {
            return NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH).apply {
                description = desc
                enableVibration(true)
                this.vibrationPattern = vibrationPattern
                enableLights(true)
                setSound(soundUri, audioAttributes)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(true)
            }
        }

        val channels = listOf(
            buildChannel(
                CHANNEL_LIKES,
                "Likes & reactions",
                "Real-time alerts when someone likes your posts, reels, or stories."
            ),
            buildChannel(
                CHANNEL_COMMENTS,
                "Comments & replies",
                "Real-time alerts when someone comments or replies to your story."
            ),
            buildChannel(
                CHANNEL_MESSAGES,
                "Messages & shares",
                "Real-time alerts when someone sends you a message or shares content."
            ),
            buildChannel(
                CHANNEL_FOLLOWS,
                "New followers",
                "Real-time alerts when someone starts following you."
            )
        )
        manager.createNotificationChannels(channels)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun shouldNotify(item: NotificationItem, settings: AppSettings): Boolean {
        return when (item.type) {
            "like", "reup" -> settings.notifyLikes
            "story_like" -> settings.notifyLikes && settings.notifyStories
            "comment" -> settings.notifyComments
            "story_reply" -> settings.notifyComments && settings.notifyStories
            "follow" -> settings.notifyFollowers
            "share" -> settings.notifyMessages
            "message" -> settings.notifyMessages
            else -> true
        }
    }

    fun routeFor(item: NotificationItem): String {
        return when (item.type) {
            "like", "comment", "reup" -> if (item.postId.isNotBlank()) ROUTE_POST else ROUTE_NOTIFICATIONS
            "story_reply", "message" -> ROUTE_CHAT
            "share" -> if (item.postId.isNotBlank()) ROUTE_POST else ROUTE_CHAT
            "follow" -> ROUTE_PROFILE
            else -> ROUTE_NOTIFICATIONS
        }
    }

    fun formatBodyText(item: NotificationItem): String {
        return when (item.type) {
            "message" -> item.message.removePrefix("sent you a message: ").ifBlank { "Sent you a message" }
            "story_reply" -> item.message.removePrefix("replied to your story: ").ifBlank { "Replied to your story" }
            else -> item.message.ifBlank { "Interacted with your content" }
        }
    }

    fun showDeviceNotification(
        context: Context,
        item: NotificationItem,
        settings: AppSettings
    ) {
        if (!shouldNotify(item, settings)) return
        if (!hasNotificationPermission(context)) return
        val appContext = context.applicationContext
        ensureChannels(appContext)

        val cached = getCachedAvatar(item.actorAvatar)
        val needsRemoteFetch = cached == null && (
            item.actorAvatar.startsWith("https://") ||
                item.actorAvatar.startsWith("http://") ||
                item.actorAvatar.startsWith("res:") ||
                item.actorAvatar.length > 64
            )
        if (!needsRemoteFetch) {
            postNotificationInternal(appContext, item, cached)
            return
        }

        notifierScope.launch {
            val fetched = loadCircularAvatar(appContext, item.actorAvatar)
            postNotificationInternal(appContext, item, fetched)
        }
    }

    private fun postNotificationInternal(
        context: Context,
        item: NotificationItem,
        avatarBitmap: Bitmap?
    ) {
        if (!hasNotificationPermission(context)) return

        val (channelId, subText, titleLabel) = when (item.type) {
            "like" -> Triple(CHANNEL_LIKES, "Likes", "Turaburane")
            "reup" -> Triple(CHANNEL_LIKES, "Re-ups", "Turaburane")
            "story_like" -> Triple(CHANNEL_LIKES, "Stories", "Turaburane")
            "comment" -> Triple(CHANNEL_COMMENTS, "Comments", "Turaburane")
            "story_reply" -> Triple(CHANNEL_COMMENTS, "Story reply", item.actorUsername.ifBlank { "Story reply" })
            "follow" -> Triple(CHANNEL_FOLLOWS, "Followers", "New follower")
            "share" -> Triple(CHANNEL_MESSAGES, "Direct", item.actorUsername.ifBlank { "Shared with you" })
            "message" -> Triple(CHANNEL_MESSAGES, "Direct", item.actorUsername.ifBlank { "New message" })
            else -> Triple(CHANNEL_LIKES, "Activity", "Turaburane")
        }

        val targetRoute = routeFor(item)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_ROUTE, targetRoute)
            putExtra(EXTRA_POST_ID, item.postId)
            putExtra(EXTRA_ACTOR_ID, item.actorId)
            putExtra(EXTRA_ACTOR_NAME, item.actorUsername)
            putExtra(EXTRA_ACTOR_AVATAR, item.actorAvatar.take(120_000))
        }

        val notificationId = item.id.ifBlank {
            "${item.actorId}_${item.type}_${System.currentTimeMillis()}"
        }.hashCode()

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val actorName = item.actorUsername.ifBlank { "Someone" }
        val eventTime = item.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        val isMessaging = item.type == "message" || item.type == "story_reply" || item.type == "share"

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_turaburane)
            .setColor(android.graphics.Color.BLACK)
            .setSubText(subText)
            .setWhen(eventTime)
            .setShowWhen(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(
                if (isMessaging) NotificationCompat.CATEGORY_MESSAGE
                else NotificationCompat.CATEGORY_SOCIAL
            )
            .setGroup(GROUP_ACTIVITY)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setContentIntent(pendingIntent)

        val safeAvatar = avatarBitmap?.takeIf { !it.isRecycled }
        if (safeAvatar != null) {
            builder.setLargeIcon(safeAvatar)
        }

        if (isMessaging) {
            val senderBuilder = Person.Builder()
                .setName(actorName)
                .setKey(item.actorId.ifBlank { actorName })
            if (safeAvatar != null) {
                senderBuilder.setIcon(IconCompat.createWithBitmap(safeAvatar))
            }
            val sender = senderBuilder.build()
            val messageText = formatBodyText(item)
            builder
                .setContentTitle(titleLabel)
                .setContentText(messageText)
                .setStyle(
                    NotificationCompat.MessagingStyle(sender)
                        .addMessage(messageText, eventTime, sender)
                )

            if (item.actorId.isNotBlank()) {
                val remoteInput = RemoteInput.Builder(KEY_TEXT_REPLY)
                    .setLabel("Reply")
                    .build()
                val replyIntent = Intent(context, NotificationReplyReceiver::class.java).apply {
                    action = ACTION_REPLY
                    putExtra(EXTRA_ACTOR_ID, item.actorId)
                    putExtra(EXTRA_ACTOR_NAME, item.actorUsername)
                    putExtra(EXTRA_ACTOR_AVATAR, item.actorAvatar.take(120_000))
                    putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                }
                val replyFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val replyPendingIntent = PendingIntent.getBroadcast(
                    context,
                    notificationId xor 0x5A5A,
                    replyIntent,
                    replyFlags
                )
                val replyAction = NotificationCompat.Action.Builder(
                    R.drawable.ic_stat_turaburane,
                    "Reply",
                    replyPendingIntent
                )
                    .addRemoteInput(remoteInput)
                    .setAllowGeneratedReplies(true)
                    .build()
                builder.addAction(replyAction)
            }
        } else {
            val bodyText = formatBodyText(item)
            val richBody = SpannableStringBuilder().apply {
                append(actorName)
                setSpan(StyleSpan(Typeface.BOLD), 0, actorName.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                append(" ")
                append(bodyText)
            }
            builder
                .setContentTitle(titleLabel)
                .setContentText(richBody)
                .setStyle(NotificationCompat.BigTextStyle().bigText(richBody))
        }

        val summaryIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_ROUTE, ROUTE_NOTIFICATIONS)
        }
        val summaryPendingIntent = PendingIntent.getActivity(
            context,
            SUMMARY_ID,
            summaryIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val summaryNotification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_turaburane)
            .setColor(android.graphics.Color.BLACK)
            .setContentTitle("Turaburane")
            .setContentText("New activity on your account")
            .setGroup(GROUP_ACTIVITY)
            .setGroupSummary(true)
            .setAutoCancel(true)
            .setContentIntent(summaryPendingIntent)
            .build()

        try {
            val nm = NotificationManagerCompat.from(context)
            nm.notify(notificationId, builder.build())
            nm.notify(SUMMARY_ID, summaryNotification)
        } catch (_: SecurityException) {
            // Permission revoked between check and notify
        }
    }

    private fun getCachedAvatar(raw: String): Bitmap? {
        if (raw.isBlank()) return null
        val key = raw.take(160)
        return synchronized(avatarCache) {
            avatarCache[key]?.takeIf { !it.isRecycled }
        }
    }

    private fun loadCircularAvatar(context: Context, raw: String): Bitmap? {
        if (raw.isBlank()) return null
        val key = raw.take(160)
        synchronized(avatarCache) {
            avatarCache[key]?.takeIf { !it.isRecycled }?.let { return it }
        }

        val targetPx = 128
        val decoded: Bitmap = try {
            when {
                raw.startsWith("https://") || raw.startsWith("http://") -> {
                    fetchRemoteBitmap(raw, targetPx)
                }
                raw.startsWith("res:") -> {
                    val resId = MediaUtils.resolveDrawableRes(raw)
                    if (resId != null) {
                        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
                        BitmapFactory.decodeResource(context.resources, resId, opts)
                    } else null
                }
                else -> {
                    val base64 = if (raw.contains(",")) raw.substringAfter(",") else raw
                    val bytes = Base64.decode(base64, Base64.DEFAULT)
                    decodeSampledBytes(bytes, targetPx)
                }
            }
        } catch (_: Exception) {
            null
        } ?: return null

        val circled = try {
            cropCircle(decoded, targetPx)
        } catch (_: Exception) {
            if (!decoded.isRecycled) decoded.recycle()
            null
        } ?: return null

        synchronized(avatarCache) {
            avatarCache[key] = circled
        }
        return circled
    }

    private fun fetchRemoteBitmap(urlString: String, targetPx: Int): Bitmap? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                instanceFollowRedirects = true
                doInput = true
            }
            conn.connect()
            if (conn.responseCode !in 200..299) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.isEmpty() || bytes.size > 4 * 1024 * 1024) return null
            decodeSampledBytes(bytes, targetPx)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun decodeSampledBytes(bytes: ByteArray, targetPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > targetPx * 2 || bounds.outHeight / sample > targetPx * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun cropCircle(source: Bitmap, sizePx: Int): Bitmap {
        val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = Rect(0, 0, sizePx, sizePx)
        val radius = sizePx / 2f
        canvas.drawARGB(0, 0, 0, 0)
        canvas.drawCircle(radius, radius, radius, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        val srcSize = minOf(source.width, source.height)
        val srcLeft = (source.width - srcSize) / 2
        val srcTop = (source.height - srcSize) / 2
        val srcRect = Rect(srcLeft, srcTop, srcLeft + srcSize, srcTop + srcSize)
        canvas.drawBitmap(source, srcRect, rect, paint)
        if (!source.isRecycled) source.recycle()
        return output
    }
}
