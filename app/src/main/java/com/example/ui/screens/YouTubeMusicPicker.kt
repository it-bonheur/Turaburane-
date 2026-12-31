package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.YouTubeMusicRepository
import com.example.data.YouTubeMusicResult
import com.example.data.YouTubeTrack
import com.example.data.YouTubeTrackSelection
import com.example.ui.components.MusicEqualizerBars
import com.example.ui.components.TuraburaneImage
import com.example.ui.components.YouTubeMusicEmbedPlayer
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private val MUSIC_BROWSE_GENRES = listOf(
    "Afrobeats" to "afrobeats official audio",
    "Amapiano" to "amapiano hits 2025",
    "Pop" to "pop hits official audio",
    "Hip-Hop" to "hip hop hits clean",
    "R&B" to "rnb chill official audio",
    "Gospel" to "gospel worship songs",
    "Acoustic" to "acoustic chill covers",
    "Lo-Fi" to "lofi beats chill"
)

private val CLIP_DURATIONS = listOf(15, 30, 60)

/**
 * Instagram-style Music picker backed by YouTube Data API v3.
 * Supports trending songs ("For you"), mood/genre browsing ("Browse"), live search,
 * inline preview playback, and opens the interactive clip trimmer when a track is selected.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstagramMusicPickerSheet(
    initialSelection: YouTubeTrackSelection? = null,
    onSelectTrack: (YouTubeTrackSelection) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = For you, 1 = Browse
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var tracks by remember { mutableStateOf<List<YouTubeTrack>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var missingKey by remember { mutableStateOf(!YouTubeMusicRepository.isConfigured()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var previewVideoId by remember { mutableStateOf<String?>(null) }
    var isPreviewLoading by remember { mutableStateOf(false) }
    var previewError by remember { mutableStateOf(false) }
    var trimmingTrack by remember { mutableStateOf<YouTubeTrack?>(null) }
    var retryTick by remember { mutableIntStateOf(0) }

    // Fetch trending or debounced search / genre results
    LaunchedEffect(query, activeTab, selectedGenre, retryTick) {
        if (!YouTubeMusicRepository.isConfigured()) {
            missingKey = true
            isLoading = false
            return@LaunchedEffect
        }
        missingKey = false
        errorMessage = null
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            delay(260L)
        }
        isLoading = true
        val effectiveResult = when {
            trimmed.isNotEmpty() -> YouTubeMusicRepository.searchMusic(trimmed)
            activeTab == 1 && !selectedGenre.isNullOrBlank() -> {
                val genreQuery = MUSIC_BROWSE_GENRES.firstOrNull { it.first == selectedGenre }?.second
                    ?: selectedGenre!!
                YouTubeMusicRepository.searchMusic(genreQuery)
            }
            else -> YouTubeMusicRepository.fetchTrendingMusic()
        }
        isLoading = false
        when (effectiveResult) {
            is YouTubeMusicResult.Success -> tracks = effectiveResult.tracks
            is YouTubeMusicResult.MissingApiKey -> missingKey = true
            is YouTubeMusicResult.Error -> {
                errorMessage = effectiveResult.message
                tracks = emptyList()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(600.dp)
                .navigationBarsPadding()
                .testTag("music_picker_sheet")
        ) {
            // Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.music_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            // Search bar
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.music_search_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("music_search_input")
            )

            // For you / Browse tabs
            if (query.isBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    listOf(
                        stringResource(R.string.music_tab_for_you),
                        stringResource(R.string.music_tab_browse)
                    ).forEachIndexed { idx, label ->
                        val selected = activeTab == idx
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    activeTab = idx
                                    if (idx == 0) selectedGenre = null
                                }
                                .padding(vertical = 8.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.onSurface
                                        else Color.Transparent
                                    )
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)

                if (activeTab == 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(MUSIC_BROWSE_GENRES, key = { it.first }) { (genre, _) ->
                            val isSelected = selectedGenre == genre
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        selectedGenre = if (isSelected) null else genre
                                    }
                            ) {
                                Text(
                                    text = genre,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.surface
                                    else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Compact visible preview bar when a user taps a track's preview button
            val previewTrack = remember(previewVideoId, tracks) {
                tracks.firstOrNull { it.videoId == previewVideoId }
            }
            if (!previewVideoId.isNullOrBlank() && trimmingTrack == null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(156.dp)
                                .height(88.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black)
                        ) {
                            YouTubeMusicEmbedPlayer(
                                videoId = previewVideoId!!,
                                startSec = 0,
                                clipSec = 60,
                                isPlaying = true,
                                isMuted = false,
                                showControls = true,
                                onLoadingChange = { isPreviewLoading = it },
                                onPlaybackError = {
                                    isPreviewLoading = false
                                    previewError = true
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isPreviewLoading && !previewError) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(14.dp)
                                    )
                                } else {
                                    MusicEqualizerBars(
                                        isPlaying = !previewError,
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = previewTrack?.title ?: stringResource(R.string.music_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (previewError) {
                                Text(
                                    text = stringResource(R.string.music_playback_error),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else if (isPreviewLoading) {
                                Text(
                                    text = stringResource(R.string.music_loading),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else if (!previewTrack?.artist.isNullOrBlank()) {
                                Text(
                                    text = previewTrack.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = {
                            previewVideoId = null
                            isPreviewLoading = false
                            previewError = false
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Stop preview")
                        }
                    }
                }
            }

            when {
                missingKey -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.music_missing_key_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.music_missing_key_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                errorMessage != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.music_load_error_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = { retryTick++ },
                            modifier = Modifier.testTag("music_retry_button")
                        ) {
                            Text(
                                text = stringResource(R.string.music_try_again),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                tracks.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.music_no_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 6.dp)
                    ) {
                        items(tracks, key = { it.videoId }) { track ->
                            val isPreviewing = previewVideoId == track.videoId
                            val isCurrentlySelected = initialSelection?.videoId == track.videoId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        previewVideoId = null
                                        trimmingTrack = track
                                    }
                                    .padding(horizontal = 16.dp, vertical = 9.dp)
                                    .testTag("music_track_row_${track.videoId}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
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
                                            Icons.Rounded.MusicNote,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isPreviewing) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.48f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isPreviewLoading) {
                                                CircularProgressIndicator(
                                                    color = Color.White,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            } else {
                                                MusicEqualizerBars(isPlaying = true, tint = Color.White)
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (isCurrentlySelected) FontWeight.Bold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${track.artist} · ${YouTubeMusicRepository.formatDuration(track.durationSec)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        previewError = false
                                        if (isPreviewing) {
                                            previewVideoId = null
                                            isPreviewLoading = false
                                        } else {
                                            isPreviewLoading = true
                                            previewVideoId = track.videoId
                                        }
                                    },
                                    modifier = Modifier.testTag("music_preview_button_${track.videoId}")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .border(
                                                width = 1.5.dp,
                                                color = if (isPreviewing) MaterialTheme.colorScheme.onSurface
                                                else MaterialTheme.colorScheme.outlineVariant,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isPreviewing && isPreviewLoading) {
                                            CircularProgressIndicator(
                                                color = MaterialTheme.colorScheme.onSurface,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (isPreviewing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = if (isPreviewing) "Pause preview" else "Play preview",
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    trimmingTrack?.let { chosen ->
        InstagramMusicTrimmerSheet(
            track = chosen,
            initialStartSec = if (initialSelection?.videoId == chosen.videoId) initialSelection.startSec else 0,
            initialClipSec = if (initialSelection?.videoId == chosen.videoId) initialSelection.clipSec else 30,
            onConfirm = { selection ->
                trimmingTrack = null
                onSelectTrack(selection)
            },
            onDismiss = { trimmingTrack = null }
        )
    }
}

/**
 * Instagram-style Music Trimmer modal allowing the user to pick the clip length
 * (15s / 30s / 60s) and drag across the waveform bar to choose the exact start second.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstagramMusicTrimmerSheet(
    track: YouTubeTrack,
    initialStartSec: Int = 0,
    initialClipSec: Int = 30,
    onConfirm: (YouTubeTrackSelection) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val safeDuration = track.durationSec.coerceAtLeast(30)
    var clipSec by remember(track.videoId) { mutableIntStateOf(initialClipSec.coerceIn(15, minOf(60, safeDuration))) }
    val maxStart = (safeDuration - clipSec).coerceAtLeast(0)
    var startSec by remember(track.videoId, maxStart) { mutableIntStateOf(initialStartSec.coerceIn(0, maxStart)) }
    var isPlaying by remember { mutableStateOf(true) }
    var isPlayerLoading by remember(track.videoId) { mutableStateOf(true) }
    var playbackError by remember(track.videoId) { mutableStateOf(false) }
    var barWidthPx by remember { mutableFloatStateOf(1f) }

    // Deterministic decorative waveform bars matching Instagram Music scrubber
    val waveform = remember(track.videoId) {
        val seed = abs(track.videoId.hashCode())
        List(44) { idx ->
            val v = abs(sin((idx * 0.55) + seed * 0.13)).toFloat()
            0.22f + 0.78f * v
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF121216),
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = Color.White.copy(alpha = 0.35f))
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("music_trimmer_sheet"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = Color.White)
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.music_start_at, YouTubeMusicRepository.formatDuration(startSec)),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        onConfirm(
                            YouTubeTrackSelection(
                                videoId = track.videoId,
                                title = track.title,
                                artist = track.artist,
                                thumbnailUrl = track.thumbnailUrl,
                                startSec = startSec,
                                clipSec = clipSec
                            )
                        )
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("music_trimmer_done_button")
                ) {
                    Text(stringResource(R.string.music_done), fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Embedded preview player card with native play/unmute fallback controls
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
            ) {
                YouTubeMusicEmbedPlayer(
                    videoId = track.videoId,
                    startSec = startSec,
                    clipSec = clipSec,
                    isPlaying = isPlaying,
                    isMuted = false,
                    showControls = true,
                    onLoadingChange = { isPlayerLoading = it },
                    onPlaybackError = {
                        isPlayerLoading = false
                        playbackError = true
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (playbackError) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.music_playback_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFF8A80),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Track title & artist row with play/pause toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    if (track.thumbnailUrl.isNotBlank()) {
                        TuraburaneImage(
                            mediaData = track.thumbnailUrl,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${track.artist} · ${YouTubeMusicRepository.formatDuration(safeDuration)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { isPlaying = !isPlaying },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                ) {
                    if (isPlaying && isPlayerLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Clip length selector pills (15s / 30s / 60s)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.music_clip_length),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.7f)
                )
                CLIP_DURATIONS.filter { it <= safeDuration }.forEach { len ->
                    val selected = clipSec == len
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                clipSec = len
                                startSec = startSec.coerceIn(0, (safeDuration - len).coerceAtLeast(0))
                            }
                    ) {
                        Text(
                            text = "${len}s",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.Black else Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Instagram-style draggable waveform scrubber window
            val startFrac = if (safeDuration > 0) startSec.toFloat() / safeDuration else 0f
            val windowFrac = (clipSec.toFloat() / safeDuration).coerceIn(0.08f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                    .pointerInput(safeDuration, clipSec) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / barWidthPx).coerceIn(0f, 1f)
                            val target = ((frac - windowFrac / 2f) * safeDuration).roundToInt()
                            startSec = target.coerceIn(0, (safeDuration - clipSec).coerceAtLeast(0))
                        }
                    }
                    .pointerInput(safeDuration, clipSec) {
                        detectHorizontalDragGestures { _, dragAmount ->
                            val deltaSec = (dragAmount / barWidthPx) * safeDuration
                            val next = (startSec + deltaSec).roundToInt()
                            startSec = next.coerceIn(0, (safeDuration - clipSec).coerceAtLeast(0))
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val totalBars = waveform.size
                    val spacing = size.width / totalBars
                    val barW = spacing * 0.56f
                    val winStartX = startFrac * size.width
                    val winEndX = ((startFrac + windowFrac).coerceAtMost(1f)) * size.width

                    waveform.forEachIndexed { idx, amp ->
                        val x = idx * spacing + (spacing - barW) / 2f
                        val h = (size.height * 0.72f) * amp
                        val y = (size.height - h) / 2f
                        val inside = x >= winStartX - barW && x <= winEndX
                        val barColor = if (inside) {
                            Color.White
                        } else {
                            Color.White.copy(alpha = 0.28f)
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(x, y),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }

                    // Highlighted Instagram-style clip frame
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            listOf(Color(0xFFE1306C), Color(0xFFF77737))
                        ),
                        topLeft = Offset(winStartX.coerceAtLeast(2f), 4f),
                        size = Size((winEndX - winStartX).coerceAtLeast(24f), size.height - 8f),
                        cornerRadius = CornerRadius(14f, 14f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 5f)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = YouTubeMusicRepository.formatDuration(startSec),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.75f)
                )
                Text(
                    text = YouTubeMusicRepository.formatDuration((startSec + clipSec).coerceAtMost(safeDuration)),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.75f)
                )
            }
        }
    }
}
