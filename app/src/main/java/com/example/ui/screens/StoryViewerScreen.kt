package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MediaUtils
import com.example.data.Story
import com.example.ui.components.TuraburaneImage
import com.example.ui.components.UserAvatar
import com.example.ui.components.VideoPlayerBox
import com.example.ui.theme.HeartRed

@Composable
fun StoryViewerScreen(
    stories: List<Story>,
    currentUserId: String,
    onClose: () -> Unit,
    onStorySeen: (String) -> Unit,
    onAuthorClick: (String) -> Unit,
    onLikeStory: (Story) -> Unit,
    onShareStory: (Story) -> Unit,
    onPinToHighlight: (Story, String) -> Unit,
    onSendReply: (Story, String) -> Unit,
    onDeleteStory: (Story) -> Unit,
    verifiedUserIds: Set<String> = emptySet(),
    isPaused: Boolean = false
) {
    BackHandler { onClose() }

    if (stories.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    val safeIndex = currentIndex.coerceIn(0, stories.lastIndex)
    val story = stories[safeIndex]
    var replyText by remember { mutableStateOf("") }
    var likedLocal by remember(story.id) { mutableStateOf(false) }
    var musicMuted by remember(story.id) { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var highlightTitle by remember { mutableStateOf("") }
    val progress = remember(safeIndex, story.id) { Animatable(0f) }
    val storyMusic = remember(story.id, story.musicVideoId, story.musicStartSec, story.musicClipSec) {
        story.musicSelection()
    }

    val durationMs = if (story.videoDurationMs > 2000L) {
        story.videoDurationMs.coerceAtMost(15_000L).toInt()
    } else 5500

    LaunchedEffect(story.id, showPinDialog, isPaused) {
        onStorySeen(story.id)
        if (!showPinDialog && !isPaused) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
            )
            if (safeIndex < stories.lastIndex) {
                currentIndex = safeIndex + 1
            } else {
                onClose()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (story.hasPlayableVideo()) {
            VideoPlayerBox(
                videoData = story.videoData,
                localVideoUri = story.localVideoUri,
                posterMediaData = story.mediaData,
                filterName = story.filterName,
                autoPlay = !showPinDialog && !isPaused,
                showMuteToggle = true,
                defaultMuted = false,
                muteButtonBottomPadding = 84.dp,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            TuraburaneImage(
                mediaData = story.mediaData,
                contentDescription = story.caption.ifBlank { "Story by ${story.authorUsername}" },
                filterName = story.filterName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (storyMusic != null) {
            com.example.ui.components.MiniYouTubeAudioAnchor(
                videoId = storyMusic.videoId,
                startSec = storyMusic.startSec,
                clipSec = storyMusic.clipSec,
                isPlaying = !showPinDialog && !isPaused,
                isMuted = musicMuted,
                modifier = Modifier.align(Alignment.TopStart)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent))
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)))
                )
        )

        // Tap left/right navigation
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(0.35f)
                    .fillMaxHeight()
                    .clickable(interactionSource = null, indication = null) {
                        if (safeIndex > 0) currentIndex = safeIndex - 1
                    }
            )
            Box(
                modifier = Modifier
                    .weight(0.65f)
                    .fillMaxHeight()
                    .clickable(interactionSource = null, indication = null) {
                        if (safeIndex < stories.lastIndex) currentIndex = safeIndex + 1
                        else onClose()
                    }
            )
        }

        // Top progress bars & header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                stories.forEachIndexed { idx, _ ->
                    val fill = when {
                        idx < safeIndex -> 1f
                        idx == safeIndex -> progress.value
                        else -> 0f
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.35f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fill)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    avatarData = story.authorAvatar,
                    username = story.authorUsername,
                    size = 36.dp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onAuthorClick(story.authorId) }
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = story.authorUsername,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1
                        )
                        if (verifiedUserIds.contains(story.authorId)) {
                            Spacer(modifier = Modifier.width(4.dp))
                            com.example.ui.components.VerifiedBadge(size = 14.dp)
                        }
                    }
                    Text(
                        text = MediaUtils.formatRelativeTime(story.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
                if (story.authorId == currentUserId) {
                    IconButton(onClick = { showPinDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pin to Highlight",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = { onDeleteStory(story) }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete story",
                            tint = Color.White
                        )
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close story",
                        tint = Color.White
                    )
                }
            }
        }

        // Caption + Like/Reply bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            if (storyMusic != null) {
                com.example.ui.components.MusicStickerPill(
                    track = storyMusic,
                    isPlaying = !showPinDialog && !isPaused,
                    isMuted = musicMuted,
                    onToggleMute = { musicMuted = !musicMuted },
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
            if (story.caption.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.45f),
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    Text(
                        text = story.caption,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            if (story.authorId != currentUserId) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { if (it.length <= 200) replyText = it },
                        placeholder = {
                            Text("Send message", color = Color.White.copy(alpha = 0.7f))
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(28.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.6f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = Color.White
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            likedLocal = true
                            onLikeStory(story)
                        }
                    ) {
                        Icon(
                            imageVector = if (likedLocal) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Like story",
                            tint = if (likedLocal) HeartRed else Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    IconButton(onClick = { onShareStory(story) }) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_share),
                            contentDescription = "Share story",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    if (replyText.trim().isNotEmpty()) {
                        IconButton(
                            onClick = {
                                val trimmed = replyText.trim()
                                onSendReply(story, trimmed)
                                replyText = ""
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send story reply",
                                tint = Color.White,
                                modifier = Modifier.size(25.dp)
                            )
                        }
                    }
                }
            } else {
                // Own story bottom action bar: Highlight + Share
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier.clickable { showPinDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Highlight",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Highlight",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier.clickable { onShareStory(story) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_share),
                                contentDescription = "Share story",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Share",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Add to Highlights") },
            text = {
                OutlinedTextField(
                    value = highlightTitle,
                    onValueChange = { if (it.length <= 24) highlightTitle = it },
                    label = { Text("Highlight name") },
                    placeholder = { Text("e.g. Travel, Coffee, Kigali") },
                    singleLine = true,
                    supportingText = { Text("${highlightTitle.length}/24") }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val title = highlightTitle.trim()
                        if (title.isNotEmpty()) {
                            onPinToHighlight(story, title)
                            highlightTitle = ""
                            showPinDialog = false
                        }
                    },
                    enabled = highlightTitle.trim().isNotEmpty()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
