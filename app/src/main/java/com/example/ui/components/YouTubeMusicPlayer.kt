package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.YouTubeTrackSelection
import kotlinx.coroutines.delay

private val ALLOWED_MEDIA_HOSTS = setOf(
    "youtube.com",
    "youtube-nocookie.com",
    "googlevideo.com",
    "gstatic.com",
    "google.com",
    "ytimg.com"
)

private fun isAllowedMediaUrl(scheme: String?, host: String?, appOriginHost: String): Boolean {
    if (!scheme.equals("https", ignoreCase = true)) return false
    val h = host?.lowercase() ?: return false
    if (h == appOriginHost.lowercase()) return true
    return ALLOWED_MEDIA_HOSTS.any { domain -> h == domain || h.endsWith(".$domain") }
}

private fun buildEmbedHtml(
    videoId: String,
    startSec: Int,
    endSec: Int,
    controlsFlag: Int,
    muteFlag: Int,
    originUrl: String
): String {
    val src = "https://www.youtube.com/embed/$videoId" +
        "?autoplay=1&playsinline=1&controls=$controlsFlag&rel=0" +
        "&start=$startSec&end=$endSec&mute=$muteFlag" +
        "&enablejsapi=1&origin=$originUrl"
    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0,user-scalable=no">
          <meta name="referrer" content="strict-origin-when-cross-origin">
          <link rel="dns-prefetch" href="https://www.youtube.com">
          <link rel="preconnect" href="https://www.youtube.com" crossorigin>
          <link rel="preconnect" href="https://www.googlevideo.com" crossorigin>
          <link rel="preconnect" href="https://i.ytimg.com" crossorigin>
          <style>
            html,body{margin:0;padding:0;width:100%;height:100%;background:#000;overflow:hidden;}
            iframe{position:absolute;top:0;left:0;width:100%;height:100%;border:0;}
          </style>
        </head>
        <body>
          <iframe
            id="ytplayer"
            src="$src"
            referrerpolicy="strict-origin-when-cross-origin"
            allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
            allowfullscreen>
          </iframe>
          <script>
            function sendCmd(func, args) {
              var f = document.getElementById('ytplayer');
              if (f && f.contentWindow) {
                f.contentWindow.postMessage(JSON.stringify({event:'command',func:func,args:args||[]}), '*');
              }
            }
          </script>
        </body>
        </html>
    """.trimIndent()
}

/**
 * Simple, hardened WebView iframe embed for playing music clips.
 * Uses loadDataWithBaseURL with the app's HTTPS package origin so every embed request
 * sends a valid Referer header (fixes YouTube Error 153 / configuration error).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeMusicEmbedPlayer(
    videoId: String,
    startSec: Int = 0,
    clipSec: Int = 30,
    isPlaying: Boolean = true,
    isMuted: Boolean = false,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    showControls: Boolean = false,
    showLoadingOverlay: Boolean = true,
    onLoadingChange: ((Boolean) -> Unit)? = null,
    onPlaybackError: ((Int) -> Unit)? = null
) {
    val context = LocalContext.current
    val appHost = remember(context) { context.packageName.ifBlank { "com.aistudio.turaburane" } }
    val originUrl = remember(appHost) { "https://$appHost" }

    val safeVideoId = remember(videoId) { videoId.replace(Regex("[^a-zA-Z0-9_-]"), "") }
    val safeStart = startSec.coerceAtLeast(0)
    val safeEnd = (safeStart + clipSec.coerceIn(5, 180)).coerceAtLeast(safeStart + 5)
    val muteFlag = if (isMuted) 1 else 0
    val controlsFlag = if (showControls) 1 else 0

    // Key only on identity/controls so muting/unmuting and trimming use postMessage with zero reload
    val embedKey = "$safeVideoId|$controlsFlag"
    val initialStart = remember(embedKey) { safeStart }
    val initialEnd = remember(embedKey) { safeEnd }
    val initialMuteFlag = remember(embedKey) { muteFlag }
    val embedHtml = remember(embedKey, originUrl) {
        buildEmbedHtml(
            videoId = safeVideoId,
            startSec = initialStart,
            endSec = initialEnd,
            controlsFlag = controlsFlag,
            muteFlag = initialMuteFlag,
            originUrl = originUrl
        )
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var failed by remember(safeVideoId) { mutableStateOf(false) }
    var isLoading by remember(safeVideoId) { mutableStateOf(true) }

    LaunchedEffect(isLoading, failed) {
        onLoadingChange?.invoke(isLoading && !failed)
    }

    // Safety fallback so the loading overlay never hides controls indefinitely on slow embeds
    LaunchedEffect(embedKey) {
        delay(2800L)
        isLoading = false
    }

    // Smooth play/pause and instant mute/unmute via iframe postMessage (no WebView reload)
    LaunchedEffect(isPlaying, isMuted, webViewRef, isLoading) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!isLoading) {
            val muteCmd = if (isMuted) "mute" else "unMute"
            val playCmd = if (isPlaying) "playVideo" else "pauseVideo"
            wv.evaluateJavascript(
                "if (typeof sendCmd === 'function') { sendCmd('$muteCmd', []); sendCmd('$playCmd', []); }",
                null
            )
        }
    }

    // Debounced seek when user drags the trimmer start position
    LaunchedEffect(safeStart, embedKey) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (safeStart == initialStart) return@LaunchedEffect
        delay(320L)
        wv.evaluateJavascript("if (typeof sendCmd === 'function') sendCmd('seekTo', [$safeStart, true]);", null)
    }

    DisposableEffect(safeVideoId) {
        onDispose {
            onLoadingChange?.invoke(false)
            webViewRef?.let { wv ->
                wv.stopLoading()
                wv.loadUrl("about:blank")
                wv.destroy()
            }
            webViewRef = null
        }
    }

    if (safeVideoId.isBlank() || failed) return

    Box(modifier = modifier) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(AndroidColor.BLACK)
                    setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    if (!interactive) {
                        isClickable = false
                        isFocusable = false
                        isFocusableInTouchMode = false
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            if (newProgress >= 70) {
                                isLoading = false
                            }
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val uri = request?.url ?: return true
                            if (!request.isForMainFrame) return false
                            return !isAllowedMediaUrl(uri.scheme, uri.host, appHost)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            isLoading = false
                        }

                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?
                        ): Boolean {
                            isLoading = false
                            failed = true
                            onPlaybackError?.invoke(-1)
                            return true
                        }
                    }
                    tag = embedKey
                    isLoading = true
                    loadDataWithBaseURL(originUrl, embedHtml, "text/html", "utf-8", null)
                    webViewRef = this
                }
            },
            update = { wv ->
                if (wv.tag != embedKey) {
                    wv.tag = embedKey
                    isLoading = true
                    wv.loadDataWithBaseURL(originUrl, embedHtml, "text/html", "utf-8", null)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        AnimatedVisibility(
            visible = showLoadingOverlay && isLoading && !failed,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(240)),
            modifier = Modifier.fillMaxSize()
        ) {
            MusicPlayerLoadingOverlay(modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun MusicPlayerLoadingOverlay(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "music_loading")
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "music_loading_pulse"
    )
    Box(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.78f))
            .testTag("music_loading_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.2f),
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(38.dp)
                )
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(18.dp)
                        .scale(pulse)
                )
            }
            Text(
                text = stringResource(R.string.music_loading),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

/**
 * Compact animated equalizer bars matching Instagram's playing music sticker.
 */
@Composable
fun MusicEqualizerBars(
    isPlaying: Boolean,
    tint: Color = Color.White,
    barWidth: Dp = 2.5.dp,
    maxHeight: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "music_eq")
    val heights = listOf(0.45f, 0.9f, 0.65f).mapIndexed { index, base ->
        if (isPlaying) {
            transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 360 + index * 110,
                        easing = FastOutSlowInEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "eq_bar_$index"
            ).value
        } else {
            base * 0.45f
        }
    }
    Row(
        modifier = modifier.height(maxHeight),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .height(maxHeight * frac.coerceIn(0.2f, 1f))
                    .clip(RoundedCornerShape(50))
                    .background(tint)
            )
        }
    }
}

/**
 * Instagram-style floating glass music sticker showing album art, title, artist,
 * animated equalizer bars, and a mute/play toggle.
 */
@Composable
fun MusicStickerPill(
    track: YouTubeTrackSelection,
    isPlaying: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
    darkBackdrop: Boolean = true
) {
    val bg = if (darkBackdrop) Color.Black.copy(alpha = 0.58f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f)
    val content = if (darkBackdrop) Color.White else MaterialTheme.colorScheme.onSurface
    val subContent = if (darkBackdrop) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (darkBackdrop) Color.White.copy(alpha = 0.2f) else MaterialTheme.colorScheme.outlineVariant

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = modifier
            .widthIn(max = 260.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(0.75.dp, borderColor, RoundedCornerShape(14.dp))
            .minimumInteractiveComponentSize()
            .clickable { onToggleMute() }
            .testTag("music_sticker_pill_${track.videoId}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(content.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                if (track.thumbnailUrl.isNotBlank()) {
                    TuraburaneImage(
                        mediaData = track.thumbnailUrl,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = content,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = track.title.ifBlank { "Song" },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist.ifBlank { "Original audio" },
                    style = MaterialTheme.typography.labelSmall,
                    color = subContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            MusicEqualizerBars(isPlaying = isPlaying && !isMuted, tint = content)
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(content.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = if (isMuted) stringResource(R.string.music_tap_to_unmute)
                    else stringResource(R.string.music_tap_to_mute),
                    tint = content,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/**
 * Hidden audio anchor that uses a real 16:9 viewport (so WebView does not throttle playback)
 * and mounts only while playing and unmuted. Place underneath opaque post media so it never
 * intercepts user taps.
 */
@Composable
fun MiniYouTubeAudioAnchor(
    videoId: String,
    startSec: Int,
    clipSec: Int,
    isPlaying: Boolean,
    isMuted: Boolean,
    shouldPreload: Boolean = false,
    modifier: Modifier = Modifier,
    onLoadingChange: ((Boolean) -> Unit)? = null
) {
    if (!shouldPreload && (!isPlaying || isMuted)) return
    Box(
        modifier = modifier
            .width(200.dp)
            .height(112.dp)
    ) {
        YouTubeMusicEmbedPlayer(
            videoId = videoId,
            startSec = startSec,
            clipSec = clipSec,
            isPlaying = isPlaying,
            isMuted = isMuted,
            interactive = false,
            showLoadingOverlay = false,
            onLoadingChange = onLoadingChange,
            modifier = Modifier.fillMaxSize()
        )
    }
}
