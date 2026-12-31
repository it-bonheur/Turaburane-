package com.example.ui.components

import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.widget.VideoView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Comment
import com.example.data.MediaUtils
import com.example.data.PhotoFilter
import com.example.data.Post
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.theme.HeartRed
import com.example.ui.theme.TuraburaneStoryBrush
import kotlinx.coroutines.launch

@Composable
fun TuraburaneImage(
    mediaData: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    filterName: String = "Original"
) {
    val filter = remember(filterName) {
        PhotoFilter.entries.firstOrNull {
            it.label.equals(filterName, ignoreCase = true) || it.name.equals(filterName, ignoreCase = true)
        } ?: PhotoFilter.ORIGINAL
    }
    val colorFilter = remember(filter) {
        if (filter == PhotoFilter.ORIGINAL) null
        else {
            val androidMatrix = MediaUtils.filterColorMatrix(filter)
            ColorFilter.colorMatrix(ColorMatrix(androidMatrix.array))
        }
    }

    val drawableRes = remember(mediaData) { MediaUtils.resolveDrawableRes(mediaData) }
    val base64Bitmap = remember(mediaData) {
        if (drawableRes == null && MediaUtils.isBase64Image(mediaData)) {
            MediaUtils.decodeBase64Bitmap(mediaData)
        } else null
    }

    when {
        drawableRes != null -> {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = contentDescription,
                contentScale = contentScale,
                colorFilter = colorFilter,
                modifier = modifier
            )
        }
        base64Bitmap != null -> {
            Image(
                bitmap = base64Bitmap.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = contentScale,
                colorFilter = colorFilter,
                modifier = modifier
            )
        }
        mediaData.isNotBlank() -> {
            val imageModel: Any = remember(mediaData) {
                if (mediaData.startsWith("/")) java.io.File(mediaData) else mediaData
            }
            AsyncImage(
                model = imageModel,
                contentDescription = contentDescription,
                contentScale = contentScale,
                colorFilter = colorFilter,
                modifier = modifier
            )
        }
        else -> {
            Box(
                modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Looping video player with graceful fallback to poster image when video bytes aren't available.
 * Properly configures Android audio attributes and audio focus so sound plays reliably.
 */
@Composable
fun VideoPlayerBox(
    videoData: String,
    localVideoUri: String,
    posterMediaData: String,
    filterName: String = "Original",
    autoPlay: Boolean = true,
    durationMs: Long = 0L,
    showMuteToggle: Boolean = true,
    defaultMuted: Boolean = true,
    externalMuted: Boolean? = null,
    externalPaused: Boolean? = null,
    showProgressBar: Boolean = false,
    showDurationBadge: Boolean = true,
    onMuteChange: ((Boolean) -> Unit)? = null,
    enableTapToPause: Boolean = true,
    muteButtonBottomPadding: Dp = 10.dp,
    muteButtonTestTag: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val playableUri = remember(videoData, localVideoUri) {
        MediaUtils.resolvePlayableVideoUri(context, videoData, localVideoUri)
    }

    var internalMuted by remember(defaultMuted) { mutableStateOf(defaultMuted) }
    val isMuted = externalMuted ?: internalMuted
    var internalPaused by remember(playableUri) { mutableStateOf(false) }
    val isPaused = externalPaused ?: internalPaused
    var isPrepared by remember(playableUri) { mutableStateOf(false) }
    var isRendering by remember(playableUri) { mutableStateOf(false) }
    var isBuffering by remember(playableUri) { mutableStateOf(false) }
    var hasPlaybackError by remember(playableUri) { mutableStateOf(false) }
    var progress by remember(playableUri) { mutableFloatStateOf(0f) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    val latestMuted by rememberUpdatedState(isMuted)
    val latestPaused by rememberUpdatedState(isPaused)
    val latestAutoPlay by rememberUpdatedState(autoPlay)

    val audioManager = remember(context) {
        context.getSystemService(AudioManager::class.java)
    }
    val audioAttributes = remember {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
            .build()
    }
    val focusRequest = remember(audioAttributes) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(audioAttributes)
                .build()
        } else null
    }

    fun requestMediaAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
                audioManager?.requestAudioFocus(focusRequest)
            } else {
                @Suppress("DEPRECATION")
                audioManager?.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        } catch (_: Exception) {
        }
    }

    fun abandonMediaAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
                audioManager?.abandonAudioFocusRequest(focusRequest)
            }
        } catch (_: Exception) {
        }
    }

    // Keep volume & playback synchronized whenever mute/pause/active state changes
    LaunchedEffect(isMuted, isPaused, autoPlay, isPrepared) {
        val mp = mediaPlayerRef
        val vv = videoViewRef
        try {
            if (mp != null) {
                val vol = if (isMuted || !autoPlay) 0f else 1f
                mp.setVolume(vol, vol)
                if (!isMuted && autoPlay && !isPaused) {
                    requestMediaAudioFocus()
                }
            }
            if (vv != null && isPrepared) {
                if ((isPaused || !autoPlay) && vv.isPlaying) {
                    vv.pause()
                } else if (!isPaused && autoPlay && !vv.isPlaying) {
                    if (!isMuted) requestMediaAudioFocus()
                    vv.start()
                }
            }
        } catch (_: Exception) {
        }
    }

    // Fallback: reveal video shortly after prepare even on devices that skip MEDIA_INFO_VIDEO_RENDERING_START
    LaunchedEffect(isPrepared, autoPlay) {
        if (isPrepared && autoPlay && !isRendering) {
            delay(280L)
            isRendering = true
        }
    }

    // Smooth playback progress updater when enabled (e.g., Reels)
    LaunchedEffect(showProgressBar, isPrepared, autoPlay, isPaused) {
        if (!showProgressBar || !isPrepared || !autoPlay) return@LaunchedEffect
        while (true) {
            try {
                val vv = videoViewRef
                if (vv != null && vv.duration > 0) {
                    progress = (vv.currentPosition.toFloat() / vv.duration.toFloat()).coerceIn(0f, 1f)
                }
            } catch (_: Exception) {
            }
            delay(100L)
        }
    }

    var disposed by remember(playableUri, autoPlay) { mutableStateOf(false) }

    DisposableEffect(playableUri, autoPlay) {
        disposed = false
        onDispose {
            disposed = true
            try {
                videoViewRef?.stopPlayback()
            } catch (_: Exception) {
            }
            if (!latestMuted) {
                abandonMediaAudioFocus()
            }
            mediaPlayerRef = null
            videoViewRef = null
            isPrepared = false
            isRendering = false
        }
    }

    Box(modifier = modifier.background(Color.Black)) {
        if (playableUri != null && autoPlay && !hasPlaybackError) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        videoViewRef = this
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            setAudioFocusRequest(AudioManager.AUDIOFOCUS_NONE)
                            setAudioAttributes(audioAttributes)
                        }
                        setVideoURI(playableUri)
                        setOnPreparedListener { mp ->
                            if (disposed || !isAttachedToWindow) {
                                try {
                                    mp.stop()
                                } catch (_: Exception) {
                                }
                                return@setOnPreparedListener
                            }
                            mediaPlayerRef = mp
                            try {
                                mp.isLooping = true
                                mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                                val mutedNow = latestMuted
                                val vol = if (mutedNow || !latestAutoPlay) 0f else 1f
                                mp.setVolume(vol, vol)
                                mp.setOnInfoListener { _, what, _ ->
                                    when (what) {
                                        MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START -> {
                                            isRendering = true
                                            isBuffering = false
                                            true
                                        }
                                        MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                                            isBuffering = true
                                            true
                                        }
                                        MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
                                            isBuffering = false
                                            true
                                        }
                                        else -> false
                                    }
                                }
                                if (!mutedNow && latestAutoPlay && !latestPaused) {
                                    requestMediaAudioFocus()
                                }
                            } catch (_: Exception) {
                            }
                            isPrepared = true
                            if (!latestPaused && latestAutoPlay) start()
                        }
                        setOnErrorListener { _, _, _ ->
                            isPrepared = false
                            isRendering = false
                            hasPlaybackError = true
                            true
                        }
                    }
                },
                update = { view ->
                    try {
                        val vol = if (latestMuted || !latestAutoPlay) 0f else 1f
                        mediaPlayerRef?.setVolume(vol, vol)
                        if (isPrepared) {
                            if ((latestPaused || !latestAutoPlay) && view.isPlaying) view.pause()
                            else if (!latestPaused && latestAutoPlay && !view.isPlaying) {
                                if (!latestMuted) requestMediaAudioFocus()
                                view.start()
                            }
                        }
                    } catch (_: Exception) {
                    }
                },
                modifier = if (enableTapToPause) {
                    Modifier
                        .fillMaxSize()
                        .clickable(interactionSource = null, indication = null) {
                            internalPaused = !internalPaused
                        }
                } else {
                    Modifier.fillMaxSize()
                }
            )
        }

        // Poster sits cleanly above SurfaceView until first video frame renders, avoiding black flash
        if (!isRendering || !autoPlay || hasPlaybackError || playableUri == null) {
            TuraburaneImage(
                mediaData = posterMediaData,
                contentDescription = "Video preview",
                filterName = filterName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Polished buffering/loading animation while video prepares or re-buffers
        if (playableUri != null && autoPlay && (!isRendering || isBuffering) && !hasPlaybackError && !isPaused) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.42f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.25f),
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        if (showDurationBadge && durationMs > 0L) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = MediaUtils.formatDuration(durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }

        if (playableUri != null && autoPlay && isPaused && enableTapToPause) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play video",
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        if (playableUri != null && showMuteToggle && !hasPlaybackError) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = muteButtonBottomPadding)
                    .size(48.dp)
                    .then(if (muteButtonTestTag != null) Modifier.testTag(muteButtonTestTag) else Modifier)
                    .clickable(interactionSource = null, indication = null) {
                        val next = !isMuted
                        if (externalMuted == null) internalMuted = next
                        onMuteChange?.invoke(next)
                    },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff
                            else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = if (isMuted) "Unmute video" else "Mute video",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (showProgressBar && playableUri != null && isRendering && !hasPlaybackError) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(Color.White.copy(alpha = 0.25f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = progress.coerceIn(0f, 1f))
                        .height(2.dp)
                        .background(Color.White)
                )
            }
        }
    }
}

@Composable
fun UserAvatar(
    avatarData: String,
    username: String,
    size: Dp = 36.dp,
    hasActiveStory: Boolean = false,
    storySeen: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ringModifier = when {
        hasActiveStory && !storySeen -> Modifier
            .border(width = 2.5.dp, brush = TuraburaneStoryBrush, shape = CircleShape)
            .padding(3.dp)
        hasActiveStory && storySeen -> Modifier
            .border(width = 1.5.dp, color = MaterialTheme.colorScheme.outline, shape = CircleShape)
            .padding(3.dp)
        else -> Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .then(ringModifier)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (avatarData.isNotBlank()) {
            TuraburaneImage(
                mediaData = avatarData,
                contentDescription = "$username avatar",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            val initial = username.firstOrNull()?.uppercase() ?: "T"
            Text(
                text = initial,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun formattedCaption(username: String, caption: String): AnnotatedString {
    val baseColor = MaterialTheme.colorScheme.onBackground
    return remember(username, caption, baseColor) {
        buildAnnotatedString {
            if (username.isNotBlank()) {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = baseColor)) {
                    append(username)
                    append(" ")
                }
            }
            val regex = Regex("([#@][A-Za-z0-9_.]+)")
            var cursor = 0
            for (match in regex.findAll(caption)) {
                if (match.range.first > cursor) {
                    append(caption.substring(cursor, match.range.first))
                }
                withStyle(SpanStyle(color = baseColor, fontWeight = FontWeight.SemiBold)) {
                    append(match.value)
                }
                cursor = match.range.last + 1
            }
            if (cursor < caption.length) {
                append(caption.substring(cursor))
            }
        }
    }
}

@Composable
fun PostCard(
    post: Post,
    currentUserId: String,
    liked: Boolean,
    saved: Boolean,
    hasActiveStory: Boolean,
    storySeen: Boolean = false,
    onAuthorClick: () -> Unit,
    onStoryRingClick: () -> Unit,
    onLikeToggle: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    onSaveToggle: () -> Unit,
    reupped: Boolean = false,
    onReupToggle: () -> Unit = {},
    onWatchRecorded: () -> Unit = {},
    onEditPost: () -> Unit = {},
    onDeletePost: () -> Unit,
    onOpenReel: (() -> Unit)? = null,
    hideLikeCounts: Boolean = false,
    autoPlayVideos: Boolean = true,
    isActiveInFeed: Boolean = true,
    externalMuted: Boolean? = null,
    onMuteChange: ((Boolean) -> Unit)? = null,
    authorIsVerified: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var menuExpanded by remember { mutableStateOf(false) }
    var captionExpanded by remember { mutableStateOf(false) }
    val heartScale = remember { Animatable(0f) }
    val heartAlpha = remember { Animatable(0f) }
    val playIconAlpha = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val isVideoPost = post.mediaType == "video" || post.mediaType == "reel"
    val canPlayVideo = remember(post.videoData, post.localVideoUri) {
        MediaUtils.hasPlayableVideo(context, post.videoData, post.localVideoUri)
    }
    var userPaused by remember(post.id) { mutableStateOf(false) }
    var userRequestedPlay by remember(post.id) { mutableStateOf(false) }
    val shouldAutoPlayVideo = isActiveInFeed && (autoPlayVideos || userRequestedPlay)
    val latestShouldAutoPlay by rememberUpdatedState(shouldAutoPlayVideo)
    val showPlayIconOnOffCenter = !shouldAutoPlayVideo && !userPaused
    val effectivePaused = userPaused || !shouldAutoPlayVideo
    val musicTrack = remember(post.musicVideoId, post.musicTitle, post.musicArtist, post.musicThumbnail, post.musicStartSec, post.musicClipSec) {
        post.musicSelection()
    }
    var musicMuted by remember(post.id) { mutableStateOf(true) }
    var musicLoading by remember(post.id) { mutableStateOf(false) }
    val effectiveMuted = externalMuted ?: musicMuted

    LaunchedEffect(isActiveInFeed, effectiveMuted) {
        if (!isActiveInFeed || effectiveMuted) {
            musicLoading = false
        }
    }

    LaunchedEffect(isActiveInFeed, isVideoPost, post.id) {
        if (isActiveInFeed && isVideoPost) {
            delay(1200)
            onWatchRecorded()
        }
    }

    val slides = remember(post.mediaData, post.extraMedia) { post.allSlides() }

    val triggerDoubleTapHeart = {
        onDoubleTapLike()
        scope.launch {
            heartScale.snapTo(0.4f)
            heartAlpha.snapTo(1f)
            heartScale.animateTo(
                targetValue = 1.15f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
            heartAlpha.animateTo(0f, animationSpec = tween(durationMillis = 360))
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (reupped) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Repeat,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.reup_by_you),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        // Instagram Header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 2.dp, top = if (reupped) 4.dp else 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                avatarData = post.authorAvatar,
                username = post.authorUsername,
                size = 36.dp,
                hasActiveStory = hasActiveStory,
                storySeen = storySeen,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        if (hasActiveStory) onStoryRingClick() else onAuthorClick()
                    }
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onAuthorClick() }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = post.authorUsername.ifBlank { "member" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (authorIsVerified) {
                        Spacer(modifier = Modifier.width(4.dp))
                        VerifiedBadge(size = 14.dp)
                    }
                }
                val subtitle = when {
                    post.location.isNotBlank() && musicTrack != null -> "${post.location} · ♪ ${musicTrack.title}"
                    musicTrack != null -> "♪ ${musicTrack.displayLabel()}"
                    post.location.isNotBlank() -> post.location
                    post.audioTrack.isNotBlank() -> post.audioTrack
                    else -> ""
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("post_more_button_${post.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    if (post.authorId == currentUserId) {
                        DropdownMenuItem(
                            text = { Text("Edit post") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEditPost()
                            }
                        )
                    }
                    if (post.caption.isNotBlank()) {
                        DropdownMenuItem(
                            text = { Text("Copy caption") },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                clipboard.setText(AnnotatedString(post.caption))
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(if (saved) "Unsave" else stringResource(R.string.save_post)) },
                        onClick = {
                            menuExpanded = false
                            onSaveToggle()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.share_post)) },
                        onClick = {
                            menuExpanded = false
                            onShareClick()
                        }
                    )
                    if (post.authorId == currentUserId) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(R.string.delete_post),
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDeletePost()
                            }
                        )
                    }
                }
            }
        }

        // Media canvas (supports Video, Reel, Carousel HorizontalPager, and Photo)
        val aspect = if (post.mediaType == "reel") 0.8f else 1f
        val isCarousel = slides.size > 1
        val pagerState = rememberPagerState(pageCount = { slides.size.coerceAtLeast(1) })

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspect)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .testTag("post_media_box_${post.id}")
                .pointerInput(post.id, isVideoPost, canPlayVideo, onOpenReel) {
                    detectTapGestures(
                        onTap = {
                            if (post.mediaType == "reel" && onOpenReel != null) {
                                onOpenReel()
                            } else if (isVideoPost && canPlayVideo) {
                                if (!latestShouldAutoPlay) {
                                    userRequestedPlay = true
                                    userPaused = false
                                    scope.launch {
                                        playIconAlpha.snapTo(1f)
                                        playIconAlpha.animateTo(
                                            0f,
                                            tween(durationMillis = 520, delayMillis = 160)
                                        )
                                    }
                                } else {
                                    val nextPaused = !userPaused
                                    userPaused = nextPaused
                                    if (!nextPaused) userRequestedPlay = true
                                    scope.launch {
                                        playIconAlpha.snapTo(1f)
                                        if (!nextPaused) {
                                            playIconAlpha.animateTo(
                                                0f,
                                                tween(durationMillis = 520, delayMillis = 160)
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        onDoubleTap = { triggerDoubleTapHeart() }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            if (musicTrack != null && isActiveInFeed) {
                MiniYouTubeAudioAnchor(
                    videoId = musicTrack.videoId,
                    startSec = musicTrack.startSec,
                    clipSec = musicTrack.clipSec,
                    isPlaying = isActiveInFeed && !userPaused && (autoPlayVideos || userRequestedPlay),
                    isMuted = effectiveMuted,
                    shouldPreload = true,
                    onLoadingChange = { musicLoading = it },
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            when {
                isVideoPost && canPlayVideo -> {
                    VideoPlayerBox(
                        videoData = post.videoData,
                        localVideoUri = post.localVideoUri,
                        posterMediaData = post.mediaData,
                        filterName = post.filterName,
                        durationMs = post.videoDurationMs,
                        autoPlay = shouldAutoPlayVideo,
                        showMuteToggle = true,
                        defaultMuted = true,
                        externalMuted = externalMuted,
                        externalPaused = userPaused,
                        showProgressBar = true,
                        showDurationBadge = false,
                        onMuteChange = { muted ->
                            musicMuted = muted
                            onMuteChange?.invoke(muted)
                        },
                        enableTapToPause = false,
                        muteButtonTestTag = "post_mute_button_${post.id}",
                        modifier = Modifier.fillMaxSize()
                    )
                }
                isCarousel -> {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        TuraburaneImage(
                            mediaData = slides[page],
                            contentDescription = "Slide ${page + 1} by ${post.authorUsername}",
                            filterName = post.filterName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1}/${slides.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
                else -> {
                    TuraburaneImage(
                        mediaData = post.mediaData,
                        contentDescription = post.caption.ifBlank { "Post by ${post.authorUsername}" },
                        filterName = post.filterName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (musicTrack != null) {
                if (!(isVideoPost && canPlayVideo)) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 6.dp, bottom = 6.dp)
                            .size(48.dp)
                            .testTag("post_music_mute_button_${post.id}")
                            .clickable(interactionSource = null, indication = null) {
                                val nextMuted = !effectiveMuted
                                musicMuted = nextMuted
                                if (!nextMuted) musicLoading = true
                                onMuteChange?.invoke(nextMuted)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (!effectiveMuted && musicLoading) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (effectiveMuted) Icons.AutoMirrored.Rounded.VolumeOff
                                        else Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = if (effectiveMuted) stringResource(R.string.music_tap_to_unmute)
                                        else stringResource(R.string.music_tap_to_mute),
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isVideoPost && !canPlayVideo) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VideocamOff,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.reel_unavailable_device),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }

            if (isVideoPost && canPlayVideo && (effectivePaused || playIconAlpha.value > 0.01f)) {
                val shownAlpha = when {
                    userPaused -> 1f
                    showPlayIconOnOffCenter -> 0.88f
                    else -> playIconAlpha.value
                }
                val isShowingPlay = effectivePaused
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.58f * shownAlpha),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(64.dp)
                        .testTag(if (isShowingPlay) "post_play_overlay_${post.id}" else "post_pause_overlay_${post.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isShowingPlay) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (isShowingPlay) {
                                stringResource(R.string.reel_play)
                            } else {
                                stringResource(R.string.reel_pause)
                            },
                            tint = Color.White.copy(alpha = shownAlpha),
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }

            if (heartAlpha.value > 0.01f) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = heartAlpha.value),
                    modifier = Modifier
                        .size(96.dp)
                        .scale(heartScale.value)
                )
            }
        }

        // Action bar + optional centered carousel dots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onLikeToggle() }
                    .padding(horizontal = 6.dp, vertical = 10.dp)
                    .testTag("post_like_button_${post.id}")
            ) {
                Icon(
                    imageVector = if (liked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (liked) "Unlike post" else "Like post",
                    tint = if (liked) HeartRed else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(25.dp)
                )
                if (!hideLikeCounts && post.likesCount > 0L) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = MediaUtils.formatCount(post.likesCount),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onCommentClick() }
                    .padding(horizontal = 6.dp, vertical = 10.dp)
                    .testTag("post_comment_button_${post.id}")
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_chat_nav),
                    contentDescription = "Comment on post",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(23.dp)
                )
                if (post.commentsCount > 0L) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = MediaUtils.formatCount(post.commentsCount),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onReupToggle() }
                    .padding(horizontal = 6.dp, vertical = 10.dp)
                    .testTag("post_reup_button_${post.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Repeat,
                    contentDescription = stringResource(if (reupped) R.string.reupped_label else R.string.reup_label),
                    tint = if (reupped) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(23.dp)
                )
                if (post.reupsCount > 0L) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = MediaUtils.formatCount(post.reupsCount),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (reupped) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            IconButton(
                onClick = onShareClick,
                modifier = Modifier.testTag("post_share_button_${post.id}")
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_share),
                    contentDescription = "Share post",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(23.dp)
                )
            }

            if (isCarousel) {
                Spacer(modifier = Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(slides.size) { idx ->
                        val active = pagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .size(if (active) 7.dp else 5.5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.onBackground
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                )
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            IconButton(
                onClick = onSaveToggle,
                modifier = Modifier.testTag("post_save_button_${post.id}")
            ) {
                Icon(
                    imageVector = if (saved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (saved) "Remove bookmark" else "Save post",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(25.dp)
                )
            }
        }

        // Caption & metadata
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
        ) {
            if (post.caption.isNotBlank()) {
                if (authorIsVerified) {
                    val captionBody = formattedCaption("", post.caption)
                    val captionText = remember(post.authorUsername, captionBody) {
                        val user = post.authorUsername.ifBlank { "member" }
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                                append(user)
                            }
                            append(" ")
                            appendInlineContent("verified_badge", "[verified]")
                            append(" ")
                            append(captionBody)
                        }
                    }
                    val inlineContent = remember {
                        mapOf(
                            "verified_badge" to InlineTextContent(
                                Placeholder(
                                    width = 14.sp,
                                    height = 14.sp,
                                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                                )
                            ) {
                                VerifiedBadge(size = 13.dp)
                            }
                        )
                    }
                    Text(
                        text = captionText,
                        inlineContent = inlineContent,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = if (captionExpanded) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { captionExpanded = !captionExpanded }
                    )
                } else {
                    Text(
                        text = formattedCaption(
                            username = post.authorUsername.ifBlank { "member" },
                            caption = post.caption
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = if (captionExpanded) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { captionExpanded = !captionExpanded }
                    )
                }
            }

            if (post.commentsCount > 0L) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (post.commentsCount == 1L) "View 1 comment"
                    else "View all ${post.commentsCount} comments",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clickable { onCommentClick() }
                        .padding(vertical = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = MediaUtils.formatRelativeTime(post.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsBottomSheet(
    post: Post,
    commentsState: UiState<List<Comment>>,
    currentUserId: String,
    verifiedUserIds: Set<String> = emptySet(),
    onDismiss: () -> Unit,
    onSendComment: (String) -> Unit,
    onDeleteComment: (Comment) -> Unit,
    onAuthorClick: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var commentText by remember { mutableStateOf("") }
    val quickEmojis = remember { listOf("❤️", "🙌", "🔥", "👏", "😍", "✨") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(bottom = 12.dp)
        ) {
            Text(
                text = stringResource(R.string.comments),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 12.dp)
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when (commentsState) {
                is UiState.Loading -> {
                    CommentsSkeleton()
                }
                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(commentsState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    if (commentsState.data.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("No comments yet", style = MaterialTheme.typography.titleSmall)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    "Start the conversation.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .padding(horizontal = 14.dp)
                        ) {
                            items(commentsState.data, key = { it.id }) { comment ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    UserAvatar(
                                        avatarData = comment.authorAvatar,
                                        username = comment.authorUsername,
                                        size = 34.dp,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { onAuthorClick(comment.authorId) }
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = comment.authorUsername,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.clickable { onAuthorClick(comment.authorId) }
                                            )
                                            if (verifiedUserIds.contains(comment.authorId)) {
                                                Spacer(modifier = Modifier.width(4.dp))
                                                VerifiedBadge(size = 13.dp)
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = MediaUtils.formatRelativeTime(comment.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = formattedCaption("", comment.text),
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Reply",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.clickable {
                                                commentText = "@${comment.authorUsername} "
                                            }
                                        )
                                    }
                                    if (comment.authorId == currentUserId) {
                                        IconButton(onClick = { onDeleteComment(comment) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete comment",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(quickEmojis) { emoji ->
                    Text(
                        text = emoji,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { commentText += emoji }
                            .padding(4.dp)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { if (it.length <= 500) commentText = it },
                    placeholder = { Text(stringResource(R.string.write_comment)) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("comment_input")
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val trimmed = commentText.trim()
                        if (trimmed.isNotEmpty()) {
                            onSendComment(trimmed)
                            commentText = ""
                        }
                    },
                    enabled = commentText.trim().isNotEmpty(),
                    modifier = Modifier.testTag("send_comment_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send comment",
                        tint = if (commentText.trim().isNotEmpty())
                            MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharePostSheet(
    post: Post,
    users: List<UserProfile>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onSendToUser: (UserProfile) -> Unit,
    onExternalShare: () -> Unit
) {
    val others = remember(users, currentUserId) { users.filter { it.userId != currentUserId } }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Share post",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(modifier = Modifier.height(14.dp))
            if (others.isNotEmpty()) {
                LazyColumn(modifier = Modifier.height(220.dp)) {
                    items(others, key = { it.userId }) { user ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSendToUser(user)
                                    onDismiss()
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(
                                avatarData = user.avatarData,
                                username = user.username,
                                size = 42.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.username, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    user.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    text = "Send",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "Share externally using any app on your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    onExternalShare()
                    onDismiss()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Share via other apps")
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun TuraburaneEmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}
