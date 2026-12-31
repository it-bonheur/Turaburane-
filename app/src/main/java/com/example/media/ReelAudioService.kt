package com.example.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.util.Base64
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL

/**
 * Foreground mediaPlayback service that plays reel audio in the background
 * with an ongoing media-player notification featuring artwork, Play/Pause,
 * Mute/Unmute, and Close controls.
 */
class ReelAudioService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var currentUri: String? = null
    private var currentTitle: String = ""
    private var currentArtist: String = ""
    private var currentArtworkBitmap: Bitmap? = null
    private var isYouTubeSession: Boolean = false
    private var isPlaying: Boolean = false
    private var isMuted: Boolean = false
    private var isPreparing: Boolean = false
    private var focusRequest: AudioFocusRequest? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val audioManager: AudioManager?
        get() = getSystemService(AudioManager::class.java)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        ensureChannel(this)

        when (intent.action) {
            ACTION_START -> {
                currentTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank {
                    getString(R.string.reels_audio_notif_playing)
                }
                currentArtist = intent.getStringExtra(EXTRA_ARTIST).orEmpty()
                isYouTubeSession = intent.getBooleanExtra(EXTRA_IS_YOUTUBE, false)
                isMuted = intent.getBooleanExtra(EXTRA_MUTED, false)
                val artworkData = intent.getStringExtra(EXTRA_ARTWORK).orEmpty()
                val uriStr = intent.getStringExtra(EXTRA_URI)

                currentArtworkBitmap = null
                if (artworkData.isNotBlank()) {
                    loadArtworkAsync(artworkData)
                }

                if (isYouTubeSession || uriStr.isNullOrBlank()) {
                    releasePlayer()
                    currentUri = null
                    isPlaying = true
                    isPreparing = false
                    ReelAudioManager.syncLoadingFromService(false)
                } else {
                    startDirectAudio(uriStr)
                }
                promoteToForeground(buildNotification())
            }
            ACTION_SET_PLAYING -> {
                val wantPlay = intent.getBooleanExtra(EXTRA_PLAYING, !isPlaying)
                applyPlayingState(wantPlay)
                ReelAudioManager.syncFromService(wantPlay)
                updateNotification()
            }
            ACTION_TOGGLE_PLAY_PAUSE -> {
                val wantPlay = !isPlaying
                applyPlayingState(wantPlay)
                ReelAudioManager.syncFromService(wantPlay)
                updateNotification()
            }
            ACTION_SET_MUTED -> {
                isMuted = intent.getBooleanExtra(EXTRA_MUTED, false)
                applyMuteVolume()
                updateNotification()
            }
            ACTION_TOGGLE_MUTE -> {
                isMuted = !isMuted
                applyMuteVolume()
                ReelAudioManager.syncMuteFromService(isMuted)
                updateNotification()
            }
            ACTION_STOP -> {
                releasePlayer()
                ReelAudioManager.clearFromService()
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun applyPlayingState(wantPlay: Boolean) {
        isPlaying = wantPlay
        if (!isYouTubeSession) {
            try {
                mediaPlayer?.let { mp ->
                    if (wantPlay && !mp.isPlaying && !isPreparing) {
                        requestFocus()
                        mp.start()
                    } else if (!wantPlay && mp.isPlaying) {
                        mp.pause()
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun applyMuteVolume() {
        val vol = if (isMuted) 0f else 1f
        try {
            mediaPlayer?.setVolume(vol, vol)
        } catch (_: Exception) {
        }
    }

    private fun loadArtworkAsync(artworkData: String) {
        val expectedTitle = currentTitle
        serviceScope.launch {
            val bitmap = decodeArtworkBitmap(artworkData)
            if (bitmap != null && currentTitle == expectedTitle) {
                currentArtworkBitmap = bitmap
                updateNotification()
            }
        }
    }

    private fun decodeArtworkBitmap(raw: String): Bitmap? {
        return try {
            when {
                raw.startsWith("https://", ignoreCase = true) || raw.startsWith("http://", ignoreCase = true) -> {
                    val conn = (URL(raw).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 5000
                        readTimeout = 5000
                        doInput = true
                    }
                    conn.connect()
                    conn.inputStream.use { stream ->
                        BitmapFactory.decodeStream(stream)?.let { scaleBitmap(it, 256) }
                    }
                }
                raw.startsWith("res:") -> {
                    val name = raw.removePrefix("res:")
                    val resId = resources.getIdentifier(name, "drawable", packageName)
                    if (resId != 0) BitmapFactory.decodeResource(resources, resId)?.let { scaleBitmap(it, 256) }
                    else null
                }
                raw.length > 64 -> {
                    val base64 = if (raw.contains(",")) raw.substringAfter(",") else raw
                    val bytes = Base64.decode(base64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { scaleBitmap(it, 256) }
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleBitmap(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, nw, nh, true).also {
            if (it !== src && !src.isRecycled) src.recycle()
        }
    }

    private fun startDirectAudio(uriStr: String) {
        if (currentUri == uriStr && mediaPlayer != null) {
            applyMuteVolume()
            try {
                if (!isPreparing && mediaPlayer?.isPlaying != true) {
                    requestFocus()
                    mediaPlayer?.start()
                }
                isPlaying = true
            } catch (_: Exception) {
            }
            return
        }

        releasePlayer()
        currentUri = uriStr
        isPlaying = true
        isPreparing = true
        ReelAudioManager.syncLoadingFromService(true)
        val uri = Uri.parse(uriStr)

        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(attrs)
                setDataSource(this@ReelAudioService, uri)
                isLooping = true
                setOnPreparedListener { mp ->
                    isPreparing = false
                    ReelAudioManager.syncLoadingFromService(false)
                    val vol = if (isMuted) 0f else 1f
                    mp.setVolume(vol, vol)
                    if (isPlaying) {
                        requestFocus()
                        mp.start()
                    }
                    updateNotification()
                }
                setOnInfoListener { _, what, _ ->
                    when (what) {
                        MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                            isPreparing = true
                            ReelAudioManager.syncLoadingFromService(true)
                            updateNotification()
                        }
                        MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
                            isPreparing = false
                            ReelAudioManager.syncLoadingFromService(false)
                            updateNotification()
                        }
                    }
                    false
                }
                setOnErrorListener { _, _, _ ->
                    isPreparing = false
                    ReelAudioManager.clearFromService()
                    releasePlayer()
                    ServiceCompat.stopForeground(this@ReelAudioService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    true
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to start audio playback", e)
            isPreparing = false
            ReelAudioManager.clearFromService()
            releasePlayer()
            stopSelf()
        }
    }

    private fun requestFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .build()
                focusRequest = req
                audioManager?.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                audioManager?.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun abandonFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
                focusRequest = null
            }
        } catch (_: Exception) {
        }
    }

    private fun releasePlayer() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        currentUri = null
        isPlaying = false
        isPreparing = false
        abandonFocus()
    }

    private fun promoteToForeground(notification: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.w(TAG, "startForeground failed for ReelAudioService", e)
        }
    }

    private fun updateNotification() {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.notify(NOTIFICATION_ID, buildNotification())
        } catch (_: Exception) {
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = Intent(this, ReelAudioService::class.java).apply {
            action = ACTION_TOGGLE_PLAY_PAUSE
        }
        val togglePending = PendingIntent.getService(
            this,
            102,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val muteIntent = Intent(this, ReelAudioService::class.java).apply {
            action = ACTION_TOGGLE_MUTE
        }
        val mutePending = PendingIntent.getService(
            this,
            104,
            muteIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, ReelAudioService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            103,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val subtitle = when {
            isPreparing -> getString(R.string.reels_audio_loading)
            currentArtist.isNotBlank() -> currentArtist
            else -> getString(R.string.reels_audio_mode_active)
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_reels)
            .setContentTitle(currentTitle.ifBlank { getString(R.string.reels_audio_notif_playing) })
            .setContentText(subtitle)
            .setSubText("Turaburane Audio")
            .setContentIntent(openPending)
            .setOngoing(isPlaying || isPreparing)
            .setOnlyAlertOnce(true)
            .setColorized(true)
            .setColor(android.graphics.Color.parseColor("#18181B"))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                getString(if (isPlaying) R.string.reels_audio_pause else R.string.reels_audio_play),
                togglePending
            )
            .addAction(
                if (isMuted) android.R.drawable.ic_lock_silent_mode else android.R.drawable.ic_lock_silent_mode_off,
                getString(if (isMuted) R.string.reels_audio_unmute else R.string.reels_audio_mute),
                mutePending
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.reels_audio_close),
                stopPending
            )

        val bmp = currentArtworkBitmap?.takeIf { !it.isRecycled }
        if (bmp != null) {
            builder.setLargeIcon(bmp)
        }
        return builder.build()
    }

    override fun onDestroy() {
        releasePlayer()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ReelAudioService"
        private const val CHANNEL_ID = "reel_audio_playback"
        private const val NOTIFICATION_ID = 4208

        private const val ACTION_START = "com.example.media.ACTION_START"
        private const val ACTION_SET_PLAYING = "com.example.media.ACTION_SET_PLAYING"
        private const val ACTION_TOGGLE_PLAY_PAUSE = "com.example.media.ACTION_TOGGLE_PLAY_PAUSE"
        private const val ACTION_SET_MUTED = "com.example.media.ACTION_SET_MUTED"
        private const val ACTION_TOGGLE_MUTE = "com.example.media.ACTION_TOGGLE_MUTE"
        private const val ACTION_STOP = "com.example.media.ACTION_STOP"

        private const val EXTRA_TITLE = "title"
        private const val EXTRA_ARTIST = "artist"
        private const val EXTRA_ARTWORK = "artwork"
        private const val EXTRA_URI = "uri"
        private const val EXTRA_IS_YOUTUBE = "is_youtube"
        private const val EXTRA_PLAYING = "playing"
        private const val EXTRA_MUTED = "muted"

        fun start(
            context: Context,
            title: String,
            artist: String,
            videoUri: Uri?,
            isMuted: Boolean,
            isYouTube: Boolean,
            artwork: String = ""
        ) {
            val intent = Intent(context, ReelAudioService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ARTIST, artist)
                putExtra(EXTRA_ARTWORK, artwork.take(120_000))
                putExtra(EXTRA_URI, videoUri?.toString())
                putExtra(EXTRA_MUTED, isMuted)
                putExtra(EXTRA_IS_YOUTUBE, isYouTube)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Unable to start ReelAudioService", e)
            }
        }

        fun setPlaying(context: Context, playing: Boolean) {
            val intent = Intent(context, ReelAudioService::class.java).apply {
                action = ACTION_SET_PLAYING
                putExtra(EXTRA_PLAYING, playing)
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }

        fun setMuted(context: Context, muted: Boolean) {
            val intent = Intent(context, ReelAudioService::class.java).apply {
                action = ACTION_SET_MUTED
                putExtra(EXTRA_MUTED, muted)
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ReelAudioService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(NotificationManager::class.java) ?: return
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        context.getString(R.string.reels_audio_notif_channel),
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        setShowBadge(false)
                        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    }
                    nm.createNotificationChannel(channel)
                }
            }
        }
    }
}
