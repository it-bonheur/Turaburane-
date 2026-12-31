package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MediaUtils
import com.example.data.Post
import com.example.data.ReelPlaylist
import com.example.data.UiState
import com.example.ui.components.ReelsSkeleton
import com.example.ui.components.TuraburaneImage
import com.example.ui.components.UserAvatar
import com.example.ui.components.VideoPlayerBox
import com.example.ui.theme.HeartRed
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ReelsScreen(
    postsState: UiState<List<Post>>,
    currentUserId: String,
    likedPostIds: Set<String>,
    savedPostIds: Set<String>,
    followingIds: Set<String>,
    followerIds: Set<String> = emptySet(),
    verifiedUserIds: Set<String> = emptySet(),
    initialReelId: String = "",
    playlistReelIds: List<String> = emptyList(),
    playlistTitle: String = "",
    reuppedPostIds: Set<String> = emptySet(),
    playlists: List<ReelPlaylist> = emptyList(),
    notInterestedPostIds: Set<String> = emptySet(),
    onLikeToggle: (Post) -> Unit,
    onDoubleTapLike: (Post) -> Unit,
    onCommentClick: (Post) -> Unit,
    onShareClick: (Post) -> Unit,
    onReupToggle: (Post) -> Unit = {},
    onToggleReelInPlaylist: (ReelPlaylist, Post) -> Unit = { _, _ -> },
    onCreatePlaylistWithReel: (String, String, Post) -> Unit = { _, _, _ -> },
    onRecordWatch: (Post) -> Unit = {},
    onCopyLink: (String) -> Unit = {},
    onSaveToggle: (Post) -> Unit,
    onFollowToggle: (String) -> Unit,
    onAuthorClick: (String) -> Unit,
    onEditPost: (Post) -> Unit,
    onDeletePost: (Post) -> Unit,
    onMarkNotInterested: (Post) -> Unit = {},
    onReportReel: (Post) -> Unit = {},
    onCreateReelClick: () -> Unit,
    onBack: (() -> Unit)? = null,
    hasBottomNav: Boolean = false,
    autoPlayVideos: Boolean = true,
    externalMuted: Boolean? = null,
    onMuteChange: ((Boolean) -> Unit)? = null,
    isInPipMode: Boolean = false,
    activeAudioPostId: String? = null,
    isAudioPlaying: Boolean = false,
    isAudioLoading: Boolean = false,
    onTogglePlayAsAudio: (Post) -> Unit = {},
    onToggleAudioPlayPause: () -> Unit = {},
    onAudioMuteChanged: (Boolean) -> Unit = {},
    onEnterPip: (Post) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (onBack != null && !isInPipMode) {
        BackHandler { onBack() }
    }

    val context = LocalContext.current
    val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
    val reels = remember(allPosts, notInterestedPostIds, initialReelId, playlistReelIds) {
        if (playlistReelIds.isNotEmpty()) {
            val map = allPosts.associateBy { it.id }
            playlistReelIds.mapNotNull { map[it] }
        } else {
            allPosts.filter {
                (it.mediaType == "reel" || it.mediaType == "video") &&
                    (it.id == initialReelId || !notInterestedPostIds.contains(it.id))
            }
        }
    }
    var isMuted by remember { mutableStateOf(true) }
    val effectiveMuted = externalMuted ?: isMuted
    var reelForOptions by remember { mutableStateOf<Post?>(null) }
    var reelForPlaylist by remember { mutableStateOf<Post?>(null) }
    val pagerState = rememberPagerState(pageCount = { reels.size.coerceAtLeast(1) })
    val activeReel = reels.getOrNull(pagerState.currentPage)
    val activeReelHasVideo = remember(activeReel) {
        activeReel != null && MediaUtils.hasPlayableVideo(context, activeReel.videoData, activeReel.localVideoUri)
    }

    LaunchedEffect(activeReel?.id) {
        val current = activeReel ?: return@LaunchedEffect
        delay(1500)
        onRecordWatch(current)
    }

    var jumpedToInitial by remember(initialReelId, playlistReelIds) { mutableStateOf(false) }
    LaunchedEffect(initialReelId, reels.size) {
        if (!jumpedToInitial && initialReelId.isNotBlank() && reels.isNotEmpty()) {
            val targetIdx = reels.indexOfFirst { it.id == initialReelId }
            if (targetIdx >= 0) {
                pagerState.scrollToPage(targetIdx)
                jumpedToInitial = true
            }
        } else if (reels.isNotEmpty() && pagerState.currentPage > reels.lastIndex) {
            pagerState.scrollToPage(reels.lastIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when {
            postsState is UiState.Loading -> ReelsSkeleton()
            postsState is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.PlayCircleOutline,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = postsState.message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            reels.isEmpty() -> {
                Image(
                    painter = painterResource(id = R.drawable.img_reel_sunset_1798057315183),
                    contentDescription = "Sunset reel backdrop",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.56f))
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_reels),
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.no_reels_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.no_reels_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Button(
                        onClick = onCreateReelClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Create a Reel")
                    }
                }
            }
            else -> {
                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val reel = reels.getOrNull(page) ?: return@VerticalPager
                    val isAudioModeHere = activeAudioPostId == reel.id
                    ReelPageItem(
                        reel = reel,
                        isCurrentPage = pagerState.currentPage == page && !pagerState.isScrollInProgress,
                        autoPlayVideos = autoPlayVideos,
                        isMuted = effectiveMuted,
                        hasBottomNav = hasBottomNav,
                        isInPipMode = isInPipMode,
                        isAudioOnlyMode = isAudioModeHere,
                        isAudioPlaying = isAudioModeHere && isAudioPlaying,
                        isAudioLoading = isAudioModeHere && isAudioLoading,
                        isOwn = reel.authorId == currentUserId,
                        liked = likedPostIds.contains(reel.id),
                        reupped = reuppedPostIds.contains(reel.id),
                        saved = savedPostIds.contains(reel.id),
                        following = followingIds.contains(reel.authorId),
                        followsYou = followerIds.contains(reel.authorId),
                        authorIsVerified = verifiedUserIds.contains(reel.authorId),
                        onLikeToggle = { onLikeToggle(reel) },
                        onDoubleTapLike = { onDoubleTapLike(reel) },
                        onCommentClick = { onCommentClick(reel) },
                        onReupToggle = { onReupToggle(reel) },
                        onShareClick = { onShareClick(reel) },
                        onSaveToggle = { onSaveToggle(reel) },
                        onFollowToggle = { onFollowToggle(reel.authorId) },
                        onAuthorClick = { onAuthorClick(reel.authorId) },
                        onMoreOptionsClick = { reelForOptions = reel },
                        onToggleAudioPlayPause = onToggleAudioPlayPause,
                        onSwitchToVideo = { onTogglePlayAsAudio(reel) },
                        onToggleMute = {
                            val nextMuted = !effectiveMuted
                            isMuted = nextMuted
                            onMuteChange?.invoke(nextMuted)
                            onAudioMuteChanged(nextMuted)
                        }
                    )
                }
            }
        }

        if (!isInPipMode) {
            // Top subtle scrim for crisp header readability over bright reels
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.58f), Color.Transparent))
                    )
            )

            // Top floating header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("reels_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = playlistTitle.ifBlank { "Reels" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (activeReel != null && (activeReelHasVideo || activeReel.hasMusic())) {
                    IconButton(
                        onClick = {
                            val nextMuted = !isMuted
                            isMuted = nextMuted
                            onAudioMuteChanged(nextMuted)
                        },
                        modifier = Modifier.testTag("reels_mute_toggle")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.42f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff
                                else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (isMuted) "Turn sound on" else "Mute reel",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                if (activeReel != null) {
                    IconButton(
                        onClick = { onEnterPip(activeReel) },
                        modifier = Modifier.testTag("reels_pip_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.42f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = stringResource(R.string.reels_pip_button),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onCreateReelClick,
                    modifier = Modifier.testTag("reels_create_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = "Create Reel",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        val optionsReel = if (!isInPipMode) reelForOptions else null
        if (optionsReel != null) {
            val optAudioActive = activeAudioPostId == optionsReel.id
            ReelMoreOptionsSheet(
                reel = optionsReel,
                isOwn = optionsReel.authorId == currentUserId,
                isSaved = savedPostIds.contains(optionsReel.id),
                isReupped = reuppedPostIds.contains(optionsReel.id),
                isFollowing = followingIds.contains(optionsReel.authorId),
                followsYou = followerIds.contains(optionsReel.authorId),
                isMuted = isMuted,
                isAudioOnlyActive = optAudioActive,
                onDismiss = { reelForOptions = null },
                onToggleReup = {
                    onReupToggle(optionsReel)
                    reelForOptions = null
                },
                onSaveToPlaylist = {
                    val target = optionsReel
                    reelForOptions = null
                    reelForPlaylist = target
                },
                onToggleSave = {
                    onSaveToggle(optionsReel)
                    reelForOptions = null
                },
                onCopyLink = {
                    onCopyLink("https://turaburane.vercel.app/reel/${optionsReel.id}")
                    reelForOptions = null
                },
                onShare = {
                    reelForOptions = null
                    onShareClick(optionsReel)
                },
                onToggleMute = {
                    val nextMuted = !isMuted
                    isMuted = nextMuted
                    onAudioMuteChanged(nextMuted)
                    reelForOptions = null
                },
                onTogglePlayAsAudio = {
                    reelForOptions = null
                    onTogglePlayAsAudio(optionsReel)
                },
                onEnterPip = {
                    reelForOptions = null
                    onEnterPip(optionsReel)
                },
                onViewProfile = {
                    reelForOptions = null
                    onAuthorClick(optionsReel.authorId)
                },
                onToggleFollow = {
                    onFollowToggle(optionsReel.authorId)
                    reelForOptions = null
                },
                onNotInterested = {
                    onMarkNotInterested(optionsReel)
                    reelForOptions = null
                },
                onEdit = {
                    reelForOptions = null
                    onEditPost(optionsReel)
                },
                onDelete = {
                    reelForOptions = null
                    onDeletePost(optionsReel)
                },
                onReport = {
                    onReportReel(optionsReel)
                    reelForOptions = null
                }
            )
        }

        reelForPlaylist?.let { targetReel ->
            AddToPlaylistBottomSheet(
                playlists = playlists,
                reel = targetReel,
                onTogglePlaylist = { playlist -> onToggleReelInPlaylist(playlist, targetReel) },
                onCreateNewPlaylist = { title, desc -> onCreatePlaylistWithReel(title, desc, targetReel) },
                onDismiss = { reelForPlaylist = null }
            )
        }
    }
}

@Composable
private fun ReelPageItem(
    reel: Post,
    isCurrentPage: Boolean,
    autoPlayVideos: Boolean,
    isMuted: Boolean,
    hasBottomNav: Boolean,
    isInPipMode: Boolean = false,
    isAudioOnlyMode: Boolean = false,
    isAudioPlaying: Boolean = false,
    isAudioLoading: Boolean = false,
    isOwn: Boolean,
    liked: Boolean,
    reupped: Boolean = false,
    saved: Boolean,
    following: Boolean,
    followsYou: Boolean = false,
    authorIsVerified: Boolean = false,
    onLikeToggle: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onCommentClick: () -> Unit,
    onReupToggle: () -> Unit = {},
    onShareClick: () -> Unit,
    onSaveToggle: () -> Unit,
    onFollowToggle: () -> Unit,
    onAuthorClick: () -> Unit,
    onMoreOptionsClick: () -> Unit,
    onToggleAudioPlayPause: () -> Unit = {},
    onSwitchToVideo: () -> Unit = {},
    onToggleMute: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val canPlayVideo = remember(reel.videoData, reel.localVideoUri) {
        MediaUtils.hasPlayableVideo(context, reel.videoData, reel.localVideoUri)
    }
    val scope = rememberCoroutineScope()
    val heartScale = remember { Animatable(0f) }
    val heartAlpha = remember { Animatable(0f) }
    val playIconAlpha = remember { Animatable(0f) }
    var isPaused by remember(reel.id, isCurrentPage, autoPlayVideos) {
        mutableStateOf(!autoPlayVideos)
    }
    var userRequestedPlay by remember(reel.id, isCurrentPage) { mutableStateOf(false) }

    // Auto-pause inline reel playback when leaving screen (unless in PiP or background audio mode)
    DisposableEffect(lifecycleOwner, isInPipMode, isAudioOnlyMode) {
        val observer = LifecycleEventObserver { _, event ->
            if ((event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) &&
                !isInPipMode && !isAudioOnlyMode
            ) {
                isPaused = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val motion = rememberInfiniteTransition(label = "reel_motion")
    val zoom by motion.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ken_burns_zoom"
    )
    val discAngle by motion.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "disc_spin"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(reel.id, canPlayVideo) {
                detectTapGestures(
                    onTap = {
                        if (canPlayVideo) {
                            val nextPaused = !isPaused
                            isPaused = nextPaused
                            if (!nextPaused) userRequestedPlay = true
                            scope.launch {
                                playIconAlpha.snapTo(1f)
                                if (!nextPaused) {
                                    playIconAlpha.animateTo(0f, tween(durationMillis = 550, delayMillis = 180))
                                }
                            }
                        }
                    },
                    onDoubleTap = {
                        onDoubleTapLike()
                        scope.launch {
                            heartScale.snapTo(0.4f)
                            heartAlpha.snapTo(1f)
                            heartScale.animateTo(1.2f, spring(Spring.DampingRatioMediumBouncy))
                            heartAlpha.animateTo(0f, tween(340))
                        }
                    }
                )
            }
    ) {
        val reelMusic = remember(reel.musicVideoId, reel.musicTitle, reel.musicArtist, reel.musicThumbnail, reel.musicStartSec, reel.musicClipSec) {
            reel.musicSelection()
        }
        if (reelMusic != null && isCurrentPage && !isAudioOnlyMode) {
            com.example.ui.components.MiniYouTubeAudioAnchor(
                videoId = reelMusic.videoId,
                startSec = reelMusic.startSec,
                clipSec = reelMusic.clipSec,
                isPlaying = isCurrentPage && !isPaused,
                isMuted = isMuted,
                shouldPreload = true,
                modifier = Modifier.align(Alignment.TopStart)
            )
        }
        if (canPlayVideo && !isAudioOnlyMode) {
            VideoPlayerBox(
                videoData = reel.videoData,
                localVideoUri = reel.localVideoUri,
                posterMediaData = reel.mediaData,
                filterName = reel.filterName,
                autoPlay = isCurrentPage && (autoPlayVideos || userRequestedPlay),
                showMuteToggle = false,
                defaultMuted = false,
                externalMuted = if (reelMusic != null) true else isMuted,
                externalPaused = isPaused,
                showProgressBar = !isInPipMode,
                enableTapToPause = false,
                modifier = Modifier.fillMaxSize()
            )
        } else if (isAudioOnlyMode) {
            // Atmospheric audio-only view with spinning album/reel cover art & playback controls
            val coverArt = reel.musicThumbnail.ifBlank { reel.mediaData }
            val audioTitle = when {
                reel.hasMusic() -> reel.musicTitle.ifBlank { "Music" }
                reel.audioTrack.isNotBlank() -> reel.audioTrack
                else -> "${reel.authorUsername} • Original audio"
            }
            val audioArtist = if (reel.hasMusic()) reel.musicArtist else "@${reel.authorUsername}"
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                if (coverArt.isNotBlank()) {
                    TuraburaneImage(
                        mediaData = coverArt,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = 0.28f }
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.65f), Color.Black.copy(alpha = 0.88f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(164.dp)
                            .clip(CircleShape)
                            .border(3.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            .graphicsLayer { if (isAudioPlaying) rotationZ = discAngle }
                            .background(Color(0xFF1F1F23)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (coverArt.isNotBlank()) {
                            TuraburaneImage(
                                mediaData = coverArt,
                                contentDescription = audioTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Headphones,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(64.dp)
                            )
                        }
                        if (isAudioLoading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.48f)),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(22.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isAudioLoading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp)
                            )
                        } else {
                            com.example.ui.components.MusicEqualizerBars(
                                isPlaying = isAudioPlaying && !isMuted,
                                tint = Color.White,
                                maxHeight = 14.dp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isAudioLoading) stringResource(R.string.reels_audio_loading)
                            else stringResource(R.string.reels_audio_mode_active),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = audioTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    if (audioArtist.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = audioArtist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff
                                else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (isMuted) stringResource(R.string.reels_options_unmute)
                                else stringResource(R.string.reels_options_mute),
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        IconButton(
                            onClick = onToggleAudioPlayPause,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .testTag("reel_audio_mode_play_pause")
                        ) {
                            Icon(
                                imageVector = if (isAudioPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(
                                    if (isAudioPlaying) R.string.reels_audio_pause else R.string.reels_audio_play
                                ),
                                tint = Color.Black,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        IconButton(
                            onClick = onSwitchToVideo,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .testTag("reel_switch_to_video")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OndemandVideo,
                                contentDescription = stringResource(R.string.reels_switch_to_video),
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        } else {
            TuraburaneImage(
                mediaData = reel.mediaData,
                contentDescription = reel.caption.ifBlank { "Reel by ${reel.authorUsername}" },
                filterName = reel.filterName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                    }
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.68f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VideocamOff,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.reel_unavailable_device),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }

        if (!isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))
                    )
            )

            if (heartAlpha.value > 0.01f) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = heartAlpha.value),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(104.dp)
                        .scale(heartScale.value)
                )
            }

            if (canPlayVideo && !isAudioOnlyMode && (isPaused || playIconAlpha.value > 0.01f)) {
                val shownAlpha = if (isPaused) 1f else playIconAlpha.value
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.6f * shownAlpha),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(66.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (isPaused) "Play reel" else "Pause reel",
                            tint = Color.White.copy(alpha = shownAlpha),
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }

            // Right-side vertical engagement rail
            Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 8.dp, bottom = if (hasBottomNav) 108.dp else 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onLikeToggle) {
                    Icon(
                        imageVector = if (liked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Like reel",
                        tint = if (liked) HeartRed else Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Text(
                    text = MediaUtils.formatCount(reel.likesCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onCommentClick) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_chat_nav),
                        contentDescription = "Comment on reel",
                        tint = Color.White,
                        modifier = Modifier.size(27.dp)
                    )
                }
                Text(
                    text = MediaUtils.formatCount(reel.commentsCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onReupToggle,
                    modifier = Modifier.testTag("reel_reup_button_${reel.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Repeat,
                        contentDescription = stringResource(if (reupped) R.string.reupped_label else R.string.reup_label),
                        tint = if (reupped) MaterialTheme.colorScheme.primary else Color.White,
                        modifier = Modifier.size(27.dp)
                    )
                }
                if (reel.reupsCount > 0L) {
                    Text(
                        text = MediaUtils.formatCount(reel.reupsCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
            IconButton(onClick = onShareClick) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_share),
                    contentDescription = "Share reel",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            IconButton(onClick = onSaveToggle) {
                Icon(
                    imageVector = if (saved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = "Save reel",
                    tint = Color.White,
                    modifier = Modifier.size(27.dp)
                )
            }
            IconButton(
                onClick = onMoreOptionsClick,
                modifier = Modifier.testTag("reel_more_options_${reel.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Reel options",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .rotate(discAngle)
                    .clip(RoundedCornerShape(8.dp))
                    .border(2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                    .background(Color(0xFF1F1F23)),
                contentAlignment = Alignment.Center
            ) {
                if (reel.musicThumbnail.isNotBlank()) {
                    TuraburaneImage(
                        mediaData = reel.musicThumbnail,
                        contentDescription = reel.musicTitle.ifBlank { "Music cover" },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Bottom author info & caption
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.78f)
                .navigationBarsPadding()
                .padding(start = 16.dp, bottom = if (hasBottomNav) 98.dp else 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(
                    avatarData = reel.authorAvatar,
                    username = reel.authorUsername,
                    size = 38.dp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onAuthorClick() }
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = reel.authorUsername,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.clickable { onAuthorClick() }
                )
                if (authorIsVerified) {
                    Spacer(modifier = Modifier.width(4.dp))
                    com.example.ui.components.VerifiedBadge(size = 15.dp)
                }
                if (!isOwn) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (following) Color.White.copy(alpha = 0.2f) else Color.White,
                        modifier = Modifier
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.9f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onFollowToggle() }
                    ) {
                        Text(
                            text = when {
                                following -> "Following"
                                followsYou -> "Follow back"
                                else -> "Follow"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (following) Color.White else Color.Black,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (reel.caption.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = reel.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (reel.hasMusic()) {
                    com.example.ui.components.MusicEqualizerBars(
                        isPlaying = isCurrentPage && !isPaused && !isMuted,
                        tint = Color.White,
                        maxHeight = 12.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = when {
                        reel.hasMusic() -> "${reel.musicTitle} • ${reel.musicArtist}".trim(' ', '•')
                        reel.audioTrack.isNotBlank() -> reel.audioTrack
                        else -> "${reel.authorUsername} • Original audio"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        } // end !isInPipMode
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReelMoreOptionsSheet(
    reel: Post,
    isOwn: Boolean,
    isSaved: Boolean,
    isReupped: Boolean = false,
    isFollowing: Boolean,
    followsYou: Boolean,
    isMuted: Boolean,
    isAudioOnlyActive: Boolean = false,
    onDismiss: () -> Unit,
    onToggleReup: () -> Unit = {},
    onSaveToPlaylist: () -> Unit = {},
    onToggleSave: () -> Unit,
    onCopyLink: () -> Unit,
    onShare: () -> Unit,
    onToggleMute: () -> Unit,
    onTogglePlayAsAudio: () -> Unit = {},
    onEnterPip: () -> Unit = {},
    onViewProfile: () -> Unit,
    onToggleFollow: () -> Unit,
    onNotInterested: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Instagram-style top circular quick actions row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ReelSheetCircleAction(
                    icon = Icons.Rounded.Repeat,
                    label = stringResource(if (isReupped) R.string.reupped_label else R.string.reup_label),
                    testTag = "reel_opt_reup",
                    onClick = onToggleReup
                )
                ReelSheetCircleAction(
                    icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    label = stringResource(if (isSaved) R.string.reels_options_saved else R.string.reels_options_save),
                    testTag = "reel_opt_save",
                    onClick = onToggleSave
                )
                ReelSheetCircleAction(
                    icon = Icons.Outlined.Link,
                    label = stringResource(R.string.reels_options_copy_link),
                    testTag = "reel_opt_copy_link",
                    onClick = onCopyLink
                )
                ReelSheetCircleAction(
                    icon = Icons.AutoMirrored.Outlined.Send,
                    label = stringResource(R.string.reels_options_share),
                    testTag = "reel_opt_share",
                    onClick = onShare
                )
            }

            // Primary grouped action card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ReelSheetRow(
                        icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        label = stringResource(R.string.playlist_save_to),
                        testTag = "reel_opt_save_to_playlist",
                        onClick = onSaveToPlaylist
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), thickness = 0.5.dp)
                    ReelSheetRow(
                        icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        label = stringResource(if (isMuted) R.string.reels_options_unmute else R.string.reels_options_mute),
                        testTag = "reel_opt_mute",
                        onClick = onToggleMute
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), thickness = 0.5.dp)
                    ReelSheetRow(
                        icon = if (isAudioOnlyActive) Icons.Rounded.OndemandVideo else Icons.Rounded.Headphones,
                        label = stringResource(
                            if (isAudioOnlyActive) R.string.reels_switch_to_video
                            else R.string.reels_play_as_audio
                        ),
                        testTag = "reel_opt_play_audio",
                        onClick = onTogglePlayAsAudio
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), thickness = 0.5.dp)
                    ReelSheetRow(
                        icon = Icons.Rounded.PictureInPictureAlt,
                        label = stringResource(R.string.reels_pip_button),
                        testTag = "reel_opt_pip",
                        onClick = onEnterPip
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), thickness = 0.5.dp)
                    ReelSheetRow(
                        icon = Icons.Outlined.Person,
                        label = "${stringResource(R.string.reels_options_view_profile)} (@${reel.authorUsername})",
                        testTag = "reel_opt_profile",
                        onClick = onViewProfile
                    )
                    if (!isOwn) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), thickness = 0.5.dp)
                        ReelSheetRow(
                            icon = Icons.Rounded.Favorite,
                            label = when {
                                isFollowing -> stringResource(R.string.following)
                                followsYou -> stringResource(R.string.follow_back)
                                else -> stringResource(R.string.follow)
                            },
                            testTag = "reel_opt_follow",
                            onClick = onToggleFollow
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), thickness = 0.5.dp)
                        ReelSheetRow(
                            icon = Icons.Outlined.VisibilityOff,
                            label = stringResource(R.string.reels_options_not_interested),
                            testTag = "reel_opt_not_interested",
                            onClick = onNotInterested
                        )
                    }
                }
            }

            // Owner edit/delete OR report card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (isOwn) {
                        ReelSheetRow(
                            icon = Icons.Rounded.Edit,
                            label = stringResource(R.string.reels_options_edit),
                            testTag = "reel_opt_edit",
                            onClick = onEdit
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), thickness = 0.5.dp)
                        ReelSheetRow(
                            icon = Icons.Rounded.DeleteOutline,
                            label = stringResource(R.string.reels_options_delete),
                            tint = MaterialTheme.colorScheme.error,
                            testTag = "reel_opt_delete",
                            onClick = onDelete
                        )
                    } else {
                        ReelSheetRow(
                            icon = Icons.Outlined.Flag,
                            label = stringResource(R.string.reels_options_report),
                            tint = MaterialTheme.colorScheme.error,
                            testTag = "reel_opt_report",
                            onClick = onReport
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReelSheetCircleAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun ReelSheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
