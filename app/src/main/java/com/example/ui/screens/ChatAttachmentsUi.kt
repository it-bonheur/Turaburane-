package com.example.ui.screens

import android.media.MediaPlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.ChatAttachmentPayload
import com.example.data.ChatFileUtils
import com.example.data.ChatMessage
import com.example.ui.components.TuraburaneImage
import com.example.ui.components.VideoPlayerBox
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Instagram-styled DM "+" attachment tray providing real Photo, Video, Document,
 * and Audio sharing via zero-permission Android pickers.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatAttachmentSheet(
    onPickPhoto: () -> Unit,
    onPickVideo: () -> Unit,
    onPickDocument: () -> Unit,
    onPickAudio: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp)
                .testTag("chat_attachment_sheet"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.chat_attach_sheet_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                InstagramAttachAction(
                    icon = Icons.Rounded.Image,
                    label = stringResource(R.string.chat_attach_photo),
                    testTag = "attach_option_photo",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onDismiss()
                        onPickPhoto()
                    }
                )
                InstagramAttachAction(
                    icon = Icons.Rounded.Videocam,
                    label = stringResource(R.string.chat_attach_video),
                    testTag = "attach_option_video",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onDismiss()
                        onPickVideo()
                    }
                )
                InstagramAttachAction(
                    icon = Icons.Rounded.Description,
                    label = stringResource(R.string.chat_attach_document),
                    testTag = "attach_option_document",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onDismiss()
                        onPickDocument()
                    }
                )
                InstagramAttachAction(
                    icon = Icons.Rounded.AudioFile,
                    label = stringResource(R.string.chat_attach_audio),
                    testTag = "attach_option_audio",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onDismiss()
                        onPickAudio()
                    }
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                thickness = 0.5.dp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.chat_attach_limit_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun InstagramAttachAction(
    icon: ImageVector,
    label: String,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(26.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Compact composer preview strip displayed above the message pill when a file is staged
 * for sending (allows adding an optional caption before tapping Send).
 */
@Composable
fun PendingAttachmentComposerStrip(
    pending: ChatAttachmentPayload?,
    isPreparing: Boolean,
    onRemove: () -> Unit
) {
    if (!isPreparing && pending == null) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("chat_pending_attachment_strip"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isPreparing) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.chat_file_preparing),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        } else if (pending != null) {
            when (pending.type) {
                ChatFileUtils.TYPE_IMAGE -> {
                    TuraburaneImage(
                        mediaData = pending.dataUri,
                        contentDescription = pending.fileName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
                else -> {
                    FileBadgeIcon(
                        badge = ChatFileUtils.extensionBadge(pending.fileName, pending.mimeType, pending.type),
                        accent = accentForType(pending.type),
                        sizeDp = 44
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pending.fileName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sizeLabel = ChatFileUtils.formatSize(pending.sizeBytes)
                val typeLabel = ChatFileUtils.formatPreviewLabel(pending.type).substringBefore(" ·")
                Text(
                    text = listOf(typeLabel, sizeLabel).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("chat_remove_attachment_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.chat_file_remove),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Rich bubble content rendered for image, video, document, and audio attachments.
 */
@Composable
fun ChatAttachmentBubbleContent(
    message: ChatMessage,
    isMine: Boolean,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val openErr = stringResource(R.string.chat_file_open_error)
    val savedMsg = stringResource(R.string.chat_file_saved)
    val downloadErr = stringResource(R.string.chat_file_download_error)
    var showFullImage by remember(message.id) { mutableStateOf(false) }
    var busy by remember(message.id) { mutableStateOf(false) }
    var downloading by remember(message.id) { mutableStateOf(false) }

    val primaryTextColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = if (isMine) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
    val cardBg = if (isMine) Color.Black.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface

    when (message.attachmentType) {
        ChatFileUtils.TYPE_IMAGE -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showFullImage = true }
            ) {
                TuraburaneImage(
                    mediaData = message.attachmentData,
                    contentDescription = message.attachmentName.ifBlank { stringResource(R.string.chat_attach_photo) },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 150.dp, max = 260.dp)
                )
                IconButton(
                    onClick = {
                        if (downloading) return@IconButton
                        downloading = true
                        scope.launch {
                            val res = ChatFileUtils.saveAttachmentToDevice(context, message)
                            downloading = false
                            if (res.isSuccess) onShowToast(savedMsg) else onShowToast(downloadErr)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .testTag("chat_media_download_${message.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.52f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (downloading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = stringResource(R.string.chat_file_download),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        ChatFileUtils.TYPE_VIDEO -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black)
                ) {
                    VideoPlayerBox(
                        videoData = message.attachmentData,
                        localVideoUri = "",
                        posterMediaData = "",
                        autoPlay = false,
                        showMuteToggle = true,
                        defaultMuted = false,
                        showProgressBar = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = message.attachmentName.ifBlank { stringResource(R.string.chat_attach_video) },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sz = ChatFileUtils.formatSize(message.attachmentSizeBytes)
                        if (sz.isNotBlank()) {
                            Text(
                                text = sz,
                                style = MaterialTheme.typography.labelSmall,
                                color = secondaryTextColor
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (downloading) return@IconButton
                            downloading = true
                            scope.launch {
                                val res = ChatFileUtils.saveAttachmentToDevice(context, message)
                                downloading = false
                                if (res.isSuccess) onShowToast(savedMsg) else onShowToast(downloadErr)
                            }
                        },
                        modifier = Modifier.testTag("chat_media_download_${message.id}")
                    ) {
                        if (downloading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = primaryTextColor,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = stringResource(R.string.chat_file_download),
                                tint = primaryTextColor,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (busy) return@IconButton
                            busy = true
                            scope.launch {
                                val file = ChatFileUtils.materializeToFile(context, message)
                                busy = false
                                if (file != null) {
                                    if (!ChatFileUtils.shareFileExternally(context, file, message.attachmentMime)) {
                                        onShowToast(openErr)
                                    }
                                } else {
                                    onShowToast(openErr)
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.chat_file_share),
                            tint = primaryTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        ChatFileUtils.TYPE_AUDIO -> {
            ChatAudioPlayerCard(
                message = message,
                cardBg = cardBg,
                primaryColor = primaryTextColor,
                secondaryColor = secondaryTextColor,
                onShowToast = onShowToast
            )
        }

        else -> {
            // WhatsApp-style clarity document card wrapped in sleek Instagram rounded aesthetics
            val badge = remember(message.attachmentName, message.attachmentMime, message.attachmentType) {
                ChatFileUtils.extensionBadge(message.attachmentName, message.attachmentMime, message.attachmentType)
            }
            val sizeLabel = remember(message.attachmentSizeBytes) {
                ChatFileUtils.formatSize(message.attachmentSizeBytes)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardBg)
                    .clickable {
                        if (busy) return@clickable
                        busy = true
                        scope.launch {
                            val file = ChatFileUtils.materializeToFile(context, message)
                            busy = false
                            if (file != null) {
                                if (!ChatFileUtils.openFileExternally(context, file, message.attachmentMime)) {
                                    onShowToast(openErr)
                                }
                            } else {
                                onShowToast(openErr)
                            }
                        }
                    }
                    .padding(start = 10.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
                    .testTag("chat_document_card_${message.id}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FileBadgeIcon(
                    badge = badge,
                    accent = accentForType(message.attachmentType),
                    sizeDp = 42
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = message.attachmentName.ifBlank { stringResource(R.string.chat_attach_document) },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryTextColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = listOf(
                            badge,
                            sizeLabel,
                            if (busy) stringResource(R.string.chat_file_preparing) else stringResource(R.string.chat_file_tap_open)
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        if (downloading) return@IconButton
                        downloading = true
                        scope.launch {
                            val res = ChatFileUtils.saveAttachmentToDevice(context, message)
                            downloading = false
                            if (res.isSuccess) onShowToast(savedMsg) else onShowToast(downloadErr)
                        }
                    },
                    modifier = Modifier.testTag("chat_media_download_${message.id}")
                ) {
                    if (downloading) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = primaryTextColor,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = stringResource(R.string.chat_file_download),
                            tint = primaryTextColor,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                IconButton(
                    onClick = {
                        if (busy) return@IconButton
                        busy = true
                        scope.launch {
                            val file = ChatFileUtils.materializeToFile(context, message)
                            busy = false
                            if (file != null) {
                                if (!ChatFileUtils.shareFileExternally(context, file, message.attachmentMime)) {
                                    onShowToast(openErr)
                                }
                            } else {
                                onShowToast(openErr)
                            }
                        }
                    }
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = primaryTextColor,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.chat_file_share),
                            tint = primaryTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (showFullImage) {
        FullScreenChatImageDialog(
            message = message,
            onDismiss = { showFullImage = false },
            onShowToast = onShowToast
        )
    }
}

@Composable
private fun ChatAudioPlayerCard(
    message: ChatMessage,
    cardBg: Color,
    primaryColor: Color,
    secondaryColor: Color,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val openErr = stringResource(R.string.chat_file_open_error)
    val savedMsg = stringResource(R.string.chat_file_saved)
    val downloadErr = stringResource(R.string.chat_file_download_error)

    var isPlaying by remember(message.id) { mutableStateOf(false) }
    var isLoading by remember(message.id) { mutableStateOf(false) }
    var downloading by remember(message.id) { mutableStateOf(false) }
    var positionMs by remember(message.id) { mutableIntStateOf(0) }
    var durationMs by remember(message.id) { mutableIntStateOf(0) }
    var player by remember(message.id) { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(message.id) {
        onDispose {
            try {
                player?.stop()
                player?.release()
            } catch (_: Exception) {
            }
            player = null
        }
    }

    LaunchedEffect(isPlaying, player) {
        val activePlayer = player ?: return@LaunchedEffect
        while (isPlaying) {
            try {
                positionMs = activePlayer.currentPosition.coerceAtLeast(0)
                if (durationMs <= 0) durationMs = activePlayer.duration.coerceAtLeast(0)
            } catch (_: Exception) {
                isPlaying = false
                break
            }
            delay(200L)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                val existing = player
                if (existing != null) {
                    try {
                        if (existing.isPlaying) {
                            existing.pause()
                            isPlaying = false
                        } else {
                            existing.start()
                            isPlaying = true
                        }
                    } catch (_: Exception) {
                        isPlaying = false
                        onShowToast(openErr)
                    }
                    return@IconButton
                }
                if (isLoading) return@IconButton
                isLoading = true
                scope.launch {
                    val file = ChatFileUtils.materializeToFile(context, message)
                    if (file == null) {
                        isLoading = false
                        onShowToast(openErr)
                        return@launch
                    }
                    try {
                        val mp = MediaPlayer().apply {
                            setDataSource(file.absolutePath)
                            setOnCompletionListener {
                                isPlaying = false
                                positionMs = 0
                            }
                            setOnErrorListener { _, _, _ ->
                                isPlaying = false
                                isLoading = false
                                onShowToast(openErr)
                                true
                            }
                            prepare()
                        }
                        durationMs = mp.duration.coerceAtLeast(0)
                        player = mp
                        isLoading = false
                        mp.start()
                        isPlaying = true
                    } catch (_: Exception) {
                        isLoading = false
                        onShowToast(openErr)
                    }
                }
            }
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = primaryColor,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(
                        if (isPlaying) R.string.chat_file_pause else R.string.chat_file_play
                    ),
                    tint = primaryColor,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = message.attachmentName.ifBlank { stringResource(R.string.chat_attach_audio) },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = primaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = {
                    if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    else 0f
                },
                color = primaryColor,
                trackColor = secondaryColor.copy(alpha = 0.28f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.height(3.dp))
            val timeText = if (durationMs > 0) {
                "${formatMillis(positionMs)} / ${formatMillis(durationMs)}"
            } else {
                ChatFileUtils.formatSize(message.attachmentSizeBytes)
            }
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelSmall,
                color = secondaryColor
            )
        }

        IconButton(
            onClick = {
                if (downloading) return@IconButton
                downloading = true
                scope.launch {
                    val res = ChatFileUtils.saveAttachmentToDevice(context, message)
                    downloading = false
                    if (res.isSuccess) onShowToast(savedMsg) else onShowToast(downloadErr)
                }
            },
            modifier = Modifier.testTag("chat_media_download_${message.id}")
        ) {
            if (downloading) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = primaryColor,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = stringResource(R.string.chat_file_download),
                    tint = primaryColor,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        IconButton(
            onClick = {
                scope.launch {
                    val file = ChatFileUtils.materializeToFile(context, message)
                    if (file != null) {
                        if (!ChatFileUtils.shareFileExternally(context, file, message.attachmentMime)) {
                            onShowToast(openErr)
                        }
                    } else {
                        onShowToast(openErr)
                    }
                }
            }
        ) {
            Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = stringResource(R.string.chat_file_share),
                tint = primaryColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun FullScreenChatImageDialog(
    message: ChatMessage,
    onDismiss: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val openErr = stringResource(R.string.chat_file_open_error)
    val savedMsg = stringResource(R.string.chat_file_saved)
    val downloadErr = stringResource(R.string.chat_file_download_error)
    var downloading by remember(message.id) { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            TuraburaneImage(
                mediaData = message.attachmentData,
                contentDescription = message.attachmentName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.chat_file_close),
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = message.attachmentName.ifBlank { stringResource(R.string.chat_attach_photo) },
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        if (downloading) return@IconButton
                        downloading = true
                        scope.launch {
                            val res = ChatFileUtils.saveAttachmentToDevice(context, message)
                            downloading = false
                            if (res.isSuccess) onShowToast(savedMsg) else onShowToast(downloadErr)
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f))
                        .testTag("chat_fullscreen_download_button")
                ) {
                    if (downloading) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = stringResource(R.string.chat_file_download),
                            tint = Color.White
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        scope.launch {
                            val file = ChatFileUtils.materializeToFile(context, message)
                            if (file != null) {
                                if (!ChatFileUtils.shareFileExternally(context, file, message.attachmentMime)) {
                                    onShowToast(openErr)
                                }
                            } else {
                                onShowToast(openErr)
                            }
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.chat_file_share),
                        tint = Color.White
                    )
                }
            }
            if (message.text.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = parseChatMessage(message.text).body.ifBlank { message.text },
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun FileBadgeIcon(
    badge: String,
    accent: Color,
    sizeDp: Int
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.18f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = badge.take(4),
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

private fun accentForType(type: String): Color = when (type) {
    ChatFileUtils.TYPE_IMAGE -> Color(0xFF0EA5E9)
    ChatFileUtils.TYPE_VIDEO -> Color(0xFF8B5CF6)
    ChatFileUtils.TYPE_AUDIO -> Color(0xFFF59E0B)
    else -> Color(0xFF10B981)
}

private fun formatMillis(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val m = totalSec / 60
    val s = totalSec % 60
    return "$m:${s.toString().padStart(2, '0')}"
}
