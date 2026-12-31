package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CREATE_CATEGORIES
import com.example.data.CloudinaryUploader
import com.example.data.MediaUtils
import com.example.data.PhotoFilter
import com.example.data.YouTubeMusicRepository
import com.example.data.YouTubeTrackSelection
import com.example.ui.components.TuraburaneImage
import com.example.ui.components.VideoPlayerBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_CAPTION_LENGTH = 1000
private const val MAX_META_LENGTH = 80

@Composable
internal fun CreateShareDetailsStep(
    mode: CreateMode,
    selectedUris: List<Uri>,
    isVideoSelected: Boolean,
    selectedFilter: PhotoFilter,
    caption: String,
    location: String,
    category: String,
    audioTrack: String,
    selectedMusic: YouTubeTrackSelection? = null,
    quickHashtags: List<String>,
    isBusy: Boolean,
    error: String?,
    onBack: () -> Unit,
    onCaptionChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onAudioTrackChange: (String) -> Unit,
    onSelectMusic: (YouTubeTrackSelection?) -> Unit = {},
    onAppendTag: (String) -> Unit,
    onShare: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    var showMusicPicker by remember { mutableStateOf(false) }
    val firstUri = selectedUris.firstOrNull()
    var selectedVideoSizeBytes by remember(firstUri, isVideoSelected) { mutableLongStateOf(0L) }
    LaunchedEffect(firstUri, isVideoSelected) {
        selectedVideoSizeBytes = if (isVideoSelected && firstUri != null) {
            withContext(Dispatchers.IO) { MediaUtils.inspectUriSizeBytes(context, firstUri) }
        } else {
            0L
        }
    }
    val cleanFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = colorScheme.onSurface,
        unfocusedTextColor = colorScheme.onSurface,
        focusedBorderColor = colorScheme.primary,
        unfocusedBorderColor = colorScheme.outlineVariant,
        focusedContainerColor = colorScheme.surfaceVariant.copy(alpha = 0.45f),
        unfocusedContainerColor = colorScheme.surfaceVariant.copy(alpha = 0.35f),
        focusedPlaceholderColor = colorScheme.onSurfaceVariant,
        unfocusedPlaceholderColor = colorScheme.onSurfaceVariant,
        cursorColor = colorScheme.primary
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .imePadding()
    ) {
        // Step 2 Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, enabled = !isBusy) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.create_keep_editing),
                    tint = colorScheme.onBackground
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when (mode) {
                        CreateMode.POST -> stringResource(R.string.create_new_post)
                        CreateMode.STORY -> stringResource(R.string.create_share_story)
                        CreateMode.REEL -> stringResource(R.string.create_new_reel)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colorScheme.surfaceVariant,
                modifier = Modifier.padding(end = 6.dp)
            ) {
                Text(
                    text = stringResource(R.string.create_step_2),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            TextButton(
                onClick = onShare,
                enabled = !isBusy,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("publish_button_top")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = colorScheme.primary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = stringResource(R.string.create_share),
                        color = colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }

        if (isBusy) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = colorScheme.primary,
                trackColor = colorScheme.outlineVariant
            )
        } else {
            HorizontalDivider(color = colorScheme.outlineVariant, thickness = 0.5.dp)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Inline error banner with Retry action
            AnimatedVisibility(
                visible = error != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                error?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colorScheme.error.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, colorScheme.error.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onShare,
                                enabled = !isBusy,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.create_retry),
                                    color = colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Composer card: Thumbnail + Caption
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.75.dp, colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colorScheme.surfaceVariant)
                                .border(0.5.dp, colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        ) {
                            if (isVideoSelected && selectedUris.isNotEmpty()) {
                                VideoPlayerBox(
                                    videoData = "",
                                    localVideoUri = selectedUris.first().toString(),
                                    posterMediaData = "",
                                    autoPlay = false,
                                    showMuteToggle = false,
                                    defaultMuted = true,
                                    enableTapToPause = false,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else if (selectedUris.isNotEmpty()) {
                                TuraburaneImage(
                                    mediaData = selectedUris.first().toString(),
                                    contentDescription = stringResource(R.string.create_new_post),
                                    filterName = selectedFilter.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            if (selectedUris.size > 1) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.Black.copy(alpha = 0.68f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(5.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Collections,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "${selectedUris.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        OutlinedTextField(
                            value = caption,
                            onValueChange = { if (it.length <= MAX_CAPTION_LENGTH) onCaptionChange(it) },
                            placeholder = {
                                Text(
                                    if (mode == CreateMode.STORY) {
                                        stringResource(R.string.create_story_caption_hint)
                                    } else {
                                        stringResource(R.string.create_caption_hint)
                                    }
                                )
                            },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(14.dp),
                            colors = cleanFieldColors,
                            trailingIcon = if (caption.isNotEmpty()) {
                                {
                                    IconButton(onClick = { onCaptionChange("") }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.create_remove_media),
                                            tint = colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            } else null,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_caption_input")
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${caption.length}/$MAX_CAPTION_LENGTH",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (caption.length >= 950) colorScheme.error else colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }

            if (isVideoSelected && selectedVideoSizeBytes > 0L) {
                val cloudinaryEnabled = CloudinaryUploader.isConfigured
                val formattedSize = MediaUtils.formatBytesCompact(selectedVideoSizeBytes)
                val isOk = if (cloudinaryEnabled) {
                    selectedVideoSizeBytes <= CloudinaryUploader.MAX_VIDEO_UPLOAD_BYTES
                } else {
                    selectedVideoSizeBytes <= MediaUtils.MAX_VIDEO_RAW_BYTES_FOR_CLOUD
                }
                val bannerText = when {
                    cloudinaryEnabled && isOk -> stringResource(R.string.cloudinary_video_ready, formattedSize)
                    cloudinaryEnabled && !isOk -> stringResource(R.string.cloudinary_video_too_large, formattedSize)
                    !cloudinaryEnabled && isOk -> stringResource(R.string.video_cloud_ready, formattedSize)
                    else -> stringResource(R.string.cloudinary_not_configured)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isOk) {
                        colorScheme.primaryContainer.copy(alpha = 0.5f)
                    } else {
                        colorScheme.errorContainer.copy(alpha = 0.72f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(if (isOk) "video_cloud_ready_banner" else "video_local_only_warning_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isOk) Icons.Rounded.CloudDone else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (isOk) colorScheme.primary else colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = bannerText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isOk) colorScheme.onPrimaryContainer else colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick hashtags strip with deduplication and >= 48.dp touch target
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(quickHashtags) { tag ->
                    val alreadyAdded = caption.split(Regex("\\s+")).any { it.equals(tag, ignoreCase = true) }
                    val canFit = (if (caption.isBlank()) tag else "$caption $tag").length <= MAX_CAPTION_LENGTH
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (alreadyAdded) colorScheme.primary else colorScheme.surface,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(20.dp))
                            .border(
                                width = 1.dp,
                                color = if (alreadyAdded) colorScheme.primary else colorScheme.outlineVariant,
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable(enabled = !alreadyAdded && canFit && !isBusy) {
                                onAppendTag(tag)
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            if (alreadyAdded) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (alreadyAdded) colorScheme.onPrimary else colorScheme.onSurface,
                                fontWeight = if (alreadyAdded) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Instagram-style Add Music card (Posts, Reels & Stories)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.75.dp, colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(enabled = !isBusy) { showMusicPicker = true }
                    .testTag("create_add_music_card")
            ) {
                if (selectedMusic == null) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.music_add_music),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = "Add a song · 15s–60s clip",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selectedMusic.thumbnailUrl.isNotBlank()) {
                                TuraburaneImage(
                                    mediaData = selectedMusic.thumbnailUrl,
                                    contentDescription = selectedMusic.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedMusic.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${selectedMusic.artist} · ${YouTubeMusicRepository.formatDuration(selectedMusic.startSec)} (${selectedMusic.clipSec}s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = { showMusicPicker = true },
                            enabled = !isBusy
                        ) {
                            Text(stringResource(R.string.music_change_music))
                        }
                        IconButton(
                            onClick = { onSelectMusic(null) },
                            enabled = !isBusy
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.music_remove_music),
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Grouped Details card for Posts & Reels
            if (mode != CreateMode.STORY) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.75.dp, colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = location,
                            onValueChange = { if (it.length <= MAX_META_LENGTH) onLocationChange(it) },
                            placeholder = { Text(stringResource(R.string.create_location_hint)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant
                                )
                            },
                            trailingIcon = if (location.isNotEmpty()) {
                                {
                                    IconButton(onClick = { onLocationChange("") }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.create_remove_media),
                                            tint = colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = cleanFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (mode == CreateMode.REEL || isVideoSelected) {
                            OutlinedTextField(
                                value = audioTrack,
                                onValueChange = { if (it.length <= MAX_META_LENGTH) onAudioTrackChange(it) },
                                placeholder = { Text(stringResource(R.string.create_audio_hint)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = colorScheme.onSurfaceVariant
                                    )
                                },
                                trailingIcon = if (audioTrack.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { onAudioTrackChange("") }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.create_remove_media),
                                                tint = colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                } else null,
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = cleanFieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        HorizontalDivider(color = colorScheme.outlineVariant, thickness = 0.5.dp)

                        Text(
                            text = stringResource(R.string.create_category),
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(CREATE_CATEGORIES) { cat ->
                                val selected = category == cat
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (selected) colorScheme.primary else colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(20.dp))
                                        .border(
                                            width = 1.dp,
                                            color = if (selected) colorScheme.primary else colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(20.dp)
                                        )
                                        .clickable(enabled = !isBusy) { onCategoryChange(cat) }
                                ) {
                                    Text(
                                        text = cat,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) colorScheme.onPrimary else colorScheme.onSurface,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Audience notice card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (mode == CreateMode.STORY) Icons.Rounded.Schedule else Icons.Rounded.Public,
                            contentDescription = null,
                            tint = colorScheme.onBackground,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (mode == CreateMode.STORY) {
                            stringResource(R.string.create_story_notice)
                        } else {
                            stringResource(R.string.create_public_notice)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Bottom docked Share CTA
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorScheme.background)
        ) {
            HorizontalDivider(color = colorScheme.outlineVariant, thickness = 0.5.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = onShare,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("publish_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.create_sharing),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    } else {
                        Text(
                            text = when (mode) {
                                CreateMode.STORY -> stringResource(R.string.create_share_story)
                                CreateMode.REEL -> stringResource(R.string.create_share_reel)
                                CreateMode.POST -> stringResource(R.string.create_share)
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
        if (showMusicPicker) {
            InstagramMusicPickerSheet(
                initialSelection = selectedMusic,
                onSelectTrack = { selection ->
                    onSelectMusic(selection)
                    showMusicPicker = false
                },
                onDismiss = { showMusicPicker = false }
            )
        }
    }
}

@Composable
internal fun DiscardDraftDialog(
    onConfirmDiscard: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.create_discard_title),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(text = stringResource(R.string.create_discard_body))
        },
        confirmButton = {
            TextButton(onClick = onConfirmDiscard) {
                Text(
                    text = stringResource(R.string.create_discard_confirm),
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.create_keep_editing),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    )
}
