package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Forward
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhoneMissed
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import com.example.R
import com.example.data.ChatAttachmentPayload
import com.example.data.ChatAttachmentResult
import com.example.data.ChatFileUtils
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.MediaUtils
import com.example.data.MurabureUtils
import com.example.data.Post
import com.example.data.UiState
import com.example.data.UserNote
import com.example.data.UserProfile
import com.example.ui.components.ChatThreadSkeleton
import com.example.ui.components.ChatsInboxSkeleton
import com.example.ui.components.TuraburaneEmptyState
import com.example.ui.components.TuraburaneImage
import com.example.ui.components.UserAvatar
import com.example.data.Story
import com.example.ui.theme.HeartRed

private enum class InboxFilter(val label: String) {
    PRIMARY("Primary"),
    UNREAD("Unread"),
    PEOPLE("People")
}

internal enum class ChatThemePreset(
    val label: String,
    val colors: List<Color>
) {
    MONOCHROME("Monochrome", listOf(Color(0xFF3A3A44), Color(0xFF26262E))),
    LOVE("Love", listOf(Color(0xFFFF4D6D), Color(0xFFE01E5A))),
    OCEAN("Ocean", listOf(Color(0xFF0095F6), Color(0xFF00C6FF))),
    CANDY("Candy", listOf(Color(0xFF833AB4), Color(0xFFF56040))),
    LOFI("Lo-Fi", listOf(Color(0xFF6366F1), Color(0xFF8B5CF6))),
    FOREST("Forest", listOf(Color(0xFF10B981), Color(0xFF047857))),
    CHILL("Chill", listOf(Color(0xFF38BDF8), Color(0xFF6366F1))),
    EMBER("Ember", listOf(Color(0xFFFB923C), Color(0xFFDC2626)))
}

private val QUICK_REACTIONS = listOf("❤️", "😂", "😮", "😢", "🙏", "👍")
private val QUICK_CHIPS = listOf("Hey!", "Love this!", "🔥", "On my way", "Haha", "Thank you!")

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(
    currentProfile: UserProfile,
    conversationsState: UiState<List<Conversation>>,
    notesState: UiState<List<UserNote>>,
    allUsers: List<UserProfile>,
    onBack: (() -> Unit)? = null,
    hasBottomNav: Boolean = false,
    onSaveNote: (String) -> Unit,
    onDeleteNote: () -> Unit,
    onReplyToNote: (UserNote, String) -> Unit = { _, _ -> },
    onOpenChat: (otherUserId: String, otherUsername: String, otherAvatar: String) -> Unit,
    onOpenGroupChat: (conversationId: String) -> Unit = {},
    onCreateGroupChat: (members: List<UserProfile>, groupName: String) -> Unit = { _, _ -> },
    onOpenMurabure: () -> Unit = {},
    activeStories: List<Story> = emptyList(),
    seenStoryIds: Set<String> = emptySet(),
    mutedConversationIds: Set<String> = emptySet(),
    pinnedConversationIds: Set<String> = emptySet(),
    hiddenConversationIds: Set<String> = emptySet(),
    onMarkAsRead: (otherUserId: String) -> Unit = {},
    onMarkAsUnread: (otherUserId: String) -> Unit = {},
    onToggleMuteChat: (conversationId: String) -> Unit = {},
    onTogglePinChat: (conversationId: String) -> Unit = {},
    onDeleteChat: (conversationId: String) -> Unit = {},
    onViewProfile: (userId: String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (onBack != null) {
        BackHandler { onBack() }
    }

    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val notes = (notesState as? UiState.Success)?.data.orEmpty()
    val myNote = notes.firstOrNull { it.userId == currentProfile.userId }
    val otherNotes = remember(notes, currentProfile.userId) {
        notes.filter { it.userId != currentProfile.userId }
    }
    val otherUsers = remember(allUsers, currentProfile.userId) {
        allUsers.filter { it.userId != currentProfile.userId }
    }
    val storiesByAuthor = remember(activeStories) {
        activeStories.groupBy { it.authorId }
    }
    val hasStoryFor: (String) -> Boolean = { uid -> storiesByAuthor.containsKey(uid) }
    val isStorySeenFor: (String) -> Boolean = { uid ->
        val list = storiesByAuthor[uid].orEmpty()
        list.isNotEmpty() && list.all { seenStoryIds.contains(it.id) }
    }

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(InboxFilter.PRIMARY) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var selectedOtherNote by remember { mutableStateOf<UserNote?>(null) }
    var showNewChatDialog by remember { mutableStateOf(false) }
    var selectedChatForMenu by remember { mutableStateOf<Conversation?>(null) }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current

    var nowInboxMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(conversations) {
        while (true) {
            nowInboxMs = System.currentTimeMillis()
            delay(2500L)
        }
    }

    val visibleConversations = remember(conversations, hiddenConversationIds, pinnedConversationIds) {
        conversations
            .filterNot { hiddenConversationIds.contains(it.id) }
            .sortedByDescending { if (pinnedConversationIds.contains(it.id)) 1 else 0 }
    }

    val unreadCount = remember(visibleConversations, currentProfile.userId) {
        visibleConversations.count { it.isUnreadFor(currentProfile.userId) }
    }

    val q = searchQuery.trim().lowercase()
    val filteredConversations = remember(visibleConversations, q, activeFilter, currentProfile.userId) {
        val base = when (activeFilter) {
            InboxFilter.UNREAD -> visibleConversations.filter { it.isUnreadFor(currentProfile.userId) }
            InboxFilter.PEOPLE -> emptyList()
            InboxFilter.PRIMARY -> visibleConversations
        }
        if (q.isEmpty()) base
        else base.filter { conv ->
            conv.otherUserName(currentProfile.userId).lowercase().contains(q) ||
                conv.lastMessageText.lowercase().contains(q)
        }
    }
    val filteredUsers = remember(otherUsers, q) {
        if (q.isEmpty()) otherUsers
        else otherUsers.filter { u ->
            u.username.lowercase().contains(q) || u.displayName.lowercase().contains(q)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .let { if (hasBottomNav) it else it.navigationBarsPadding() }
    ) {
        // Instagram Direct Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = if (onBack != null) 4.dp else 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            }
            Text(
                text = currentProfile.username.ifBlank { "Chats" },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onOpenMurabure,
                modifier = Modifier.testTag("chats_murabure_button")
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_murabure_nav),
                    contentDescription = "Murabure anonymous groups",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(24.dp)
                )
            }
            IconButton(
                onClick = { showNewChatDialog = true },
                modifier = Modifier.testTag("chats_new_message_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonAdd,
                    contentDescription = "New message",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = if (hasBottomNav) 104.dp else 24.dp)
        ) {
            // Instagram Search Bar
            item(key = "chats_search") {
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
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("chats_search_input")
                )
            }

            // Authentic Instagram Notes Strip
            if (q.isEmpty()) {
                item(key = "notes_strip") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "my_note") {
                            InstagramNoteBubbleItem(
                                avatarData = currentProfile.avatarData,
                                username = currentProfile.username,
                                label = stringResource(R.string.your_note),
                                noteText = myNote?.text,
                                placeholder = stringResource(R.string.note_placeholder),
                                isSelf = true,
                                hasActiveStory = hasStoryFor(currentProfile.userId),
                                storySeen = isStorySeenFor(currentProfile.userId),
                                onClick = { showNoteDialog = true },
                                modifier = Modifier.testTag("my_note_bubble")
                            )
                        }

                        items(otherNotes, key = { it.userId }) { note ->
                            InstagramNoteBubbleItem(
                                avatarData = note.avatarData,
                                username = note.username,
                                label = note.username,
                                noteText = note.text,
                                placeholder = "",
                                isSelf = false,
                                hasActiveStory = hasStoryFor(note.userId),
                                storySeen = isStorySeenFor(note.userId),
                                onClick = { selectedOtherNote = note },
                                modifier = Modifier.testTag("note_bubble_${note.userId}")
                            )
                        }
                    }
                }
            }

            // Instagram Direct Inbox Filter Tabs (Primary / Unread / People)
            item(key = "inbox_filters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InboxFilter.entries.forEach { tab ->
                        val selected = activeFilter == tab
                        val label = tab.label
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .then(
                                    if (selected) Modifier.background(MaterialTheme.colorScheme.onBackground)
                                    else Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                                )
                                .clickable { activeFilter = tab }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("chats_filter_${tab.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.background
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (filteredConversations.isNotEmpty()) {
                item(key = "messages_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Messages",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                items(filteredConversations, key = { it.id }) { conv ->
                    val isGroup = conv.isGroupChat()
                    val isSelf = conv.isSelfChat(currentProfile.userId)
                    val otherId = conv.otherUserId(currentProfile.userId)
                    val otherName = conv.otherUserName(currentProfile.userId)
                    val otherAvatar = conv.otherUserAvatar(currentProfile.userId)
                    val isUnread = conv.isUnreadFor(currentProfile.userId)
                    val isPeerTyping = !isGroup && !isSelf && conv.isOtherTyping(currentProfile.userId, nowInboxMs)
                    val isLastSeen = !isGroup && !isSelf && conv.isLastMessageSeenByOther(currentProfile.userId)
                    val displayTitle = when {
                        isGroup -> conv.groupName.ifBlank { "Group chat" }
                        isSelf -> "${currentProfile.username.ifBlank { "You" }} (You)"
                        else -> otherName
                    }
                    val isPinned = pinnedConversationIds.contains(conv.id)
                    val isMuted = mutedConversationIds.contains(conv.id)
                    val isPeerVerified = !isGroup && (
                        (isSelf && currentProfile.isVerified) ||
                            allUsers.any { it.userId == otherId && it.isVerified }
                        )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = {
                                    if (isGroup) onOpenGroupChat(conv.id)
                                    else onOpenChat(otherId, otherName, otherAvatar)
                                },
                                onLongClick = {
                                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                    selectedChatForMenu = conv
                                }
                            )
                            .padding(vertical = 10.dp, horizontal = 16.dp)
                            .testTag("chat_row_${conv.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isGroup) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                if (conv.groupAvatar.isNotBlank()) {
                                    TuraburaneImage(
                                        mediaData = conv.groupAvatar,
                                        contentDescription = displayTitle,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = displayTitle,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        } else {
                            UserAvatar(
                                avatarData = otherAvatar,
                                username = otherName,
                                size = 56.dp,
                                hasActiveStory = hasStoryFor(otherId),
                                storySeen = isStorySeenFor(otherId)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isPeerVerified) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    com.example.ui.components.VerifiedBadge(size = 14.dp)
                                }
                                if (isGroup) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${conv.participantIds.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isPinned) {
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = "Pinned",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                if (isMuted) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsOff,
                                        contentDescription = "Muted",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val previewLabel = remember(conv.lastMessageText, isPeerTyping, isLastSeen) {
                                    when {
                                        isPeerTyping -> "Typing..."
                                        isLastSeen -> "Seen"
                                        else -> {
                                            val p = parseChatMessage(conv.lastMessageText)
                                            when {
                                                p.isForwarded && p.body.isNotBlank() -> "Forwarded: ${p.body}"
                                                p.isForwarded -> "Forwarded message"
                                                p.body.isNotBlank() -> p.body
                                                else -> "Shared a post"
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = previewLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = when {
                                        isPeerTyping -> FontWeight.SemiBold
                                        isUnread -> FontWeight.SemiBold
                                        else -> FontWeight.Normal
                                    },
                                    color = when {
                                        isPeerTyping -> MaterialTheme.colorScheme.onBackground
                                        isUnread -> MaterialTheme.colorScheme.onBackground
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (!isPeerTyping) {
                                    Text(
                                        text = " · ${MediaUtils.formatRelativeTime(conv.updatedAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (isUnread) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onBackground)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Icon(
                            painter = painterResource(id = R.drawable.ic_chat_nav),
                            contentDescription = "Open chat",
                            tint = if (isUnread) MaterialTheme.colorScheme.onBackground
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            // Hide Suggested once the user has active conversations in Primary (like Instagram Direct)
            val showPeopleSection = activeFilter == InboxFilter.PEOPLE ||
                (q.isNotEmpty() && activeFilter != InboxFilter.UNREAD) ||
                (activeFilter == InboxFilter.PRIMARY && visibleConversations.isEmpty() && filteredUsers.isNotEmpty())
            if (showPeopleSection) {
                item(key = "new_chat_header") {
                    Text(
                        text = if (q.isEmpty() && visibleConversations.isEmpty() && activeFilter == InboxFilter.PRIMARY) "Suggested" else "People",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
                if (activeFilter == InboxFilter.PEOPLE || q.isEmpty() || currentProfile.username.lowercase().contains(q) || "you".contains(q)) {
                    item(key = "self_dm_row") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onOpenChat(
                                        currentProfile.userId,
                                        currentProfile.username,
                                        currentProfile.avatarData
                                    )
                                }
                                .padding(vertical = 8.dp, horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(avatarData = currentProfile.avatarData, username = currentProfile.username, size = 48.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${currentProfile.username} (You)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "Message yourself",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "Message",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                items(filteredUsers, key = { "u_${it.userId}" }) { user ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenChat(user.userId, user.username, user.avatarData) }
                            .padding(vertical = 8.dp, horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(avatarData = user.avatarData, username = user.username, size = 48.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    user.username,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (user.isVerified) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    com.example.ui.components.VerifiedBadge(size = 13.dp)
                                }
                            }
                            Text(
                                user.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.onBackground)
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "Message",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.background
                            )
                        }
                    }
                }
            }

            if (conversationsState is UiState.Loading) {
                item(key = "chats_loading") {
                    ChatsInboxSkeleton()
                }
            } else {
                val nothingShown = filteredConversations.isEmpty() &&
                    (activeFilter == InboxFilter.UNREAD || filteredUsers.isEmpty())
                if (nothingShown) {
                    item {
                        TuraburaneEmptyState(
                            icon = Icons.Outlined.ChatBubbleOutline,
                            title = if (activeFilter == InboxFilter.UNREAD) "All caught up!"
                            else stringResource(R.string.no_messages_title),
                            body = when {
                                q.isNotEmpty() -> "No chats matched \"$searchQuery\"."
                                activeFilter == InboxFilter.UNREAD -> "You have no unread messages right now."
                                else -> stringResource(R.string.no_messages_body)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showNoteDialog) {
        NoteComposerSheet(
            profile = currentProfile,
            existingNote = myNote,
            onShare = { text -> onSaveNote(text) },
            onDelete = { onDeleteNote() },
            onDismiss = { showNoteDialog = false }
        )
    }

    selectedOtherNote?.let { targetNote ->
        NoteReplySheet(
            note = targetNote,
            onSendReply = { replyText -> onReplyToNote(targetNote, replyText) },
            onOpenProfile = { onOpenChat(targetNote.userId, targetNote.username, targetNote.avatarData) },
            onDismiss = { selectedOtherNote = null }
        )
    }

    if (showNewChatDialog) {
        NewChatDialog(
            currentProfile = currentProfile,
            allUsers = allUsers,
            onStartDirectChat = { user ->
                showNewChatDialog = false
                onOpenChat(user.userId, user.username, user.avatarData)
            },
            onCreateGroupChat = { members, groupName ->
                showNewChatDialog = false
                onCreateGroupChat(members, groupName)
            },
            onDismiss = { showNewChatDialog = false }
        )
    }

    selectedChatForMenu?.let { menuConv ->
        val menuIsGroup = menuConv.isGroupChat()
        val menuIsSelf = menuConv.isSelfChat(currentProfile.userId)
        val menuOtherId = menuConv.otherUserId(currentProfile.userId)
        val menuDisplayTitle = when {
            menuIsGroup -> menuConv.groupName.ifBlank { "Group chat" }
            menuIsSelf -> "${currentProfile.username.ifBlank { "You" }} (You)"
            else -> menuConv.otherUserName(currentProfile.userId)
        }
        val menuAvatar = menuConv.otherUserAvatar(currentProfile.userId)
        val menuIsUnread = menuConv.isUnreadFor(currentProfile.userId)
        val menuIsPinned = pinnedConversationIds.contains(menuConv.id)
        val menuIsMuted = mutedConversationIds.contains(menuConv.id)

        ModalBottomSheet(
            onDismissRequest = { selectedChatForMenu = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (menuIsGroup) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        UserAvatar(
                            avatarData = menuAvatar,
                            username = menuDisplayTitle,
                            size = 44.dp
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val menuPeerVerified = !menuIsGroup && (
                            (menuIsSelf && currentProfile.isVerified) ||
                                allUsers.any { it.userId == menuOtherId && it.isVerified }
                            )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = menuDisplayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (menuPeerVerified) {
                                Spacer(modifier = Modifier.width(4.dp))
                                com.example.ui.components.VerifiedBadge(size = 15.dp)
                            }
                        }
                        Text(
                            text = if (menuIsGroup) "${menuConv.participantIds.size} members" else "Direct message",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)

                ChatOptionSheetRow(
                    icon = Icons.Rounded.PushPin,
                    label = stringResource(if (menuIsPinned) R.string.chat_action_unpin else R.string.chat_action_pin),
                    testTag = "chat_opt_pin",
                    onClick = {
                        onTogglePinChat(menuConv.id)
                        selectedChatForMenu = null
                    }
                )
                if (!menuIsGroup && !menuIsSelf) {
                    ChatOptionSheetRow(
                        icon = if (menuIsUnread) Icons.Rounded.MarkChatRead else Icons.Rounded.MarkChatUnread,
                        label = stringResource(if (menuIsUnread) R.string.chat_action_mark_read else R.string.chat_action_mark_unread),
                        testTag = "chat_opt_read_toggle",
                        onClick = {
                            if (menuIsUnread) onMarkAsRead(menuOtherId)
                            else onMarkAsUnread(menuOtherId)
                            selectedChatForMenu = null
                        }
                    )
                }
                ChatOptionSheetRow(
                    icon = if (menuIsMuted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                    label = stringResource(if (menuIsMuted) R.string.chat_action_unmute else R.string.chat_action_mute),
                    testTag = "chat_opt_mute",
                    onClick = {
                        onToggleMuteChat(menuConv.id)
                        selectedChatForMenu = null
                    }
                )
                if (!menuIsGroup && !menuIsSelf) {
                    ChatOptionSheetRow(
                        icon = Icons.Rounded.Person,
                        label = stringResource(R.string.chat_action_view_profile),
                        testTag = "chat_opt_view_profile",
                        onClick = {
                            selectedChatForMenu = null
                            onViewProfile(menuOtherId)
                        }
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                ChatOptionSheetRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = stringResource(R.string.chat_action_delete),
                    tint = MaterialTheme.colorScheme.error,
                    testTag = "chat_opt_delete",
                    onClick = {
                        onDeleteChat(menuConv.id)
                        selectedChatForMenu = null
                    }
                )
            }
        }
    }
}

@Composable
private fun ChatOptionSheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 13.dp)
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
            color = tint
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    currentUserId: String,
    otherUsername: String,
    otherAvatar: String,
    messagesState: UiState<List<ChatMessage>>,
    allPosts: List<Post>,
    allUsers: List<UserProfile> = emptyList(),
    onBack: () -> Unit,
    onOtherUserClick: () -> Unit,
    onPostClick: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onSendAttachment: (caption: String, attachment: ChatAttachmentPayload) -> Unit = { _, _ -> },
    onDeleteMessage: (String) -> Unit = {},
    onForwardMessage: (recipient: UserProfile, text: String, sharedPostId: String, attachment: ChatAttachmentPayload?) -> Unit = { _, _, _, _ -> },
    onShowToast: (String) -> Unit = {},
    onStartAudioCall: () -> Unit = {},
    onStartVideoCall: () -> Unit = {},
    otherHasActiveStory: Boolean = false,
    otherStorySeen: Boolean = false,
    conversation: Conversation? = null,
    isSelfChat: Boolean = false,
    onTypingChanged: (Boolean) -> Unit = {},
    onMarkSeen: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("turaburane_chat_themes", Context.MODE_PRIVATE)
    }

    var themePreset by remember(otherUsername) {
        val saved = prefs.getString("theme_$otherUsername", ChatThemePreset.MONOCHROME.name)
        mutableStateOf(ChatThemePreset.entries.firstOrNull { it.name == saved } ?: ChatThemePreset.MONOCHROME)
    }
    var bgPath by remember(otherUsername) {
        mutableStateOf(prefs.getString("bg_$otherUsername", null))
    }
    val bubbleBrush = remember(themePreset) { Brush.linearGradient(themePreset.colors) }

    val rawMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    val postsMap = remember(allPosts) { allPosts.associateBy { it.id } }
    var draft by remember { mutableStateOf("") }
    var showThemeMenu by remember { mutableStateOf(false) }
    var showQuickTray by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var pendingAttachment by remember { mutableStateOf<ChatAttachmentPayload?>(null) }
    var isPreparingAttachment by remember { mutableStateOf(false) }
    val voiceRecorder = remember(context) { VoiceNoteRecorderController(context) }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var voiceElapsedMs by remember { mutableStateOf(0L) }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedActionMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var forwardTargetMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var detailsTargetMsg by remember { mutableStateOf<ChatMessage?>(null) }

    val hiddenKey = "hidden_$otherUsername"
    val hiddenIds = remember(otherUsername) {
        mutableStateMapOf<String, Boolean>().apply {
            prefs.getStringSet(hiddenKey, emptySet())?.forEach { put(it, true) }
        }
    }
    val pinnedKey = "pinned_$otherUsername"
    var pinnedMsgId by remember(otherUsername) {
        mutableStateOf(prefs.getString(pinnedKey, null))
    }
    val reactionsMap = remember(otherUsername) {
        mutableStateMapOf<String, String>().apply {
            prefs.getStringSet("reactions_$otherUsername", emptySet())?.forEach { entry ->
                val parts = entry.split("=", limit = 2)
                if (parts.size == 2) put(parts[0], parts[1])
            }
        }
    }
    val persistReactions: () -> Unit = {
        prefs.edit().putStringSet(
            "reactions_$otherUsername",
            reactionsMap.entries.map { "${it.key}=${it.value}" }.toSet()
        ).apply()
    }
    val messages = remember(rawMessages, hiddenIds.size) {
        rawMessages.filter { !hiddenIds.containsKey(it.id) }
    }
    val pinnedMessage = remember(messages, pinnedMsgId) {
        pinnedMsgId?.let { id -> messages.firstOrNull { it.id == id } }
    }

    BackHandler {
        when {
            selectedActionMsg != null -> selectedActionMsg = null
            else -> onBack()
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val swipeThresholdPx = remember(density) { with(density) { 56.dp.toPx() } }
    var highlightedMsgId by remember { mutableStateOf<String?>(null) }

    var nowTickMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowTickMs = System.currentTimeMillis()
            delay(2000L)
        }
    }
    val isPeerTyping = conversation?.isOtherTyping(currentUserId, nowTickMs) == true
    val isLastSentSeen = remember(conversation, messages, currentUserId) {
        val last = messages.lastOrNull() ?: return@remember false
        if (last.senderId != currentUserId) return@remember false
        val otherSeen = conversation?.otherSeenAtMs(currentUserId) ?: 0L
        val lastMs = last.createdAt?.toDate()?.time ?: conversation?.updatedAt?.toDate()?.time ?: 0L
        otherSeen > 0L && otherSeen >= lastMs
    }

    // Mark conversation seen when opening or receiving a new message from the peer
    LaunchedEffect(messages.size, messages.lastOrNull()?.id, conversation?.lastMessageSenderId) {
        val last = messages.lastOrNull()
        val hasUnreadFromPeer = conversation?.isUnreadFor(currentUserId) == true ||
            (last != null && last.senderId != currentUserId)
        if (hasUnreadFromPeer) {
            onMarkSeen()
        }
    }
    LaunchedEffect(Unit) {
        onMarkSeen()
    }

    // Throttled real-time typing heartbeat while drafting a message
    LaunchedEffect(draft) {
        if (draft.isBlank()) {
            onTypingChanged(false)
        } else {
            onTypingChanged(true)
            while (true) {
                delay(2800L)
                onTypingChanged(true)
            }
        }
    }
    DisposableEffect(otherUsername) {
        onDispose {
            onTypingChanged(false)
            voiceRecorder.cancel()
        }
    }

    LaunchedEffect(isRecordingVoice) {
        if (isRecordingVoice) {
            val started = System.currentTimeMillis()
            voiceElapsedMs = 0L
            while (isRecordingVoice) {
                voiceElapsedMs = (System.currentTimeMillis() - started).coerceAtLeast(0L)
                delay(150L)
            }
        } else {
            voiceElapsedMs = 0L
        }
    }

    LaunchedEffect(messages.size, isPeerTyping) {
        if (messages.isNotEmpty() || isPeerTyping) {
            val targetIndex = messages.size + if (isPeerTyping) 1 else 0
            listState.animateScrollToItem(targetIndex.coerceAtLeast(0))
        }
    }

    LaunchedEffect(highlightedMsgId) {
        if (highlightedMsgId != null) {
            delay(1300L)
            highlightedMsgId = null
        }
    }

    val fileTooLargeMsg = stringResource(R.string.chat_file_too_large)
    val fileReadErrMsg = stringResource(R.string.chat_file_error)
    val voicePermErrMsg = stringResource(R.string.chat_voice_permission_required)
    val voiceTooShortMsg = stringResource(R.string.chat_voice_too_short)
    val voiceFailMsg = stringResource(R.string.chat_voice_failed)

    val startVoiceRecording: () -> Unit = {
        if (voiceRecorder.start()) {
            isRecordingVoice = true
            showQuickTray = false
        } else {
            onShowToast(voiceFailMsg)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceRecording() else onShowToast(voicePermErrMsg)
    }

    val stagePickedUri: (android.net.Uri?, String?) -> Unit = { uri, forcedType ->
        if (uri != null) {
            isPreparingAttachment = true
            scope.launch {
                when (val result = ChatFileUtils.prepareAttachment(context, uri, forcedType)) {
                    is ChatAttachmentResult.Ready -> {
                        pendingAttachment = result.payload
                    }
                    is ChatAttachmentResult.TooLarge -> {
                        onShowToast(fileTooLargeMsg)
                    }
                    is ChatAttachmentResult.Unreadable -> {
                        onShowToast(fileReadErrMsg)
                    }
                }
                isPreparingAttachment = false
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> stagePickedUri(uri, ChatFileUtils.TYPE_IMAGE) }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> stagePickedUri(uri, ChatFileUtils.TYPE_VIDEO) }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> stagePickedUri(uri, null) }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> stagePickedUri(uri, ChatFileUtils.TYPE_AUDIO) }

    val bgPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = MurabureUtils.saveChatBackground(context, "dm_$otherUsername", uri)
                if (savedPath != null) {
                    bgPath = savedPath
                    prefs.edit().putString("bg_$otherUsername", savedPath).apply()
                    onShowToast("Background updated")
                } else {
                    onShowToast("Could not set background image")
                }
            }
        }
    }

    val sendWithReply: (String) -> Unit = { rawText ->
        val trimmed = rawText.trim()
        val staged = pendingAttachment
        if (trimmed.isNotEmpty() || staged != null) {
            val reply = replyTarget
            val finalBody = if (reply != null && trimmed.isNotEmpty()) {
                val parsedReply = parseChatMessage(reply.text)
                val fallbackLabel = if (reply.hasAttachment()) {
                    ChatFileUtils.formatPreviewLabel(reply.attachmentType, reply.attachmentName)
                } else {
                    "Shared post"
                }
                val snippet = parsedReply.body.ifBlank { fallbackLabel }
                val replyAuthor = if (reply.senderId == currentUserId) "yourself" else "@$otherUsername"
                encodeReplyMessage(replyAuthor, snippet, trimmed)
            } else {
                trimmed
            }
            if (staged != null) {
                onSendAttachment(finalBody, staged)
                pendingAttachment = null
            } else {
                onSendMessage(finalBody)
            }
            replyTarget = null
            draft = ""
            showQuickTray = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Instagram Direct Chat Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOtherUserClick() },
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    avatarData = otherAvatar,
                    username = otherUsername,
                    size = 40.dp,
                    hasActiveStory = otherHasActiveStory,
                    storySeen = otherStorySeen
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    val chatPeerId = if (isSelfChat || conversation?.isSelfChat(currentUserId) == true) {
                        currentUserId
                    } else {
                        conversation?.otherUserId(currentUserId).orEmpty()
                    }
                    val chatPeerVerified = remember(chatPeerId, otherUsername, allUsers) {
                        allUsers.any {
                            it.isVerified && (
                                (chatPeerId.isNotBlank() && it.userId == chatPeerId) ||
                                    (chatPeerId.isBlank() && it.username.equals(otherUsername, ignoreCase = true))
                                )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (isSelfChat || conversation?.isSelfChat(currentUserId) == true) "$otherUsername (You)" else otherUsername,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (chatPeerVerified) {
                            Spacer(modifier = Modifier.width(5.dp))
                            com.example.ui.components.VerifiedBadge(size = 15.dp)
                        }
                    }
                    if (isSelfChat || conversation?.isSelfChat(currentUserId) == true) {
                        Text(
                            text = "Message yourself",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (isPeerTyping) {
                        Text(
                            text = "typing...",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
            if (!(isSelfChat || conversation?.isSelfChat(currentUserId) == true)) {
                IconButton(
                    onClick = onStartAudioCall,
                    modifier = Modifier.testTag("chat_audio_call_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Call,
                        contentDescription = stringResource(R.string.call_audio),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(23.dp)
                    )
                }
                IconButton(
                    onClick = onStartVideoCall,
                    modifier = Modifier.testTag("chat_video_call_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Videocam,
                        contentDescription = stringResource(R.string.call_video),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            IconButton(
                onClick = { showThemeMenu = true },
                modifier = Modifier.testTag("chat_theme_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = stringResource(R.string.chat_theme_title),
                    tint = if (themePreset == ChatThemePreset.MONOCHROME) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        themePreset.colors.first()
                    }
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)

        // Pinned message bar
        AnimatedVisibility(visible = pinnedMessage != null) {
            val pinned = pinnedMessage ?: return@AnimatedVisibility
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = "Pinned message",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pinned message",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = pinned.text.ifBlank { "Shared post" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        pinnedMsgId = null
                        prefs.edit().remove(pinnedKey).apply()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Unpin message",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (!bgPath.isNullOrBlank()) {
                TuraburaneImage(
                    mediaData = bgPath!!,
                    contentDescription = "Chat background",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.28f))
                )
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
            // Instagram Direct Profile Intro Header
            item(key = "chat_profile_intro") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    UserAvatar(
                        avatarData = otherAvatar,
                        username = otherUsername,
                        size = 84.dp,
                        hasActiveStory = otherHasActiveStory,
                        storySeen = otherStorySeen
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = otherUsername,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "@$otherUsername",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOtherUserClick() }
                    ) {
                        Text(
                            text = "View profile",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            if (messagesState is UiState.Loading) {
                item(key = "chat_loading") {
                    ChatThreadSkeleton()
                }
            }

            itemsIndexed(messages, key = { _, m -> m.id }) { index, msg ->
                val isMine = msg.senderId == currentUserId
                val nextSameSender = messages.getOrNull(index + 1)?.senderId == msg.senderId
                val prevSameSender = messages.getOrNull(index - 1)?.senderId == msg.senderId
                val isLastMessage = index == messages.lastIndex
                val sharedPost = msg.sharedPostId.takeIf { it.isNotBlank() }?.let { postsMap[it] }
                val reaction = reactionsMap[msg.id]
                val parsed = remember(msg.text) { parseChatMessage(msg.text) }
                val dragOffset = remember(msg.id) { Animatable(0f) }
                var hapticFired by remember(msg.id) { mutableStateOf(false) }
                val isHighlighted = highlightedMsgId == msg.id
                val prevMsg = messages.getOrNull(index - 1)
                val showDateStamp = index == 0 || !ChatFileUtils.isSameCalendarDay(prevMsg?.createdAt, msg.createdAt)
                val dateStampLabel = if (showDateStamp) ChatFileUtils.formatChatDateStamp(msg.createdAt) else ""

                val bubbleShape = RoundedCornerShape(
                    topStart = if (!isMine && prevSameSender && !showDateStamp) 6.dp else 20.dp,
                    topEnd = if (isMine && prevSameSender && !showDateStamp) 6.dp else 20.dp,
                    bottomStart = if (!isMine && nextSameSender) 6.dp else 20.dp,
                    bottomEnd = if (isMine && nextSameSender) 6.dp else 20.dp
                )

                val swipeDirection = if (isMine) -1f else 1f
                val swipeProgress = (abs(dragOffset.value) / swipeThresholdPx).coerceIn(0f, 1f)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (prevSameSender && !showDateStamp) 1.dp else 6.dp)
                        .background(
                            if (isHighlighted) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
                            else Color.Transparent,
                            shape = RoundedCornerShape(14.dp)
                        ),
                    horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                ) {
                    if (dateStampLabel.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 12.dp)
                                .testTag("chat_date_stamp"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dateStampLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    // Instagram-style Forwarded header label
                    if (parsed.isForwarded) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(
                                start = if (isMine) 0.dp else 40.dp,
                                end = if (isMine) 8.dp else 0.dp,
                                bottom = 2.dp
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Forwarded",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Instagram-style Quoted Reply card above bubble (tapping scrolls to original!)
                    if (!parsed.replySnippet.isNullOrBlank()) {
                        val headerText = when {
                            isMine && parsed.replyAuthorLabel == "yourself" -> "You replied to yourself"
                            isMine && !parsed.replyAuthorLabel.isNullOrBlank() -> "You replied to ${parsed.replyAuthorLabel}"
                            isMine -> "You replied"
                            parsed.replyAuthorLabel == "yourself" -> "@$otherUsername replied to themselves"
                            !parsed.replyAuthorLabel.isNullOrBlank() -> "@$otherUsername replied to ${parsed.replyAuthorLabel}"
                            else -> "@$otherUsername replied"
                        }
                        Column(
                            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
                            modifier = Modifier
                                .padding(
                                    start = if (isMine) 0.dp else 36.dp,
                                    end = if (isMine) 4.dp else 0.dp,
                                    bottom = 3.dp
                                )
                        ) {
                            Text(
                                text = headerText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .widthIn(max = 240.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        val matchIdx = messages.indexOfFirst { m ->
                                            m.id != msg.id && parseChatMessage(m.text).body.contains(
                                                parsed.replySnippet.take(24),
                                                ignoreCase = true
                                            )
                                        }
                                        if (matchIdx >= 0) {
                                            highlightedMsgId = messages[matchIdx].id
                                            scope.launch {
                                                listState.animateScrollToItem(matchIdx + 1)
                                            }
                                        }
                                    }
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                if (!isMine) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.5.dp)
                                            .height(18.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f))
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(
                                    text = parsed.replySnippet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isMine) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(2.5.dp)
                                            .height(18.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f))
                                    )
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth()) {
                        // Swipe-to-reply circular badge revealed behind the bubble
                        if (swipeProgress > 0.05f) {
                            Surface(
                                shape = CircleShape,
                                color = if (swipeProgress >= 1f) MaterialTheme.colorScheme.onBackground
                                else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .align(if (isMine) Alignment.CenterEnd else Alignment.CenterStart)
                                    .padding(horizontal = 12.dp)
                                    .size(32.dp)
                                    .scale(0.65f + 0.35f * swipeProgress)
                                    .alpha(swipeProgress)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Reply,
                                        contentDescription = "Reply",
                                        tint = if (swipeProgress >= 1f) MaterialTheme.colorScheme.background
                                        else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset { IntOffset(dragOffset.value.roundToInt(), 0) }
                                .draggable(
                                    orientation = Orientation.Horizontal,
                                    state = rememberDraggableState { delta ->
                                        val next = (dragOffset.value + delta * 0.78f).let { raw ->
                                            if (isMine) raw.coerceIn(-swipeThresholdPx * 1.25f, 0f)
                                            else raw.coerceIn(0f, swipeThresholdPx * 1.25f)
                                        }
                                        scope.launch { dragOffset.snapTo(next) }
                                        val crossed = next * swipeDirection >= swipeThresholdPx
                                        if (crossed && !hapticFired) {
                                            hapticFired = true
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        } else if (!crossed && hapticFired) {
                                            hapticFired = false
                                        }
                                    },
                                    onDragStopped = {
                                        if (dragOffset.value * swipeDirection >= swipeThresholdPx * 0.92f) {
                                            replyTarget = msg
                                        }
                                        hapticFired = false
                                        dragOffset.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 420f))
                                    }
                                )
                        ) {
                            if (!isMine) {
                                if (!nextSameSender) {
                                    UserAvatar(
                                        avatarData = otherAvatar,
                                        username = otherUsername,
                                        size = 26.dp,
                                        modifier = Modifier
                                            .padding(end = 6.dp)
                                            .clickable { onOtherUserClick() }
                                    )
                                } else {
                                    Spacer(modifier = Modifier.width(32.dp))
                                }
                            }

                            val isMissedAudioCall = parsed.body.equals("Missed audio call", ignoreCase = true)
                            val isMissedVideoCall = parsed.body.equals("Missed video call", ignoreCase = true)
                            if (isMissedAudioCall || isMissedVideoCall) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .widthIn(min = 210.dp, max = 278.dp)
                                        .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                                        .combinedClickable(
                                            onClick = { if (isMissedVideoCall) onStartVideoCall() else onStartAudioCall() },
                                            onLongClick = { selectedActionMsg = msg }
                                        )
                                        .testTag("missed_call_card_${msg.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(HeartRed.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (isMissedVideoCall) Icons.Rounded.Videocam else Icons.Rounded.PhoneMissed,
                                                contentDescription = null,
                                                tint = HeartRed,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(
                                                    if (isMissedVideoCall) R.string.call_missed_video else R.string.call_missed_audio
                                                ),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = MediaUtils.formatRelativeTime(msg.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = MaterialTheme.colorScheme.onBackground,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .clickable {
                                                        if (isMissedVideoCall) onStartVideoCall() else onStartAudioCall()
                                                    }
                                                    .testTag("missed_call_back_button")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = if (isMissedVideoCall) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.background,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = stringResource(R.string.call_back),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.background
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else Box(
                                modifier = Modifier.widthIn(max = 278.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(bubbleShape)
                                        .then(
                                            if (isMine) Modifier.background(bubbleBrush)
                                            else Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                                        )
                                        .combinedClickable(
                                            onClick = {},
                                            onDoubleClick = {
                                                if (reactionsMap[msg.id] == "❤️") reactionsMap.remove(msg.id)
                                                else reactionsMap[msg.id] = "❤️"
                                                persistReactions()
                                            },
                                            onLongClick = { selectedActionMsg = msg }
                                        )
                                        .padding(
                                            horizontal = if (sharedPost != null || msg.hasAttachment()) 8.dp else 14.dp,
                                            vertical = if (sharedPost != null || msg.hasAttachment()) 8.dp else 10.dp
                                        )
                                ) {
                                    Column {
                                        if (msg.hasAttachment()) {
                                            ChatAttachmentBubbleContent(
                                                message = msg,
                                                isMine = isMine,
                                                onShowToast = onShowToast
                                            )
                                            if (parsed.body.isNotBlank() || sharedPost != null) {
                                                Spacer(modifier = Modifier.height(6.dp))
                                            }
                                        }
                                        if (sharedPost != null) {
                                            Column(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(MaterialTheme.colorScheme.surface)
                                                    .clickable { onPostClick(sharedPost.id) }
                                            ) {
                                                Box {
                                                    TuraburaneImage(
                                                        mediaData = sharedPost.mediaData,
                                                        contentDescription = "Shared post",
                                                        filterName = sharedPost.filterName,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(165.dp)
                                                    )
                                                    if (sharedPost.mediaType == "reel" || sharedPost.mediaType == "video") {
                                                        Icon(
                                                            painter = painterResource(id = R.drawable.ic_reels),
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .padding(8.dp)
                                                                .size(20.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = "@${sharedPost.authorUsername}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                                )
                                            }
                                            if (parsed.body.isNotBlank()) Spacer(modifier = Modifier.height(6.dp))
                                        }
                                        if (parsed.body.isNotBlank()) {
                                            Text(
                                                text = parsed.body,
                                                color = if (isMine) Color.White
                                                else MaterialTheme.colorScheme.onSurface,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = if (msg.hasAttachment() || sharedPost != null) {
                                                    Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                } else Modifier
                                            )
                                        }
                                    }
                                }

                                if (reaction != null) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surface,
                                        shadowElevation = 2.dp,
                                        modifier = Modifier
                                            .align(if (isMine) Alignment.BottomStart else Alignment.BottomEnd)
                                            .offset(y = 10.dp)
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                            .clickable {
                                                reactionsMap.remove(msg.id)
                                                persistReactions()
                                            }
                                    ) {
                                        Text(
                                            text = reaction,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (reaction != null) Spacer(modifier = Modifier.height(10.dp))
                    if (isMine && isLastMessage) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .padding(top = 4.dp, end = 4.dp)
                                .testTag("chat_seen_status")
                        ) {
                            val statusText = if (isLastSentSeen) {
                                "Seen"
                            } else {
                                "Sent · ${MediaUtils.formatRelativeTime(msg.createdAt)}"
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isLastSentSeen) FontWeight.Medium else FontWeight.Normal,
                                color = if (isLastSentSeen) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                            if (isLastSentSeen) {
                                UserAvatar(
                                    avatarData = otherAvatar,
                                    username = otherUsername,
                                    size = 13.dp
                                )
                            }
                        }
                    }
                }
            }

            if (isPeerTyping) {
                item(key = "peer_typing_indicator") {
                    InstagramTypingBubble(
                        avatarData = otherAvatar,
                        username = otherUsername
                    )
                }
            }
        }
        }

        // Reply Preview Strip
        AnimatedVisibility(visible = replyTarget != null) {
            val target = replyTarget ?: return@AnimatedVisibility
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(30.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(bubbleBrush)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (target.senderId == currentUserId) "Replying to yourself"
                        else "Replying to @$otherUsername",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = parseChatMessage(target.text).body.ifBlank {
                            if (target.hasAttachment()) ChatFileUtils.formatPreviewLabel(target.attachmentType, target.attachmentName)
                            else "Shared post"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { replyTarget = null }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cancel reply", modifier = Modifier.size(18.dp))
                }
            }
        }

        // Quick Emoji & Replies Tray
        AnimatedVisibility(visible = showQuickTray) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                items(QUICK_CHIPS) { chip ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { sendWithReply(chip) }
                    ) {
                        Text(
                            text = chip,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // Staged file attachment preview strip (WhatsApp caption flow + Instagram clean style)
        PendingAttachmentComposerStrip(
            pending = pendingAttachment,
            isPreparing = isPreparingAttachment,
            onRemove = { pendingAttachment = null }
        )

        // Instagram Direct Bottom Pill Composer (switches to Voice Recording bar when active)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
        if (isRecordingVoice) {
            InstagramVoiceRecordingBar(
                elapsedMs = voiceElapsedMs,
                bubbleBrush = bubbleBrush,
                onCancel = {
                    isRecordingVoice = false
                    voiceRecorder.cancel()
                },
                onSend = {
                    isRecordingVoice = false
                    val recorded = voiceRecorder.stop()
                    if (recorded == null) {
                        onShowToast(voiceTooShortMsg)
                    } else {
                        isPreparingAttachment = true
                        scope.launch {
                            when (val res = ChatFileUtils.prepareAudioFile(context, recorded.file, recorded.durationMs)) {
                                is ChatAttachmentResult.Ready -> {
                                    onSendAttachment("", res.payload)
                                }
                                is ChatAttachmentResult.TooLarge -> onShowToast(fileTooLargeMsg)
                                is ChatAttachmentResult.Unreadable -> onShowToast(voiceFailMsg)
                            }
                            isPreparingAttachment = false
                        }
                    }
                }
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(bubbleBrush)
                        .clickable { showQuickTray = !showQuickTray }
                        .testTag("chat_quick_tray_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mood,
                        contentDescription = "Quick reactions",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 1000) draft = it },
                    placeholder = {
                        Text(
                            if (pendingAttachment != null) stringResource(R.string.chat_file_caption_hint)
                            else "Message..."
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )
                val canSend = draft.trim().isNotEmpty() || pendingAttachment != null
                if (!canSend) {
                    IconButton(
                        onClick = { showAttachmentSheet = true },
                        modifier = Modifier.testTag("chat_attach_file_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.chat_attach_file),
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            val hasMic = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasMic) {
                                startVoiceRecording()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier.testTag("chat_voice_record_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = stringResource(R.string.chat_voice_record),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = { showAttachmentSheet = true },
                        modifier = Modifier.testTag("chat_attach_file_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.chat_attach_file),
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(bubbleBrush)
                            .clickable { sendWithReply(draft) }
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                            .testTag("chat_send_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Send",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send message",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showThemeMenu) {
        ChatThemeAndBackgroundSheet(
            selectedPresetName = themePreset.name,
            hasBackgroundImage = !bgPath.isNullOrBlank(),
            onSelectPreset = { name ->
                val preset = ChatThemePreset.entries.firstOrNull { it.name == name } ?: ChatThemePreset.MONOCHROME
                themePreset = preset
                prefs.edit().putString("theme_$otherUsername", preset.name).apply()
            },
            onPickBackgroundImage = {
                bgPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onRemoveBackgroundImage = {
                MurabureUtils.removeChatBackground(bgPath)
                bgPath = null
                prefs.edit().remove("bg_$otherUsername").apply()
                onShowToast("Background removed")
            },
            onDismiss = { showThemeMenu = false }
        )
    }

    // Instagram-style WhatsApp File Picker Sheet
    if (showAttachmentSheet) {
        ChatAttachmentSheet(
            onPickPhoto = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPickVideo = {
                videoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                )
            },
            onPickDocument = {
                documentPickerLauncher.launch(
                    arrayOf(
                        "application/pdf",
                        "application/msword",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        "application/vnd.ms-excel",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "application/vnd.ms-powerpoint",
                        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                        "application/zip",
                        "text/plain",
                        "text/csv",
                        "*/*"
                    )
                )
            },
            onPickAudio = {
                audioPickerLauncher.launch(arrayOf("audio/*"))
            },
            onDismiss = { showAttachmentSheet = false }
        )
    }

    // Instagram-style Full-Screen Dimmed Message Action Overlay
    selectedActionMsg?.let { msg ->
        val isMine = msg.senderId == currentUserId
        val sharedAuthor = msg.sharedPostId.takeIf { it.isNotBlank() }?.let { postsMap[it]?.authorUsername }
        MessageActionOverlay(
            message = msg,
            isMine = isMine,
            isPinned = pinnedMsgId == msg.id,
            currentReaction = reactionsMap[msg.id],
            bubbleBrush = bubbleBrush,
            sharedPostAuthor = sharedAuthor,
            onReact = { emoji ->
                if (emoji == null) reactionsMap.remove(msg.id)
                else reactionsMap[msg.id] = emoji
                persistReactions()
            },
            onReply = { replyTarget = msg },
            onForward = { forwardTargetMsg = msg },
            onCopy = {
                val cb = context.getSystemService(ClipboardManager::class.java)
                val cleanBody = parseChatMessage(msg.text).body.ifBlank { msg.text }
                cb?.setPrimaryClip(ClipData.newPlainText("Message", cleanBody))
                onShowToast("Message copied")
            },
            onTogglePin = {
                if (pinnedMsgId == msg.id) {
                    pinnedMsgId = null
                    prefs.edit().remove(pinnedKey).apply()
                    onShowToast("Message unpinned")
                } else {
                    pinnedMsgId = msg.id
                    prefs.edit().putString(pinnedKey, msg.id).apply()
                    onShowToast("Message pinned")
                }
            },
            onDelete = {
                if (isMine) {
                    onDeleteMessage(msg.id)
                } else {
                    hiddenIds[msg.id] = true
                    prefs.edit().putStringSet(hiddenKey, hiddenIds.keys.toSet()).apply()
                    onShowToast("Message deleted for you")
                }
                if (pinnedMsgId == msg.id) {
                    pinnedMsgId = null
                    prefs.edit().remove(pinnedKey).apply()
                }
            },
            onMoreDetails = { detailsTargetMsg = msg },
            onDismiss = { selectedActionMsg = null }
        )
    }

    // Instagram-style Multi-select Forward Message Sheet
    forwardTargetMsg?.let { msg ->
        ForwardMessageSheet(
            message = msg,
            users = allUsers,
            currentUserId = currentUserId,
            onForwardToUsers = { recipients, note ->
                val forwardedCore = encodeForwardedMessage(msg.text)
                val forwardedBody = when {
                    forwardedCore.isNotBlank() && note.isNotBlank() -> "$forwardedCore\n\n$note"
                    forwardedCore.isNotBlank() -> forwardedCore
                    note.isNotBlank() -> note
                    else -> ""
                }
                val attachPayload = if (msg.hasAttachment()) {
                    ChatAttachmentPayload(
                        type = msg.attachmentType,
                        dataUri = msg.attachmentData,
                        fileName = msg.attachmentName,
                        mimeType = msg.attachmentMime,
                        sizeBytes = msg.attachmentSizeBytes
                    )
                } else null
                recipients.forEach { recipient ->
                    onForwardMessage(recipient, forwardedBody, msg.sharedPostId, attachPayload)
                }
                if (recipients.size > 1) {
                    onShowToast("Forwarded to ${recipients.size} people")
                }
            },
            onExternalShare = { body ->
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, body)
                }
                context.startActivity(Intent.createChooser(sendIntent, "Share message"))
            },
            onDismiss = { forwardTargetMsg = null }
        )
    }

    // Message Details Dialog
    detailsTargetMsg?.let { msg ->
        MessageDetailsDialog(
            message = msg,
            isMine = msg.senderId == currentUserId,
            otherUsername = otherUsername,
            reaction = reactionsMap[msg.id],
            onShareExternally = {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, msg.text)
                }
                context.startActivity(Intent.createChooser(sendIntent, "Share message"))
            },
            onDismiss = { detailsTargetMsg = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatThemeAndBackgroundSheet(
    selectedPresetName: String,
    hasBackgroundImage: Boolean,
    onSelectPreset: (String) -> Unit,
    onPickBackgroundImage: () -> Unit,
    onRemoveBackgroundImage: () -> Unit,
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
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_theme_sheet"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.chat_theme_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    textAlign = TextAlign.Center
                )
            }
            // Chat Background Image section (Instagram-style)
            item {
                Text(
                    text = "Chat background",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onPickBackgroundImage()
                            }
                            .testTag("chat_theme_pick_background")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (hasBackgroundImage) "Change image" else "Choose image",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (hasBackgroundImage) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onRemoveBackgroundImage() }
                                .testTag("chat_theme_remove_background")
                        ) {
                            Text(
                                text = "Remove",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                Text(
                    text = "Colors",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }
            items(ChatThemePreset.entries, key = { it.name }) { preset ->
                val isSelected = preset.name == selectedPresetName
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectPreset(preset.name) }
                        .padding(horizontal = 12.dp, vertical = 11.dp)
                        .testTag("chat_theme_option_${preset.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(preset.colors))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InstagramTypingBubble(
    avatarData: String,
    username: String
) {
    val infiniteTransition = rememberInfiniteTransition(label = "typing_dots")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("chat_typing_indicator"),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        UserAvatar(
            avatarData = avatarData,
            username = username,
            size = 28.dp,
            hasActiveStory = false
        )
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { idx ->
                    val phase by infiniteTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(
                                durationMillis = 500,
                                delayMillis = idx * 140,
                                easing = FastOutSlowInEasing
                            ),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "typing_dot_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .offset(y = (-3f * phase).dp)
                            .alpha(0.35f + 0.65f * phase)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                }
            }
        }
    }
}
