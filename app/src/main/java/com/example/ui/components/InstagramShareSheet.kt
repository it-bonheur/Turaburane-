package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.annotation.DrawableRes
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import com.example.R
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Post
import com.example.data.Story
import com.example.data.UserProfile

sealed interface ShareTarget {
    data class PostOrReel(val post: Post) : ShareTarget
    data class StoryItem(val story: Story) : ShareTarget

    val label: String
        get() = when (this) {
            is PostOrReel -> when (post.mediaType) {
                "reel" -> "reel"
                "video" -> "video"
                else -> "post"
            }
            is StoryItem -> "story"
        }

    val authorUsername: String
        get() = when (this) {
            is PostOrReel -> post.authorUsername
            is StoryItem -> story.authorUsername
        }

    val previewMedia: String
        get() = when (this) {
            is PostOrReel -> post.mediaData
            is StoryItem -> story.mediaData
        }

    val caption: String
        get() = when (this) {
            is PostOrReel -> post.caption
            is StoryItem -> story.caption
        }

    val filterName: String
        get() = when (this) {
            is PostOrReel -> post.filterName
            is StoryItem -> story.filterName
        }

    val shareUrl: String
        get() = when (this) {
            is PostOrReel -> when (post.mediaType) {
                "reel", "video" -> "https://turaburane.vercel.app/reel/${post.id}"
                else -> "https://turaburane.vercel.app/post/${post.id}"
            }
            is StoryItem -> "https://turaburane.vercel.app/profile/${story.authorUsername}"
        }

    val shareText: String
        get() = buildString {
            append("@$authorUsername's $label on Turaburane")
            if (caption.isNotBlank()) append(": $caption")
            append("\n$shareUrl")
        }
}

/**
 * Instagram-style share bottom sheet for Posts, Reels, and Stories:
 * searchable 3-column avatar grid with multi-select checkmarks, optional message bar,
 * real DM send, Add to story, Copy link, Save toggle, and Android external share tray.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstagramShareSheet(
    target: ShareTarget,
    users: List<UserProfile>,
    currentUserId: String,
    isSaved: Boolean = false,
    onDismiss: () -> Unit,
    onSendToUsers: (recipients: List<UserProfile>, noteText: String) -> Unit,
    onAddToStory: () -> Unit,
    onCopyLink: (String) -> Unit,
    onToggleSave: (() -> Unit)? = null,
    onExternalShare: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var messageText by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val others = remember(users, currentUserId, searchQuery) {
        val q = searchQuery.trim().lowercase()
        users.filter { u ->
            u.userId != currentUserId && (
                q.isEmpty() ||
                    u.username.lowercase().contains(q) ||
                    u.displayName.lowercase().contains(q)
                )
        }
    }
    val selectedUsers = remember(users, selectedIds) {
        users.filter { selectedIds.contains(it.userId) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(bottom = 14.dp)
        ) {
            // Compact header showing thumbnail + title
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TuraburaneImage(
                    mediaData = target.previewMedia,
                    contentDescription = "Share preview",
                    filterName = target.filterName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Share ${target.label}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "@${target.authorUsername}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search people input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("share_search_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 3-column Instagram recipient avatar grid
            if (others.isNotEmpty()) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 270.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(others, key = { it.userId }) { user ->
                        val isSelected = selectedIds.contains(user.userId)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedIds = if (isSelected) selectedIds - user.userId
                                    else selectedIds + user.userId
                                }
                                .padding(vertical = 6.dp, horizontal = 4.dp)
                                .testTag("share_user_${user.userId}")
                        ) {
                            Box(modifier = Modifier.size(66.dp)) {
                                UserAvatar(
                                    avatarData = user.avatarData,
                                    username = user.username,
                                    size = 62.dp,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .then(
                                            if (isSelected) {
                                                Modifier
                                                    .border(2.5.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                                    .padding(3.dp)
                                            } else Modifier
                                        )
                                )
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .align(Alignment.BottomEnd)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onBackground)
                                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.background,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = user.displayName.ifBlank { user.username },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (searchQuery.isNotBlank()) "No people matched \"$searchQuery\"."
                        else "Use the options below to add to your story, copy link, or share via other apps.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (selectedUsers.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { if (it.length <= 200) messageText = it },
                    placeholder = { Text("Write a message...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .testTag("share_message_input")
                )
                Button(
                    onClick = {
                        onSendToUsers(selectedUsers, messageText.trim())
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onBackground,
                        contentColor = MaterialTheme.colorScheme.background
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .height(48.dp)
                        .testTag("share_send_button")
                ) {
                    Text(
                        text = if (selectedUsers.size == 1) "Send"
                        else "Send to ${selectedUsers.size} people",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(top = 6.dp)
                )
                // Instagram Bottom Action Tray
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    item {
                        ShareTrayAction(
                            icon = Icons.Rounded.AddCircleOutline,
                            label = "Add to story",
                            onClick = {
                                onAddToStory()
                                onDismiss()
                            },
                            testTag = "share_add_to_story"
                        )
                    }
                    item {
                        ShareTrayAction(
                            icon = Icons.Rounded.Link,
                            label = "Copy link",
                            onClick = {
                                onCopyLink(target.shareUrl)
                                onDismiss()
                            },
                            testTag = "share_copy_link"
                        )
                    }
                    item {
                        ShareTrayAction(
                            iconRes = R.drawable.ic_share,
                            label = "Share to...",
                            onClick = {
                                onExternalShare(target.shareText)
                                onDismiss()
                            },
                            testTag = "share_external"
                        )
                    }
                    if (onToggleSave != null) {
                        item {
                            ShareTrayAction(
                                icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                label = if (isSaved) "Saved" else "Save",
                                onClick = {
                                    onToggleSave()
                                    onDismiss()
                                },
                                testTag = "share_save_toggle"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareTrayAction(
    icon: ImageVector? = null,
    @DrawableRes iconRes: Int? = null,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(68.dp)
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(54.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (iconRes != null) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(24.dp)
                    )
                } else if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(25.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
