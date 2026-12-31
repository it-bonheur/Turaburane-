package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CREATE_CATEGORIES
import com.example.data.MediaUtils
import com.example.data.PhotoFilter
import com.example.ui.components.TuraburaneImage
import com.example.ui.components.VideoPlayerBox
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

enum class CreateMode(val label: String, val studioTitle: String) {
    POST("POST", "New post"),
    STORY("STORY", "Add to story"),
    REEL("REEL", "New reel")
}

private const val MAX_CAROUSEL_ITEMS = 4
private const val MAX_CREATE_CAPTION_LENGTH = 1000

@Composable
fun CreateScreen(
    isPublishing: Boolean,
    publishError: String?,
    initialMode: CreateMode = CreateMode.POST,
    onClose: () -> Unit = {},
    onClearError: () -> Unit,
    onPublishPost: (
        mediaData: String,
        mediaType: String,
        caption: String,
        location: String,
        category: String,
        audioTrack: String,
        filterName: String,
        videoData: String,
        localVideoUri: String,
        videoDurationMs: Long,
        extraMedia: List<String>,
        music: com.example.data.YouTubeTrackSelection?,
        reset: () -> Unit
    ) -> Unit,
    onPublishStory: (
        mediaData: String,
        caption: String,
        filterName: String,
        mediaType: String,
        videoData: String,
        localVideoUri: String,
        videoDurationMs: Long,
        music: com.example.data.YouTubeTrackSelection?,
        reset: () -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colorScheme = MaterialTheme.colorScheme

    var mode by remember(initialMode) { mutableStateOf(initialMode) }
    var step by remember { mutableIntStateOf(0) } // 0 = media studio, 1 = share details
    var selectedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var isVideoSelected by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf(PhotoFilter.ORIGINAL) }
    var caption by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(CREATE_CATEGORIES.first()) }
    var audioTrack by remember { mutableStateOf("") }
    var selectedMusic by remember { mutableStateOf<com.example.data.YouTubeTrackSelection?>(null) }
    var encodingError by remember { mutableStateOf<String?>(null) }
    var isEncoding by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val quickHashtags = remember {
        listOf("#turaburane", "#photography", "#travel", "#reels", "#kigali", "#vibes")
    }

    val hasDraft = selectedUris.isNotEmpty() || caption.isNotBlank() || location.isNotBlank()

    val requestClose: () -> Unit = {
        if (hasDraft && !isPublishing && !isEncoding) {
            showDiscardDialog = true
        } else if (!isPublishing && !isEncoding) {
            onClose()
        }
    }

    BackHandler {
        when {
            isPublishing || isEncoding -> Unit
            step == 1 -> step = 0
            hasDraft -> showDiscardDialog = true
            else -> onClose()
        }
    }

    LaunchedEffect(initialMode) {
        mode = initialMode
        step = 0
    }

    // Single Photo or Video picker (zero permissions, Play compliant)
    val singleMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUris = listOf(uri)
            isVideoSelected = MediaUtils.isVideoUri(context, uri)
            encodingError = null
            onClearError()
        }
    }

    // Dedicated Video picker for reels/video posts/video stories
    val videoOnlyPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUris = listOf(uri)
            isVideoSelected = true
            selectedFilter = PhotoFilter.ORIGINAL
            encodingError = null
            onClearError()
        }
    }

    // Multi-photo Carousel picker (up to 4 photos)
    val carouselPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = MAX_CAROUSEL_ITEMS)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedUris = uris.take(MAX_CAROUSEL_ITEMS)
            isVideoSelected = uris.size == 1 && MediaUtils.isVideoUri(context, uris.first())
            if (isVideoSelected) {
                selectedFilter = PhotoFilter.ORIGINAL
            }
            encodingError = null
            onClearError()
        }
    }

    val openPrimaryPicker: () -> Unit = {
        when (mode) {
            CreateMode.REEL -> videoOnlyPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
            )
            CreateMode.POST, CreateMode.STORY -> singleMediaPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
            )
        }
    }

    val resetForm: () -> Unit = {
        selectedUris = emptyList()
        isVideoSelected = false
        selectedFilter = PhotoFilter.ORIGINAL
        caption = ""
        location = ""
        audioTrack = ""
        selectedMusic = null
        encodingError = null
        step = 0
        onClearError()
    }

    val errSelectFirst = stringResource(R.string.create_error_select_first)
    val errVideo = stringResource(R.string.create_error_video)
    val errPhotos = stringResource(R.string.create_error_photos)
    val errPhoto = stringResource(R.string.create_error_photo)

    val performPublish: () -> Unit = {
        if (!isPublishing && !isEncoding) {
            val uris = selectedUris
            if (uris.isEmpty()) {
                encodingError = errSelectFirst
            } else {
                encodingError = null
                onClearError()
                isEncoding = true
                scope.launch {
                    try {
                        if (isVideoSelected) {
                            val processed = MediaUtils.processVideoUri(
                                context = context,
                                uri = uris.first(),
                                filter = PhotoFilter.ORIGINAL
                            )
                            isEncoding = false
                            if (processed == null) {
                                encodingError = errVideo
                            } else if (processed.uploadError != null) {
                                encodingError = context.getString(
                                    R.string.cloudinary_upload_failed,
                                    processed.uploadError
                                )
                            } else {
                                when (mode) {
                                    CreateMode.STORY -> onPublishStory(
                                        processed.thumbnailBase64,
                                        caption,
                                        "Original",
                                        "video",
                                        processed.videoDataBase64,
                                        processed.localVideoPath,
                                        processed.durationMs,
                                        selectedMusic,
                                        resetForm
                                    )
                                    CreateMode.POST -> onPublishPost(
                                        processed.thumbnailBase64,
                                        "video",
                                        caption,
                                        location,
                                        category,
                                        selectedMusic?.displayLabel() ?: audioTrack,
                                        "Original",
                                        processed.videoDataBase64,
                                        processed.localVideoPath,
                                        processed.durationMs,
                                        emptyList(),
                                        selectedMusic,
                                        resetForm
                                    )
                                    CreateMode.REEL -> onPublishPost(
                                        processed.thumbnailBase64,
                                        "reel",
                                        caption,
                                        location,
                                        category,
                                        selectedMusic?.displayLabel() ?: audioTrack,
                                        "Original",
                                        processed.videoDataBase64,
                                        processed.localVideoPath,
                                        processed.durationMs,
                                        emptyList(),
                                        selectedMusic,
                                        resetForm
                                    )
                                }
                            }
                        } else if (uris.size > 1 && mode == CreateMode.POST) {
                            val encodedSlides = uris.mapNotNull { u ->
                                MediaUtils.uploadOrEncodeImage(
                                    context = context,
                                    uri = u,
                                    filter = selectedFilter,
                                    maxDim = 640,
                                    maxBytes = 150_000
                                )
                            }
                            isEncoding = false
                            if (encodedSlides.isEmpty()) {
                                encodingError = errPhotos
                            } else {
                                onPublishPost(
                                    encodedSlides.first(),
                                    if (encodedSlides.size > 1) "carousel" else "photo",
                                    caption,
                                    location,
                                    category,
                                    selectedMusic?.displayLabel() ?: "",
                                    "Original",
                                    "",
                                    "",
                                    0L,
                                    encodedSlides.drop(1),
                                    selectedMusic,
                                    resetForm
                                )
                            }
                        } else {
                            val encoded = MediaUtils.uploadOrEncodeImage(
                                context = context,
                                uri = uris.first(),
                                filter = selectedFilter
                            )
                            isEncoding = false
                            if (encoded == null) {
                                encodingError = errPhoto
                            } else {
                                when (mode) {
                                    CreateMode.STORY -> onPublishStory(
                                        encoded, caption, "Original", "photo", "", "", 0L, selectedMusic, resetForm
                                    )
                                    CreateMode.POST -> onPublishPost(
                                        encoded, "photo", caption, location, category, selectedMusic?.displayLabel() ?: "", "Original",
                                        "", "", 0L, emptyList(), selectedMusic, resetForm
                                    )
                                    CreateMode.REEL -> onPublishPost(
                                        encoded, "reel", caption, location, category, selectedMusic?.displayLabel() ?: audioTrack, "Original",
                                        "", "", 0L, emptyList(), selectedMusic, resetForm
                                    )
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        isEncoding = false
                        throw e
                    } catch (_: Exception) {
                        isEncoding = false
                        encodingError = if (isVideoSelected) errVideo else errPhoto
                    }
                }
            }
        }
    }

    if (showDiscardDialog) {
        DiscardDraftDialog(
            onConfirmDiscard = {
                showDiscardDialog = false
                resetForm()
                onClose()
            },
            onDismiss = { showDiscardDialog = false }
        )
    }

    val displayError = encodingError ?: publishError

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                if (targetState > initialState) {
                    (slideInHorizontally { it / 3 } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally { -it / 3 } + fadeOut(tween(150)))
                } else {
                    (slideInHorizontally { -it / 3 } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally { it / 3 } + fadeOut(tween(150)))
                }
            },
            label = "create_step",
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) { currentStep ->
            if (currentStep == 0) {
                CreateMediaStudioStep(
                    mode = mode,
                    selectedUris = selectedUris,
                    isVideoSelected = isVideoSelected,
                    selectedFilter = selectedFilter,
                    onClose = requestClose,
                    onSelectMode = { nextMode ->
                        mode = nextMode
                        if (nextMode != CreateMode.POST && selectedUris.size > 1) {
                            selectedUris = listOf(selectedUris.first())
                        }
                        encodingError = null
                    },
                    onPickPrimary = openPrimaryPicker,
                    onPickPhoto = {
                        singleMediaPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onPickVideo = {
                        videoOnlyPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    onPickCarousel = {
                        carouselPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onRemoveSlide = { index ->
                        if (index in selectedUris.indices) {
                            val updated = selectedUris.toMutableList().apply { removeAt(index) }
                            selectedUris = updated
                            if (updated.isEmpty()) {
                                isVideoSelected = false
                                selectedFilter = PhotoFilter.ORIGINAL
                            }
                        }
                    },
                    onSelectFilter = { selectedFilter = it },
                    onClearSelection = {
                        selectedUris = emptyList()
                        isVideoSelected = false
                        selectedFilter = PhotoFilter.ORIGINAL
                    },
                    onNext = {
                        if (selectedUris.isEmpty()) {
                            openPrimaryPicker()
                        } else {
                            encodingError = null
                            onClearError()
                            step = 1
                        }
                    }
                )
            } else {
                CreateShareDetailsStep(
                    mode = mode,
                    selectedUris = selectedUris,
                    isVideoSelected = isVideoSelected,
                    selectedFilter = selectedFilter,
                    caption = caption,
                    location = location,
                    category = category,
                    audioTrack = audioTrack,
                    selectedMusic = selectedMusic,
                    quickHashtags = quickHashtags,
                    isBusy = isPublishing || isEncoding,
                    error = displayError,
                    onBack = { step = 0 },
                    onCaptionChange = { caption = it },
                    onLocationChange = { location = it },
                    onCategoryChange = { category = it },
                    onAudioTrackChange = { audioTrack = it },
                    onSelectMusic = { track ->
                        selectedMusic = track
                        if (track != null) audioTrack = track.displayLabel()
                    },
                    onAppendTag = { tag ->
                        val alreadyPresent = caption
                            .split(Regex("\\s+"))
                            .any { it.equals(tag, ignoreCase = true) }
                        if (!alreadyPresent) {
                            val candidate = if (caption.isBlank()) tag else "${caption.trimEnd()} $tag"
                            if (candidate.length <= MAX_CREATE_CAPTION_LENGTH) {
                                caption = candidate
                            }
                        }
                    },
                    onShare = performPublish
                )
            }
        }
    }
}

@Composable
private fun CreateMediaStudioStep(
    mode: CreateMode,
    selectedUris: List<Uri>,
    isVideoSelected: Boolean,
    selectedFilter: PhotoFilter,
    onClose: () -> Unit,
    onSelectMode: (CreateMode) -> Unit,
    onPickPrimary: () -> Unit,
    onPickPhoto: () -> Unit,
    onPickVideo: () -> Unit,
    onPickCarousel: () -> Unit,
    onRemoveSlide: (Int) -> Unit,
    onSelectFilter: (PhotoFilter) -> Unit,
    onClearSelection: () -> Unit,
    onNext: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { selectedUris.size.coerceAtLeast(1) })

    LaunchedEffect(selectedUris.size) {
        if (selectedUris.isNotEmpty() && pagerState.currentPage >= selectedUris.size) {
            pagerState.scrollToPage(selectedUris.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("create_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.create_discard_confirm),
                    tint = colorScheme.onBackground,
                    modifier = Modifier.size(26.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = when {
                        mode == CreateMode.POST && selectedUris.size > 1 ->
                            stringResource(R.string.create_carousel_title, selectedUris.size)
                        mode == CreateMode.POST && isVideoSelected ->
                            stringResource(R.string.create_video_post)
                        mode == CreateMode.STORY ->
                            stringResource(R.string.create_new_story)
                        mode == CreateMode.REEL ->
                            stringResource(R.string.create_new_reel)
                        else ->
                            stringResource(R.string.create_new_post)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.create_step_1),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = onNext,
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedUris.isEmpty()) colorScheme.surfaceVariant else colorScheme.primary,
                    contentColor = if (selectedUris.isEmpty()) colorScheme.onSurface else colorScheme.onPrimary
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .padding(vertical = 4.dp)
                    .testTag("create_next_button")
            ) {
                Text(
                    text = if (selectedUris.isEmpty()) {
                        stringResource(R.string.create_select)
                    } else {
                        stringResource(R.string.create_next)
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }

        HorizontalDivider(color = colorScheme.outlineVariant, thickness = 0.5.dp)

        // Main Studio Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            val canvasAspect = if (mode == CreateMode.POST) 0.85f else 0.62f
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(canvasAspect, matchHeightConstraintsFirst = true)
                    .clip(RoundedCornerShape(24.dp))
                    .background(colorScheme.surface)
                    .border(1.dp, colorScheme.outlineVariant, RoundedCornerShape(24.dp))
            ) {
                if (selectedUris.isEmpty()) {
                    // Clean theme-adaptive empty studio card
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        colorScheme.surface
                                    )
                                )
                            )
                            .clickable(onClick = onPickPrimary)
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .clip(CircleShape)
                                .background(colorScheme.primary.copy(alpha = 0.1f))
                                .border(1.dp, colorScheme.outlineVariant, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when (mode) {
                                        CreateMode.REEL -> Icons.Rounded.Movie
                                        CreateMode.STORY -> Icons.Rounded.AutoAwesome
                                        CreateMode.POST -> Icons.Rounded.AddPhotoAlternate
                                    },
                                    contentDescription = null,
                                    tint = colorScheme.onPrimary,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Text(
                            text = when (mode) {
                                CreateMode.POST -> stringResource(R.string.create_empty_post_title)
                                CreateMode.STORY -> stringResource(R.string.create_empty_story_title)
                                CreateMode.REEL -> stringResource(R.string.create_empty_reel_title)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = when (mode) {
                                CreateMode.POST -> stringResource(R.string.create_empty_post_sub)
                                CreateMode.STORY -> stringResource(R.string.create_empty_story_sub)
                                CreateMode.REEL -> stringResource(R.string.create_empty_reel_sub)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(26.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (mode != CreateMode.REEL) {
                                StudioPickerCard(
                                    icon = Icons.Rounded.PhotoCamera,
                                    label = stringResource(R.string.create_pick_photo),
                                    subtitle = stringResource(R.string.create_pick_photo_sub),
                                    onClick = onPickPhoto,
                                    testTag = "pick_photo_button",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            StudioPickerCard(
                                icon = Icons.Rounded.Videocam,
                                label = stringResource(R.string.create_pick_video),
                                subtitle = stringResource(R.string.create_pick_video_sub),
                                onClick = onPickVideo,
                                testTag = "pick_video_button",
                                modifier = Modifier.weight(1f)
                            )
                            if (mode == CreateMode.POST) {
                                StudioPickerCard(
                                    icon = Icons.Rounded.Collections,
                                    label = stringResource(R.string.create_pick_multi),
                                    subtitle = stringResource(R.string.create_pick_multi_sub),
                                    onClick = onPickCarousel,
                                    testTag = "pick_carousel_button",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                } else {
                    // Live media preview
                    when {
                        isVideoSelected -> {
                            VideoPlayerBox(
                                videoData = "",
                                localVideoUri = selectedUris.first().toString(),
                                posterMediaData = "",
                                filterName = "Original",
                                autoPlay = true,
                                showMuteToggle = true,
                                defaultMuted = false,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        selectedUris.size > 1 -> {
                            Box(modifier = Modifier.fillMaxSize()) {
                                HorizontalPager(
                                    state = pagerState,
                                    modifier = Modifier.fillMaxSize()
                                ) { page ->
                                    val uri = selectedUris.getOrNull(page) ?: return@HorizontalPager
                                    TuraburaneImage(
                                        mediaData = uri.toString(),
                                        contentDescription = "${page + 1}",
                                        filterName = selectedFilter.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = "${(pagerState.currentPage + 1).coerceAtMost(selectedUris.size)}/${selectedUris.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 18.dp),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    repeat(selectedUris.size) { i ->
                                        Box(
                                            modifier = Modifier
                                                .size(if (pagerState.currentPage == i) 7.dp else 5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (pagerState.currentPage == i) Color.White
                                                    else Color.White.copy(alpha = 0.45f)
                                                )
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.62f),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(10.dp)
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable { onRemoveSlide(pagerState.currentPage) }
                                ) {
                                    Box(
                                        modifier = Modifier.size(48.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.create_remove_media),
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
                            TuraburaneImage(
                                mediaData = selectedUris.first().toString(),
                                contentDescription = stringResource(R.string.create_new_post),
                                filterName = selectedFilter.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Top-left clear button (48.dp touch target)
                    IconButton(
                        onClick = onClearSelection,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.58f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.create_remove_media),
                            tint = Color.White
                        )
                    }

                    // Bottom-right quick replace / multi tools
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (mode == CreateMode.POST) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.62f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable(onClick = onPickCarousel)
                            ) {
                                Box(
                                    modifier = Modifier.size(48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Collections,
                                        contentDescription = stringResource(R.string.create_pick_multi),
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color.Black.copy(alpha = 0.66f),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .clickable(onClick = onPickPrimary)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = if (mode == CreateMode.REEL) Icons.Rounded.Videocam else Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = stringResource(R.string.create_replace_media),
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.create_replace_media),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Carousel slide manager strip when multiple photos are selected
        if (selectedUris.size > 1 && !isVideoSelected) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                itemsIndexed(selectedUris) { index, uri ->
                    val isCurrent = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = if (isCurrent) 2.5.dp else 1.dp,
                                color = if (isCurrent) colorScheme.primary else colorScheme.outlineVariant,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(index) }
                            }
                    ) {
                        TuraburaneImage(
                            mediaData = uri.toString(),
                            contentDescription = "${index + 1}",
                            filterName = selectedFilter.label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(3.dp)
                        ) {
                            Text(
                                text = "${index + 1}",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }

        // Live horizontal filter strip when a photo is selected
        if (selectedUris.isNotEmpty() && !isVideoSelected) {
            Text(
                text = stringResource(R.string.create_filter_label),
                style = MaterialTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(PhotoFilter.entries) { filter ->
                    val selected = filter == selectedFilter
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectFilter(filter) }
                            .padding(2.dp)
                    ) {
                        TuraburaneImage(
                            mediaData = selectedUris.first().toString(),
                            contentDescription = filter.label,
                            filterName = filter.label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) colorScheme.primary else colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) colorScheme.onBackground else colorScheme.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        // Bottom mode switcher capsule: POST  STORY  REEL
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = colorScheme.surfaceVariant.copy(alpha = 0.72f),
                tonalElevation = 0.dp,
                shadowElevation = 2.dp,
                modifier = Modifier.border(0.75.dp, colorScheme.outlineVariant, RoundedCornerShape(30.dp))
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CreateMode.entries.forEach { item ->
                        val active = item == mode
                        val pillColor by animateColorAsState(
                            targetValue = if (active) colorScheme.primary else Color.Transparent,
                            animationSpec = tween(180),
                            label = "mode_pill_${item.name}"
                        )
                        val contentColor by animateColorAsState(
                            targetValue = if (active) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                            animationSpec = tween(180),
                            label = "mode_text_${item.name}"
                        )
                        val label = when (item) {
                            CreateMode.POST -> stringResource(R.string.create_mode_post)
                            CreateMode.STORY -> stringResource(R.string.create_mode_story)
                            CreateMode.REEL -> stringResource(R.string.create_mode_reel)
                        }
                        val modeIcon = when (item) {
                            CreateMode.POST -> Icons.Rounded.GridOn
                            CreateMode.STORY -> Icons.Rounded.AutoAwesome
                            CreateMode.REEL -> Icons.Rounded.Movie
                        }

                        Row(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(pillColor)
                                .clickable { onSelectMode(item) }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("create_mode_${item.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = modeIcon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = label,
                                color = contentColor,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                letterSpacing = 0.6.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioPickerCard(
    icon: ImageVector,
    label: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "picker_scale"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colorScheme.surfaceVariant.copy(alpha = 0.72f),
        modifier = modifier
            .scale(scale)
            .widthIn(min = 84.dp)
            .heightIn(min = 96.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(0.75.dp, colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colorScheme.background)
                    .border(0.5.dp, colorScheme.outlineVariant, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = colorScheme.onBackground,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
