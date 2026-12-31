package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Forward
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ChatFileUtils
import com.example.data.ChatMessage
import com.example.data.MediaUtils
import com.example.data.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.theme.HeartRed

private val PRIMARY_REACTIONS = listOf("❤️", "😂", "😮", "😢", "🙏", "👍")
private val EXTRA_REACTIONS = listOf("🔥", "👏", "😍", "🎉", "💯", "👀")

data class ParsedChatMessage(
    val isForwarded: Boolean = false,
    val replyAuthorLabel: String? = null,
    val replySnippet: String? = null,
    val body: String = ""
)

private val STRUCTURED_REPLY_REGEX = Regex("^↩\\s*([^:\"\\n]{1,40}):\\s*\"([^\"]*)\"\\n([\\s\\S]*)$")
private val LEGACY_REPLY_REGEX = Regex("^↩\\s*\"([^\"]*)\"\\n([\\s\\S]*)$")

/**
 * Parses reply and forward markers cleanly while preserving compatibility with existing
 * Firestore message documents (zero breaking schema changes).
 */
fun parseChatMessage(rawText: String): ParsedChatMessage {
    var working = rawText
    var isForwarded = false
    if (working.startsWith("↪ Forwarded\n")) {
        isForwarded = true
        working = working.removePrefix("↪ Forwarded\n")
    } else if (working == "↪ Forwarded") {
        return ParsedChatMessage(isForwarded = true, body = "")
    }

    STRUCTURED_REPLY_REGEX.matchEntire(working)?.let { m ->
        return ParsedChatMessage(
            isForwarded = isForwarded,
            replyAuthorLabel = m.groupValues[1].trim().ifBlank { null },
            replySnippet = m.groupValues[2].trim().ifBlank { null },
            body = m.groupValues[3]
        )
    }

    LEGACY_REPLY_REGEX.matchEntire(working)?.let { m ->
        return ParsedChatMessage(
            isForwarded = isForwarded,
            replyAuthorLabel = null,
            replySnippet = m.groupValues[1].trim().ifBlank { null },
            body = m.groupValues[2]
        )
    }

    return ParsedChatMessage(isForwarded = isForwarded, body = working)
}

fun encodeReplyMessage(replyToAuthor: String, replySnippet: String, body: String): String {
    val cleanSnippet = replySnippet.replace("\n", " ").replace("\"", "'").trim().take(70)
    val cleanAuthor = replyToAuthor.trim().ifBlank { "message" }.take(32)
    return "↩ $cleanAuthor: \"$cleanSnippet\"\n${body.trim()}"
}

fun encodeForwardedMessage(originalText: String): String {
    val parsed = parseChatMessage(originalText)
    val core = parsed.body.trim()
    return if (core.isNotEmpty()) "↪ Forwarded\n$core" else ""
}

/**
 * Full-screen dimmed Instagram-authentic message bubble context overlay with:
 * - Floating emoji reaction pill (+ expandable reactions)
 * - Highlighted message preview
 * - Action card: Reply, Forward, Copy, Pin/Unpin, Unsend/Delete for me, and Details
 */
@Composable
fun MessageActionOverlay(
    message: ChatMessage,
    isMine: Boolean,
    isPinned: Boolean,
    currentReaction: String?,
    bubbleBrush: Brush,
    sharedPostAuthor: String?,
    onReact: (String?) -> Unit,
    onReply: () -> Unit,
    onForward: () -> Unit,
    onCopy: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    onMoreDetails: () -> Unit,
    onDismiss: () -> Unit
) {
    var showMoreEmojis by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 20.dp)
            .testTag("message_action_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
        ) {
            // 1. Floating Emoji Reaction Pill
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = Color(0xFF1F1F23),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(30.dp))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PRIMARY_REACTIONS.forEach { emoji ->
                            val selected = currentReaction == emoji
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) Color.White.copy(alpha = 0.18f) else Color.Transparent)
                                    .clickable {
                                        onReact(if (selected) null else emoji)
                                        onDismiss()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = emoji, fontSize = 22.sp)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .clickable { showMoreEmojis = !showMoreEmojis },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (showMoreEmojis) Icons.Rounded.Close else Icons.Rounded.Add,
                                contentDescription = "More reactions",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showMoreEmojis,
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut()
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EXTRA_REACTIONS.forEach { emoji ->
                                val selected = currentReaction == emoji
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) Color.White.copy(alpha = 0.18f) else Color.Transparent)
                                        .clickable {
                                            onReact(if (selected) null else emoji)
                                            onDismiss()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = emoji, fontSize = 22.sp)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 2. Highlighted Message Preview Bubble
            val parsedPreview = remember(message.text) { parseChatMessage(message.text) }
            Box(
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    .shadow(8.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .then(
                        if (isMine) Modifier.background(bubbleBrush)
                        else Modifier.background(Color(0xFF2C2C30))
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (parsedPreview.isForwarded) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Forward,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Forwarded",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                    if (!parsedPreview.replySnippet.isNullOrBlank()) {
                        Text(
                            text = parsedPreview.replySnippet,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (message.hasAttachment()) {
                        val attachLabel = ChatFileUtils.formatPreviewLabel(message.attachmentType, message.attachmentName)
                        val sizeText = ChatFileUtils.formatSize(message.attachmentSizeBytes)
                        Text(
                            text = listOf(attachLabel, sizeText).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!sharedPostAuthor.isNullOrBlank()) {
                        Text(
                            text = "Shared post by @$sharedPostAuthor",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    if (parsedPreview.body.isNotBlank()) {
                        Text(
                            text = parsedPreview.body,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3. Instagram-Style Action Menu Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1F1F23),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .width(248.dp)
                    .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(18.dp))
            ) {
                Column {
                    Text(
                        text = MediaUtils.formatRelativeTime(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFA1A1AA),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                    HorizontalDivider(color = Color(0x1AFFFFFF), thickness = 0.5.dp)

                    MessageActionRow(
                        label = "Reply",
                        icon = Icons.AutoMirrored.Rounded.Reply,
                        testTag = "msg_action_reply",
                        onClick = {
                            onReply()
                            onDismiss()
                        }
                    )
                    HorizontalDivider(color = Color(0x14FFFFFF), thickness = 0.5.dp)

                    MessageActionRowDrawable(
                        label = "Forward",
                        iconRes = R.drawable.ic_share,
                        testTag = "msg_action_forward",
                        onClick = {
                            onForward()
                            onDismiss()
                        }
                    )
                    HorizontalDivider(color = Color(0x14FFFFFF), thickness = 0.5.dp)

                    if (message.text.isNotBlank()) {
                        MessageActionRow(
                            label = "Copy",
                            icon = Icons.Rounded.ContentCopy,
                            testTag = "msg_action_copy",
                            onClick = {
                                onCopy()
                                onDismiss()
                            }
                        )
                        HorizontalDivider(color = Color(0x14FFFFFF), thickness = 0.5.dp)
                    }

                    MessageActionRow(
                        label = if (isPinned) "Unpin" else "Pin",
                        icon = Icons.Rounded.PushPin,
                        testTag = "msg_action_pin",
                        onClick = {
                            onTogglePin()
                            onDismiss()
                        }
                    )
                    HorizontalDivider(color = Color(0x14FFFFFF), thickness = 0.5.dp)

                    MessageActionRow(
                        label = "Details & more",
                        icon = Icons.Outlined.Info,
                        testTag = "msg_action_more",
                        onClick = {
                            onMoreDetails()
                            onDismiss()
                        }
                    )
                    HorizontalDivider(color = Color(0x1AFFFFFF), thickness = 0.5.dp)

                    MessageActionRow(
                        label = if (isMine) "Unsend" else "Delete for me",
                        icon = Icons.Rounded.DeleteOutline,
                        tint = HeartRed,
                        testTag = "msg_action_delete",
                        onClick = {
                            onDelete()
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageActionRow(
    label: String,
    icon: ImageVector,
    tint: Color = Color.White,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = tint,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun MessageActionRowDrawable(
    label: String,
    iconRes: Int,
    tint: Color = Color.White,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = tint,
            modifier = Modifier.weight(1f)
        )
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Instagram-style multi-select Forward Message bottom sheet with search, circular checkboxes,
 * optional personal note input, primary Send button, and external share row.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForwardMessageSheet(
    message: ChatMessage,
    users: List<UserProfile>,
    currentUserId: String,
    onForwardToUsers: (recipients: List<UserProfile>, note: String) -> Unit,
    onExternalShare: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var search by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateListOf<String>() }
    val parsed = remember(message.text) { parseChatMessage(message.text) }

    val recipients = remember(users, currentUserId, search) {
        val q = search.trim().lowercase()
        users.filter { it.userId != currentUserId }.filter { u ->
            q.isEmpty() || u.username.lowercase().contains(q) || u.displayName.lowercase().contains(q)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Forward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Forward",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (selectedIds.isNotEmpty()) {
                    Text(
                        text = "${selectedIds.size} selected",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (parsed.body.isNotBlank() || message.sharedPostId.isNotBlank() || message.hasAttachment()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val previewFallback = if (message.hasAttachment()) {
                        ChatFileUtils.formatPreviewLabel(message.attachmentType, message.attachmentName)
                    } else {
                        "Shared post"
                    }
                    Text(
                        text = parsed.body.ifBlank { previewFallback },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = if (search.isNotEmpty()) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { search = "" }
                        )
                    }
                } else null,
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
                    .testTag("forward_search_input")
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (recipients.isEmpty()) {
                Text(
                    text = "No matching people found.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                ) {
                    items(recipients, key = { it.userId }) { user ->
                        val isSelected = selectedIds.contains(user.userId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (isSelected) selectedIds.remove(user.userId)
                                    else selectedIds.add(user.userId)
                                }
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .testTag("forward_recipient_${user.userId}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(avatarData = user.avatarData, username = user.username, size = 46.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.displayName.ifBlank { user.username },
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "@${user.username}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.onBackground
                                        else Color.Transparent
                                    )
                                    .border(
                                        width = if (isSelected) 0.dp else 1.8.dp,
                                        color = if (isSelected) Color.Transparent
                                        else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.background,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = selectedIds.isNotEmpty()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { if (it.length <= 240) noteText = it },
                        placeholder = { Text("Write a message...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("forward_note_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val chosen = users.filter { selectedIds.contains(it.userId) }
                            if (chosen.isNotEmpty()) {
                                onForwardToUsers(chosen, noteText.trim())
                                onDismiss()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onBackground,
                            contentColor = MaterialTheme.colorScheme.background
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("forward_send_button")
                    ) {
                        Text(
                            text = if (selectedIds.size == 1) "Send" else "Send to ${selectedIds.size}",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (parsed.body.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onExternalShare(parsed.body)
                            onDismiss()
                        }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Share via other apps...", fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
fun MessageDetailsDialog(
    message: ChatMessage,
    isMine: Boolean,
    otherUsername: String,
    reaction: String?,
    onShareExternally: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Message details") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "From: ${if (isMine) "You" else "@$otherUsername"}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Sent: ${MediaUtils.formatRelativeTime(message.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Status: ${if (isMine) "Sent & delivered" else "Received"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (message.text.isNotBlank()) {
                    Text(
                        text = "Characters: ${message.text.length}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (reaction != null) {
                    Text(
                        text = "Reaction: $reaction",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (message.sharedPostId.isNotBlank()) {
                    Text(
                        text = "Includes a shared post/reel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (message.hasAttachment()) {
                    val attachLabel = ChatFileUtils.formatPreviewLabel(message.attachmentType, message.attachmentName)
                    val sz = ChatFileUtils.formatSize(message.attachmentSizeBytes)
                    Text(
                        text = "Attachment: ${listOf(attachLabel, sz).filter { it.isNotBlank() }.joinToString(" · ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        dismissButton = if (message.text.isNotBlank()) {
            {
                TextButton(onClick = {
                    onShareExternally()
                    onDismiss()
                }) {
                    Text("Share")
                }
            }
        } else null,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
