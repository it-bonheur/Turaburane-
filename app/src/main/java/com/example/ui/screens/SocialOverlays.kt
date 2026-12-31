package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ModeComment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.auth.currentUserHasPassword
import com.example.auth.setOrUpdateAccountPassword
import com.example.data.CREATE_CATEGORIES
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.MediaUtils
import com.example.data.NotificationItem
import com.example.data.PhotoFilter
import com.example.data.Post
import com.example.data.StoryHighlight
import com.example.data.UiState
import com.example.data.UserNote
import com.example.data.UserProfile
import com.example.ui.components.NotificationsSkeleton
import com.example.ui.components.PostCard
import com.example.ui.components.TuraburaneEmptyState
import com.example.ui.components.TuraburaneImage
import com.example.ui.components.UserAvatar
import com.example.ui.theme.HeartRed
import kotlinx.coroutines.launch

@Composable
internal fun OverlayTopBar(
    title: String,
    onBack: () -> Unit,
    trailing: @Composable () -> Unit = {}
) {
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
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        trailing()
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
}

private enum class NotifFilter(val label: String) {
    ALL("All"),
    LIKES("Likes"),
    COMMENTS("Comments"),
    REUPS("Re-ups"),
    SHARES("Shares"),
    FOLLOWS("Follows")
}

@Composable
fun NotificationsScreen(
    notificationsState: UiState<List<NotificationItem>>,
    allPosts: List<Post> = emptyList(),
    followingIds: Set<String> = emptySet(),
    verifiedUserIds: Set<String> = emptySet(),
    onBack: () -> Unit,
    onUserClick: (String) -> Unit,
    onPostClick: (String) -> Unit,
    onOpenChat: (otherUserId: String, otherUsername: String, otherAvatar: String) -> Unit = { uid, _, _ -> onUserClick(uid) },
    onFollowToggle: (String) -> Unit = {},
    onMarkSeen: (List<NotificationItem>) -> Unit
) {
    BackHandler { onBack() }
    val rawItems = (notificationsState as? UiState.Success)?.data.orEmpty()
    // Chat notifications are delivered to device notifications only and excluded from the in-app Notifications menu
    val items = remember(rawItems) { rawItems.filter { it.type != "message" } }
    val postsMap = remember(allPosts) { allPosts.associateBy { it.id } }
    var selectedFilter by remember { mutableStateOf(NotifFilter.ALL) }
    val unseenCount = remember(items) { items.count { !it.seen } }

    LaunchedEffect(items) {
        if (items.any { !it.seen }) onMarkSeen(items)
    }

    val filteredItems = remember(items, selectedFilter) {
        when (selectedFilter) {
            NotifFilter.ALL -> items
            NotifFilter.LIKES -> items.filter { it.type == "like" || it.type == "story_like" }
            NotifFilter.COMMENTS -> items.filter { it.type == "comment" || it.type == "story_reply" }
            NotifFilter.REUPS -> items.filter { it.type == "reup" }
            NotifFilter.SHARES -> items.filter { it.type == "share" }
            NotifFilter.FOLLOWS -> items.filter { it.type == "follow" }
        }
    }

    val nowMs = remember(filteredItems) { System.currentTimeMillis() }
    val groupedSections = remember(filteredItems, nowMs) {
        val fresh = mutableListOf<NotificationItem>()
        val today = mutableListOf<NotificationItem>()
        val thisWeek = mutableListOf<NotificationItem>()
        val earlier = mutableListOf<NotificationItem>()
        filteredItems.forEach { n ->
            val createdMs = n.createdAt?.toDate()?.time ?: nowMs
            val ageMs = (nowMs - createdMs).coerceAtLeast(0L)
            when {
                !n.seen -> fresh.add(n)
                ageMs < 24L * 60 * 60 * 1000 -> today.add(n)
                ageMs < 7L * 24 * 60 * 60 * 1000 -> thisWeek.add(n)
                else -> earlier.add(n)
            }
        }
        buildList {
            if (fresh.isNotEmpty()) add("New" to fresh)
            if (today.isNotEmpty()) add("Today" to today)
            if (thisWeek.isNotEmpty()) add("This week" to thisWeek)
            if (earlier.isNotEmpty()) add("Earlier" to earlier)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        OverlayTopBar(
            title = "Notifications",
            onBack = onBack,
            trailing = {
                if (unseenCount > 0) {
                    IconButton(
                        onClick = { onMarkSeen(items) },
                        modifier = Modifier.testTag("notifications_mark_all_seen")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = "Mark all read",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        )

        // Instagram Activity category filter strip
        if (items.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(NotifFilter.entries) { filter ->
                    val selected = selectedFilter == filter
                    val count = when (filter) {
                        NotifFilter.ALL -> items.count { !it.seen }
                        NotifFilter.LIKES -> items.count { !it.seen && (it.type == "like" || it.type == "story_like") }
                        NotifFilter.COMMENTS -> items.count { !it.seen && (it.type == "comment" || it.type == "story_reply") }
                        NotifFilter.REUPS -> items.count { !it.seen && it.type == "reup" }
                        NotifFilter.SHARES -> items.count { !it.seen && it.type == "share" }
                        NotifFilter.FOLLOWS -> items.count { !it.seen && it.type == "follow" }
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { selectedFilter = filter },
                        label = {
                            Text(
                                text = if (count > 0 && !selected) "${filter.label} ($count)" else filter.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.testTag("notif_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (notificationsState is UiState.Loading) {
            NotificationsSkeleton()
        } else if (filteredItems.isEmpty()) {
            TuraburaneEmptyState(
                icon = Icons.Rounded.NotificationsNone,
                title = if (items.isEmpty()) stringResource(R.string.no_notifications_title) else "No ${selectedFilter.label.lowercase()} yet",
                body = if (items.isEmpty()) stringResource(R.string.no_notifications_body)
                else "New ${selectedFilter.label.lowercase()} notifications will appear here in real time."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
            ) {
                groupedSections.forEach { (sectionTitle, sectionItems) ->
                    item(key = "hdr_$sectionTitle") {
                        Text(
                            text = sectionTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(top = 12.dp, bottom = 6.dp, start = 4.dp)
                        )
                    }
                    items(sectionItems, key = { it.id }) { item ->
                        val previewPost = item.postId.takeIf { it.isNotBlank() }?.let { postsMap[it] }
                        val badgeBg = when (item.type) {
                            "like", "story_like" -> HeartRed
                            "reup" -> Color(0xFF16A34A)
                            else -> Color(0xFF26262A)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (!item.seen) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    when {
                                        item.type == "message" || item.type == "story_reply" ->
                                            onOpenChat(item.actorId, item.actorUsername, item.actorAvatar)
                                        item.postId.isNotBlank() ->
                                            onPostClick(item.postId)
                                        item.type == "share" ->
                                            onOpenChat(item.actorId, item.actorUsername, item.actorAvatar)
                                        else ->
                                            onUserClick(item.actorId)
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable { onUserClick(item.actorId) }
                            ) {
                                UserAvatar(
                                    avatarData = item.actorAvatar,
                                    username = item.actorUsername,
                                    size = 44.dp,
                                    modifier = Modifier.align(Alignment.CenterStart)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(badgeBg)
                                        .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when (item.type) {
                                        "reup" -> Icon(
                                            imageVector = Icons.Rounded.Repeat,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        "comment", "story_reply" -> Icon(
                                            painter = painterResource(id = R.drawable.ic_chat_nav),
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        "share" -> Icon(
                                            painter = painterResource(id = R.drawable.ic_share),
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        "follow" -> Icon(
                                            imageVector = Icons.Rounded.PersonAdd,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        else -> Icon(
                                            imageVector = Icons.Rounded.Favorite,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            val actorIsVerified = verifiedUserIds.contains(item.actorId)
                            val inlineVerified = remember {
                                mapOf(
                                    "verified_badge" to InlineTextContent(
                                        Placeholder(
                                            width = 14.sp,
                                            height = 14.sp,
                                            placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                                        )
                                    ) {
                                        com.example.ui.components.VerifiedBadge(size = 13.dp)
                                    }
                                )
                            }
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                                        append(item.actorUsername)
                                    }
                                    if (actorIsVerified) {
                                        append(" ")
                                        appendInlineContent("verified_badge", "[verified]")
                                    }
                                    append(" ")
                                    append(item.message)
                                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                        append("  ${MediaUtils.formatRelativeTime(item.createdAt)}")
                                    }
                                },
                                inlineContent = if (actorIsVerified) inlineVerified else emptyMap(),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            when {
                                item.type == "follow" -> {
                                    val isFollowing = followingIds.contains(item.actorId)
                                    Button(
                                        onClick = { onFollowToggle(item.actorId) },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = if (isFollowing) ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurface
                                        ) else ButtonDefaults.buttonColors(
                                            containerColor = com.example.ui.theme.BrandBlue,
                                            contentColor = Color.White
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Text(
                                            text = if (isFollowing) "Following" else "Follow back",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                previewPost != null -> {
                                    TuraburaneImage(
                                        mediaData = previewPost.mediaData,
                                        contentDescription = "Post preview",
                                        filterName = previewPost.filterName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                }
                                item.type == "story_reply" -> {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                onOpenChat(item.actorId, item.actorUsername, item.actorAvatar)
                                            }
                                    ) {
                                        Text(
                                            text = "Reply",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                                !item.seen -> {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onBackground)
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



@Composable
fun PostDetailScreen(
    post: Post?,
    currentUserId: String,
    liked: Boolean,
    saved: Boolean,
    hasActiveStory: Boolean,
    storySeen: Boolean = false,
    onBack: () -> Unit,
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
    autoPlayVideos: Boolean = true,
    externalMuted: Boolean? = null,
    onMuteChange: ((Boolean) -> Unit)? = null,
    authorIsVerified: Boolean = false
) {
    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        OverlayTopBar(title = "Post", onBack = onBack)
        if (post == null) {
            TuraburaneEmptyState(
                icon = Icons.Rounded.Person,
                title = "Post unavailable",
                body = "This post may have been deleted."
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.TopCenter
            ) {
                PostCard(
                    post = post,
                    currentUserId = currentUserId,
                    liked = liked,
                    saved = saved,
                    hasActiveStory = hasActiveStory,
                    storySeen = storySeen,
                    onAuthorClick = onAuthorClick,
                    onStoryRingClick = onStoryRingClick,
                    onLikeToggle = onLikeToggle,
                    onDoubleTapLike = onDoubleTapLike,
                    onCommentClick = onCommentClick,
                    onShareClick = onShareClick,
                    onSaveToggle = onSaveToggle,
                    reupped = reupped,
                    onReupToggle = onReupToggle,
                    onWatchRecorded = onWatchRecorded,
                    onEditPost = onEditPost,
                    onDeletePost = onDeletePost,
                    autoPlayVideos = autoPlayVideos,
                    isActiveInFeed = true,
                    externalMuted = externalMuted,
                    onMuteChange = onMuteChange,
                    authorIsVerified = authorIsVerified,
                    modifier = Modifier.widthIn(max = 600.dp)
                )
            }
        }
    }
}

@Composable
fun EditPostScreen(
    post: Post,
    isSaving: Boolean,
    onBack: () -> Unit,
    onSave: (
        caption: String,
        location: String,
        category: String,
        audioTrack: String,
        filterName: String,
        music: com.example.data.YouTubeTrackSelection?
    ) -> Unit
) {
    BackHandler { onBack() }

    var caption by remember(post.id) { mutableStateOf(post.caption) }
    var location by remember(post.id) { mutableStateOf(post.location) }
    var category by remember(post.id) { mutableStateOf(post.category.ifBlank { CREATE_CATEGORIES.first() }) }
    var audioTrack by remember(post.id) { mutableStateOf(post.audioTrack) }
    var filterName by remember(post.id) { mutableStateOf(post.filterName.ifBlank { "Original" }) }
    var selectedMusic by remember(post.id) { mutableStateOf(post.musicSelection()) }
    var showMusicPicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
    ) {
        OverlayTopBar(
            title = "Edit post",
            onBack = onBack,
            trailing = {
                TextButton(
                    onClick = { onSave(caption, location, category, audioTrack, filterName, selectedMusic) },
                    enabled = !isSaving,
                    modifier = Modifier.testTag("save_post_edit_button")
                ) {
                    if (isSaving) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text(stringResource(R.string.done), fontWeight = FontWeight.Bold)
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TuraburaneImage(
                mediaData = post.mediaData,
                contentDescription = "Post preview",
                filterName = filterName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.25f)
                    .clip(RoundedCornerShape(14.dp))
            )

            Text("Filter", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(PhotoFilter.entries) { f ->
                    val selected = filterName.equals(f.label, ignoreCase = true)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { filterName = f.label }
                    ) {
                        TuraburaneImage(
                            mediaData = post.mediaData,
                            contentDescription = f.label,
                            filterName = f.label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(10.dp)
                                )
                        )
                        Text(f.label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            OutlinedTextField(
                value = caption,
                onValueChange = { if (it.length <= 1000) caption = it },
                label = { Text("Caption") },
                minLines = 3,
                maxLines = 5,
                supportingText = { Text("${caption.length}/1000") },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("edit_post_caption_input")
            )
            OutlinedTextField(
                value = location,
                onValueChange = { if (it.length <= 80) location = it },
                label = { Text("Location") },
                leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = stringResource(R.string.edit_post_music_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    .clickable(enabled = !isSaving) { showMusicPicker = true }
                    .testTag("edit_post_music_row")
            ) {
                val track = selectedMusic
                if (track == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.edit_post_add_music),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = stringResource(R.string.edit_post_add_music),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (track.thumbnailUrl.isNotBlank()) {
                            TuraburaneImage(
                                mediaData = track.thumbnailUrl,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title.ifBlank { "Selected track" },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${track.artist} · ${com.example.data.YouTubeMusicRepository.formatDuration(track.startSec)} (${track.clipSec}s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = { showMusicPicker = true },
                            modifier = Modifier.testTag("edit_post_change_music_button")
                        ) {
                            Text(
                                text = stringResource(R.string.edit_post_change_music),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(
                            onClick = {
                                selectedMusic = null
                                audioTrack = ""
                            },
                            modifier = Modifier.testTag("edit_post_remove_music_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.edit_post_remove_music),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
            if (post.mediaType == "reel" || post.mediaType == "video") {
                OutlinedTextField(
                    value = audioTrack,
                    onValueChange = { if (it.length <= 80) audioTrack = it },
                    label = { Text("Audio label") },
                    leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text("Category", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CREATE_CATEGORIES) { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { onSave(caption, location, category, audioTrack, filterName, selectedMusic) },
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Save changes")
            }
        }
    }

    if (showMusicPicker) {
        InstagramMusicPickerSheet(
            initialSelection = selectedMusic,
            onSelectTrack = { track ->
                selectedMusic = track
                audioTrack = track.displayLabel().take(80)
                showMusicPicker = false
            },
            onDismiss = { showMusicPicker = false }
        )
    }
}

@Composable
fun HighlightViewerScreen(
    highlight: StoryHighlight,
    isOwner: Boolean,
    onClose: () -> Unit,
    onDelete: () -> Unit
) {
    BackHandler { onClose() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        TuraburaneImage(
            mediaData = highlight.storyMediaData.ifBlank { highlight.coverMediaData },
            contentDescription = highlight.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = highlight.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            if (isOwner) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove highlight", tint = Color.White)
                }
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Close highlight", tint = Color.White)
            }
        }
        if (highlight.storyCaption.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.5f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                Text(
                    text = highlight.storyCaption,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
fun SavedPostsScreen(
    posts: List<Post>,
    onBack: () -> Unit,
    onPostClick: (String) -> Unit
) {
    BackHandler { onBack() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        OverlayTopBar(title = "Saved", onBack = onBack)
        if (posts.isEmpty()) {
            TuraburaneEmptyState(
                icon = Icons.Rounded.BookmarkBorder,
                title = "No saved posts yet",
                body = "Tap the bookmark icon on any post or reel to save it here."
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(1.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(posts, key = { it.id }) { post ->
                    GridMediaTile(post = post, onClick = { onPostClick(post.id) })
                }
            }
        }
    }
}

@Composable
fun EditProfileScreen(
    profile: UserProfile,
    onBack: () -> Unit,
    onSave: (username: String, displayName: String, bio: String, website: String, avatarData: String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var username by remember(profile.userId) { mutableStateOf(profile.username) }
    var displayName by remember(profile.userId) { mutableStateOf(profile.displayName) }
    var bio by remember(profile.userId) { mutableStateOf(profile.bio) }
    var website by remember(profile.userId) { mutableStateOf(profile.website) }
    var avatarData by remember(profile.userId) { mutableStateOf(profile.avatarData) }
    var isProcessingAvatar by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingAvatar = true
            scope.launch {
                val encoded = MediaUtils.uploadOrEncodeImage(context, uri, maxDim = 320)
                if (encoded != null) avatarData = encoded
                isProcessingAvatar = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
    ) {
        OverlayTopBar(
            title = stringResource(R.string.settings_personal_details),
            onBack = onBack,
            trailing = {
                TextButton(
                    onClick = { onSave(username, displayName, bio, website, avatarData) },
                    enabled = !isProcessingAvatar,
                    modifier = Modifier.testTag("save_profile_button")
                ) {
                    Text(stringResource(R.string.done), fontWeight = FontWeight.Bold)
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.Center) {
                UserAvatar(avatarData = avatarData, username = username, size = 96.dp)
                if (isProcessingAvatar) CircularProgressIndicator(modifier = Modifier.size(32.dp))
            }
            TextButton(
                onClick = {
                    avatarPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            ) {
                Text("Change profile photo")
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = displayName,
                onValueChange = { if (it.length <= 60) displayName = it },
                label = { Text("Name") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = username,
                onValueChange = { raw ->
                    val cleaned = raw.lowercase().replace(Regex("[^a-z0-9._]"), "")
                    if (cleaned.length <= 30) username = cleaned
                },
                label = { Text("Username") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = bio,
                onValueChange = { if (it.length <= 180) bio = it },
                label = { Text("Bio") },
                minLines = 3,
                maxLines = 4,
                supportingText = { Text("${bio.length}/180") },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = website,
                onValueChange = { if (it.length <= 120) website = it },
                label = { Text("Website") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = { onSave(username, displayName, bio, website, avatarData) },
                enabled = !isProcessingAvatar,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.background
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_profile_changes_button")
            ) {
                Text(stringResource(R.string.profile_save_changes), fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun FollowListScreen(
    title: String,
    userIds: Set<String>,
    allUsers: List<UserProfile>,
    currentUserId: String,
    followingIds: Set<String>,
    followerIds: Set<String> = emptySet(),
    onBack: () -> Unit,
    onUserClick: (String) -> Unit,
    onFollowToggle: (String) -> Unit
) {
    BackHandler { onBack() }
    val profiles = remember(userIds, allUsers) {
        allUsers.filter { userIds.contains(it.userId) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        OverlayTopBar(title = title, onBack = onBack)
        if (profiles.isEmpty()) {
            TuraburaneEmptyState(
                icon = Icons.Rounded.Person,
                title = "No accounts yet",
                body = "People will appear here as connections grow."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                items(profiles, key = { it.userId }) { user ->
                    UserDiscoveryRow(
                        user = user,
                        isSelf = user.userId == currentUserId,
                        isFollowing = followingIds.contains(user.userId),
                        followsYou = followerIds.contains(user.userId),
                        onClick = { onUserClick(user.userId) },
                        onFollowClick = { onFollowToggle(user.userId) }
                    )
                }
            }
        }
    }
}
