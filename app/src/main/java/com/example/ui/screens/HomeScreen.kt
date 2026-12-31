package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected as semanticsSelected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MediaUtils
import com.example.data.Post
import com.example.data.Story
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.HomeFeedSkeleton
import com.example.ui.components.PostCard
import com.example.ui.components.TuraburaneImage
import com.example.ui.components.UserAvatar
import com.example.ui.components.rememberInstagramShimmerBrush
import com.example.ui.theme.HeartRed
import com.example.ui.theme.PacificoFontFamily
import com.example.ui.theme.TuraburaneStoryBrush
import com.google.firebase.Timestamp

private enum class HomeFeedTab { POST, STORY, LIVE, FOLLOWINGS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    currentProfile: UserProfile,
    postsState: UiState<List<Post>>,
    storiesState: UiState<List<Story>>,
    likedPostIds: Set<String>,
    savedPostIds: Set<String>,
    reuppedPostIds: Set<String> = emptySet(),
    seenStoryIds: Set<String>,
    hasUnreadNotifications: Boolean,
    followingIds: Set<String> = emptySet(),
    unreadNotificationsCount: Int = 0,
    unreadChatsCount: Int = 0,
    onReelsClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onMessagesClick: () -> Unit,
    onCreateStoryClick: () -> Unit,
    onCreatePostClick: () -> Unit,
    onOpenStoryViewer: (String) -> Unit,
    onAuthorClick: (String) -> Unit,
    onLikeToggle: (Post) -> Unit,
    onDoubleTapLike: (Post) -> Unit,
    onCommentClick: (Post) -> Unit,
    onShareClick: (Post) -> Unit,
    onReupToggle: (Post) -> Unit = {},
    onSaveToggle: (Post) -> Unit,
    onEditPost: (Post) -> Unit,
    onDeletePost: (Post) -> Unit,
    onOpenReel: (Post) -> Unit = {},
    onRecordWatch: (Post) -> Unit = {},
    isRefreshing: Boolean = false,
    feedRefreshSeed: Long = 0L,
    onRefresh: () -> Unit = {},
    hideLikeCounts: Boolean = false,
    autoPlayVideos: Boolean = true,
    externalMuted: Boolean = true,
    onGlobalMuteChange: (Boolean) -> Unit = {},
    verifiedUserIds: Set<String> = emptySet(),
    onMenuClick: (() -> Unit)? = null,
    showMenuAsMoreVert: Boolean = false,
    showPasswordReminder: Boolean = false,
    onSetPasswordClick: () -> Unit = {},
    onDismissPasswordReminder: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var activeHomeTab by remember { mutableStateOf(HomeFeedTab.POST) }
    val feedListState = rememberLazyListState()
    val lifecycleOwner = LocalLifecycleOwner.current
    var isScreenResumed by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isScreenResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isScreenResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val rawFeedPosts = (postsState as? UiState.Success)?.data.orEmpty()
    // Instagram-style dynamic ranking: on refresh, prioritize newly posted content & suggested creators
    val feedPosts = remember(rawFeedPosts, followingIds, likedPostIds, reuppedPostIds, feedRefreshSeed, currentProfile.userId) {
        val nowMs = System.currentTimeMillis()
        val seedMix = if (feedRefreshSeed == 0L) 0L else feedRefreshSeed
        val isRefreshMode = feedRefreshSeed != 0L
        rawFeedPosts.sortedByDescending { post ->
            val ageMinutes = ((nowMs - (post.createdAt?.toDate()?.time ?: nowMs)).coerceAtLeast(0L)) / 60_000.0
            val ageHours = ageMinutes / 60.0
            val newPostBoost = if (isRefreshMode && ageMinutes < 180.0) 58.0 else if (ageMinutes < 60.0) 34.0 else 0.0
            val recencyScore = 100.0 / (1.0 + ageHours / (if (isRefreshMode) 8.0 else 14.0))
            val engagementScore = (post.likesCount * 2.2) + (post.commentsCount * 3.5) + (post.reupsCount * 4.0)
            val isFollowing = followingIds.contains(post.authorId)
            val isSuggested = !isFollowing && post.authorId != currentProfile.userId
            val socialBoost = when {
                isRefreshMode && isSuggested -> 36.0
                isFollowing -> 24.0
                else -> 10.0
            }
            val mediaBoost = if (post.mediaType == "reel" || post.mediaType == "video") 12.0 else 4.0
            val unseenBoost = if (!likedPostIds.contains(post.id) && !reuppedPostIds.contains(post.id)) 18.0 else 0.0
            val seedHash = ((post.id.hashCode().toLong() * 31L) xor seedMix)
            val dynamicJitter = ((seedHash and 0x7FFF).toDouble() / 0x7FFF.toDouble()) * (if (isRefreshMode) 48.0 else 28.0)
            newPostBoost + recencyScore + engagementScore.coerceAtMost(90.0) + socialBoost + mediaBoost + unseenBoost + dynamicJitter
        }
    }
    val feedPostById = remember(feedPosts) { feedPosts.associateBy { it.id } }
    val activeVideoPostId by remember(feedPostById, activeHomeTab, isScreenResumed) {
        derivedStateOf {
            if (!isScreenResumed || (activeHomeTab != HomeFeedTab.POST && activeHomeTab != HomeFeedTab.FOLLOWINGS)) {
                return@derivedStateOf null
            }
            val layoutInfo = feedListState.layoutInfo
            val viewportStart = layoutInfo.viewportStartOffset
            val viewportEnd = layoutInfo.viewportEndOffset
            val viewportCenter = (viewportStart + viewportEnd) / 2
            layoutInfo.visibleItemsInfo
                .mapNotNull { info ->
                    val id = info.key as? String ?: return@mapNotNull null
                    val post = feedPostById[id] ?: return@mapNotNull null
                    if (post.mediaType != "video" && post.mediaType != "reel" && !post.hasMusic()) return@mapNotNull null
                    val itemStart = info.offset
                    val itemEnd = info.offset + info.size
                    val visiblePx = (minOf(itemEnd, viewportEnd) - maxOf(itemStart, viewportStart)).coerceAtLeast(0)
                    val minVisible = minOf((info.size * 0.15f).toInt(), 80)
                    if (visiblePx < minVisible) return@mapNotNull null
                    val itemCenter = info.offset + info.size / 2
                    id to abs(itemCenter - viewportCenter)
                }
                .minByOrNull { it.second }
                ?.first
        }
    }
    val activeStories = (storiesState as? UiState.Success)?.data.orEmpty()
    val storiesByAuthor = remember(activeStories) {
        activeStories.groupBy { it.authorId }
    }
    val authorIdsWithStories = storiesByAuthor.keys
    val myStories = storiesByAuthor[currentProfile.userId].orEmpty()
    val otherStoryAuthors = remember(storiesByAuthor, currentProfile.userId, seenStoryIds) {
        storiesByAuthor.entries
            .filter { it.key != currentProfile.userId }
            .map { (authorId, list) ->
                val latest = list.first()
                StoryTrayItem(
                    authorId = authorId,
                    username = latest.authorUsername,
                    avatarData = latest.authorAvatar,
                    previewMedia = latest.mediaData,
                    latestCaption = latest.caption,
                    createdAt = latest.createdAt,
                    count = list.size,
                    isVideo = latest.mediaType == "video",
                    allSeen = list.all { seenStoryIds.contains(it.id) }
                )
            }
    }

    val pullToRefreshState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("home_pull_to_refresh")
    ) {
        val totalStoryCount = otherStoryAuthors.size + if (myStories.isNotEmpty()) 1 else 0
        LazyColumn(
            state = feedListState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(bottom = 104.dp)
        ) {
            item(key = "home_top_header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = if (onMenuClick != null) 4.dp else 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onMenuClick != null) {
                            IconButton(
                                onClick = onMenuClick,
                                modifier = Modifier.testTag(
                                    if (showMenuAsMoreVert) "home_more_menu_button"
                                    else "home_sidebar_menu_button"
                                )
                            ) {
                                Icon(
                                    imageVector = if (showMenuAsMoreVert) Icons.Rounded.MoreVert else Icons.Rounded.Menu,
                                    contentDescription = stringResource(R.string.nav_menu),
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.app_name),
                            fontFamily = PacificoFontFamily,
                            fontSize = 27.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )

                        IconButton(
                            onClick = onReelsClick,
                            modifier = Modifier.testTag("home_reels_button")
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_reels),
                                contentDescription = stringResource(R.string.nav_reels),
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Box {
                            IconButton(
                                onClick = onNotificationsClick,
                                modifier = Modifier.testTag("home_notifications_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = stringResource(R.string.notifications),
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            if (hasUnreadNotifications || unreadNotificationsCount > 0) {
                                if (unreadNotificationsCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = (-6).dp, y = 7.dp)
                                            .clip(CircleShape)
                                            .background(HeartRed)
                                            .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape)
                                            .padding(horizontal = 4.dp, vertical = 1.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (unreadNotificationsCount > 9) "9+" else "$unreadNotificationsCount",
                                            fontSize = 9.sp,
                                            lineHeight = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .align(Alignment.TopEnd)
                                            .offset(x = (-10).dp, y = 10.dp)
                                            .clip(CircleShape)
                                            .background(HeartRed)
                                            .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)

                    // YouTube-style upper filter chip menu: Post, Story, Live, Followings (scrolls with feed)
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item(key = "chip_post") {
                            YouTubeFilterChip(
                                label = stringResource(R.string.home_chip_post),
                                selected = activeHomeTab == HomeFeedTab.POST,
                                testTag = "home_chip_post",
                                onClick = { activeHomeTab = HomeFeedTab.POST }
                            )
                        }
                        item(key = "chip_story") {
                            YouTubeFilterChip(
                                label = stringResource(R.string.home_chip_story),
                                selected = activeHomeTab == HomeFeedTab.STORY,
                                testTag = "home_chip_story",
                                onClick = { activeHomeTab = HomeFeedTab.STORY }
                            )
                        }
                        item(key = "chip_live") {
                            YouTubeFilterChip(
                                label = stringResource(R.string.home_chip_live),
                                selected = activeHomeTab == HomeFeedTab.LIVE,
                                testTag = "home_chip_live",
                                onClick = { activeHomeTab = HomeFeedTab.LIVE }
                            )
                        }
                        item(key = "chip_followings") {
                            YouTubeFilterChip(
                                label = stringResource(R.string.home_chip_followings),
                                selected = activeHomeTab == HomeFeedTab.FOLLOWINGS,
                                testTag = "home_chip_followings",
                                onClick = { activeHomeTab = HomeFeedTab.FOLLOWINGS }
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                }
            }
            if (showPasswordReminder) {
                item(key = "password_reminder_banner") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("password_reminder_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.password_reminder_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.password_reminder_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Button(
                                    onClick = onSetPasswordClick,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("password_reminder_set_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.password_reminder_cta),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismissPasswordReminder,
                                modifier = Modifier.testTag("password_reminder_dismiss_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.password_reminder_dismiss),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
            when (activeHomeTab) {
                    HomeFeedTab.STORY -> {
                        item(key = "stories_tab_content") {
                            StoriesTabGrid(
                                currentProfile = currentProfile,
                                myStories = myStories,
                                otherStoryAuthors = otherStoryAuthors,
                                isLoading = storiesState is UiState.Loading,
                                seenStoryIds = seenStoryIds,
                                onCreateStoryClick = onCreateStoryClick,
                                onOpenStoryViewer = onOpenStoryViewer
                            )
                        }
                    }
                    HomeFeedTab.LIVE -> {
                        item(key = "live_tab_content") {
                            LiveEmptyCard(onWatchReels = onReelsClick)
                        }
                    }
                    HomeFeedTab.FOLLOWINGS -> {
                        when (postsState) {
                            is UiState.Loading -> {
                                item(key = "followings_loading") {
                                    HomeFeedSkeleton()
                                }
                            }
                            is UiState.Error -> {
                                item(key = "followings_error") {
                                    Text(
                                        text = postsState.message,
                                        color = MaterialTheme.colorScheme.error,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(32.dp)
                                    )
                                }
                            }
                            is UiState.Success -> {
                                val followingPosts = feedPosts.filter { followingIds.contains(it.authorId) }
                                if (followingPosts.isEmpty()) {
                                    item(key = "followings_empty") {
                                        FollowingsEmptyCard(
                                            onBrowsePosts = { activeHomeTab = HomeFeedTab.POST }
                                        )
                                    }
                                } else {
                                    items(followingPosts, key = { it.id }) { post ->
                                        val isActive = activeHomeTab == HomeFeedTab.FOLLOWINGS && post.id == activeVideoPostId
                                        PostCard(
                                            post = post,
                                            currentUserId = currentProfile.userId,
                                            liked = likedPostIds.contains(post.id),
                                            saved = savedPostIds.contains(post.id),
                                            reupped = reuppedPostIds.contains(post.id),
                                            hasActiveStory = authorIdsWithStories.contains(post.authorId),
                                            storySeen = storiesByAuthor[post.authorId].orEmpty().let { list ->
                                                list.isNotEmpty() && list.all { seenStoryIds.contains(it.id) }
                                            },
                                            onAuthorClick = { onAuthorClick(post.authorId) },
                                            onStoryRingClick = { onOpenStoryViewer(post.authorId) },
                                            onLikeToggle = { onLikeToggle(post) },
                                            onDoubleTapLike = { onDoubleTapLike(post) },
                                            onCommentClick = { onCommentClick(post) },
                                            onShareClick = { onShareClick(post) },
                                            onReupToggle = { onReupToggle(post) },
                                            onSaveToggle = { onSaveToggle(post) },
                                            onEditPost = { onEditPost(post) },
                                            onDeletePost = { onDeletePost(post) },
                                            onOpenReel = if (post.mediaType == "reel") { { onOpenReel(post) } } else null,
                                            onWatchRecorded = { onRecordWatch(post) },
                                            hideLikeCounts = hideLikeCounts,
                                            autoPlayVideos = autoPlayVideos,
                                            isActiveInFeed = isActive,
                                            externalMuted = externalMuted,
                                            onMuteChange = onGlobalMuteChange,
                                            authorIsVerified = verifiedUserIds.contains(post.authorId)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HomeFeedTab.POST -> {
                    item(key = "stories_tray") {
                        val shimmer = rememberInstagramShimmerBrush()
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            item(key = "my_story") {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(74.dp)
                                        .clickable {
                                            if (myStories.isNotEmpty()) onOpenStoryViewer(currentProfile.userId)
                                            else onCreateStoryClick()
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier.size(68.dp),
                                        contentAlignment = Alignment.BottomEnd
                                    ) {
                                        UserAvatar(
                                            avatarData = currentProfile.avatarData,
                                            username = currentProfile.username,
                                            size = 68.dp,
                                            hasActiveStory = myStories.isNotEmpty(),
                                            storySeen = myStories.isNotEmpty() && myStories.all { seenStoryIds.contains(it.id) }
                                        )
                                        if (myStories.isEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                                    .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = "Add story",
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(5.dp))
                                    Text(
                                        text = stringResource(R.string.your_story),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = TextAlign.Center,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            if (storiesState is UiState.Loading) {
                                items(5, key = { "story_shimmer_$it" }) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.width(74.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(68.dp)
                                                .clip(CircleShape)
                                                .background(shimmer)
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .width(48.dp)
                                                .height(10.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(shimmer)
                                        )
                                    }
                                }
                            } else {
                                items(otherStoryAuthors, key = { it.authorId }) { item ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(74.dp)
                                            .clickable { onOpenStoryViewer(item.authorId) }
                                    ) {
                                        UserAvatar(
                                            avatarData = item.avatarData,
                                            username = item.username,
                                            size = 68.dp,
                                            hasActiveStory = true,
                                            storySeen = item.allSeen
                                        )
                                        Spacer(modifier = Modifier.height(5.dp))
                                        Text(
                                            text = item.username,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            softWrap = false,
                                            textAlign = TextAlign.Center,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                    }

                    when (postsState) {
                        is UiState.Loading -> {
                            item(key = "feed_loading") {
                                HomeFeedSkeleton(showStoriesSkeleton = false)
                            }
                        }
                        is UiState.Error -> {
                            item(key = "feed_error") {
                                Text(
                                    text = postsState.message,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp)
                                )
                            }
                        }
                        is UiState.Success -> {
                            if (feedPosts.isEmpty()) {
                                item(key = "empty_feed_welcome") {
                                    WelcomeEmptyFeedCard(
                                        onCreatePost = onCreatePostClick,
                                        onCreateStory = onCreateStoryClick
                                    )
                                }
                            } else {
                                items(feedPosts, key = { it.id }) { post ->
                                    val isActive = activeHomeTab == HomeFeedTab.POST && post.id == activeVideoPostId
                                    PostCard(
                                        post = post,
                                        currentUserId = currentProfile.userId,
                                        liked = likedPostIds.contains(post.id),
                                        saved = savedPostIds.contains(post.id),
                                        reupped = reuppedPostIds.contains(post.id),
                                        hasActiveStory = authorIdsWithStories.contains(post.authorId),
                                        storySeen = storiesByAuthor[post.authorId].orEmpty().let { list ->
                                            list.isNotEmpty() && list.all { seenStoryIds.contains(it.id) }
                                        },
                                        onAuthorClick = { onAuthorClick(post.authorId) },
                                        onStoryRingClick = { onOpenStoryViewer(post.authorId) },
                                        onLikeToggle = { onLikeToggle(post) },
                                        onDoubleTapLike = { onDoubleTapLike(post) },
                                        onCommentClick = { onCommentClick(post) },
                                        onShareClick = { onShareClick(post) },
                                        onReupToggle = { onReupToggle(post) },
                                        onSaveToggle = { onSaveToggle(post) },
                                        onEditPost = { onEditPost(post) },
                                        onDeletePost = { onDeletePost(post) },
                                        onOpenReel = if (post.mediaType == "reel") { { onOpenReel(post) } } else null,
                                        onWatchRecorded = { onRecordWatch(post) },
                                        hideLikeCounts = hideLikeCounts,
                                        autoPlayVideos = autoPlayVideos,
                                        isActiveInFeed = isActive,
                                        externalMuted = externalMuted,
                                        onMuteChange = onGlobalMuteChange,
                                        authorIsVerified = verifiedUserIds.contains(post.authorId)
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

private data class StoryTrayItem(
    val authorId: String,
    val username: String,
    val avatarData: String,
    val previewMedia: String = "",
    val latestCaption: String = "",
    val createdAt: Timestamp? = null,
    val count: Int = 1,
    val isVideo: Boolean = false,
    val allSeen: Boolean = false
)

@Composable
private fun YouTubeFilterChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val containerColor = if (selected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    val contentColor = if (selected) MaterialTheme.colorScheme.onBackground
    else MaterialTheme.colorScheme.onSurfaceVariant
    val borderStroke = if (selected) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f))
    } else null
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .semantics { semanticsSelected = selected }
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = containerColor,
            shape = RoundedCornerShape(8.dp),
            border = borderStroke,
            tonalElevation = 0.dp
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun LiveEmptyCard(onWatchReels: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(HeartRed.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Sensors,
                contentDescription = null,
                tint = HeartRed,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.home_live_empty_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.home_live_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(22.dp))
        Button(
            onClick = onWatchReels,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag("home_live_watch_reels_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.home_live_explore_reels),
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun FollowingsEmptyCard(onBrowsePosts: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Group,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.home_followings_empty_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.home_followings_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(22.dp))
        Button(
            onClick = onBrowsePosts,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag("home_followings_browse_posts_button")
        ) {
            Text(
                text = stringResource(R.string.home_followings_browse_posts),
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun StoriesTabGrid(
    currentProfile: UserProfile,
    myStories: List<Story>,
    otherStoryAuthors: List<StoryTrayItem>,
    isLoading: Boolean,
    seenStoryIds: Set<String>,
    onCreateStoryClick: () -> Unit,
    onOpenStoryViewer: (String) -> Unit
) {
    val shimmer = rememberInstagramShimmerBrush()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val myLatest = myStories.firstOrNull()
        val cards = buildList<StoryGridCardModel> {
            add(StoryGridCardModel.Create(currentProfile))
            if (myLatest != null) {
                add(
                    StoryGridCardModel.Creator(
                        StoryTrayItem(
                            authorId = currentProfile.userId,
                            username = stringResource(R.string.your_story),
                            avatarData = currentProfile.avatarData,
                            previewMedia = myLatest.mediaData,
                            latestCaption = myLatest.caption,
                            createdAt = myLatest.createdAt,
                            count = myStories.size,
                            isVideo = myLatest.mediaType == "video",
                            allSeen = myStories.all { seenStoryIds.contains(it.id) }
                        )
                    )
                )
            }
            otherStoryAuthors.forEach { add(StoryGridCardModel.Creator(it)) }
        }

        if (isLoading) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                repeat(2) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(248.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(shimmer)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                repeat(2) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(248.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(shimmer)
                    )
                }
            }
        } else {
            cards.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { card ->
                        when (card) {
                            is StoryGridCardModel.Create -> {
                                AddStoryGridCard(
                                    profile = card.profile,
                                    onClick = onCreateStoryClick,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            is StoryGridCardModel.Creator -> {
                                ActiveStoryGridCard(
                                    item = card.item,
                                    onClick = { onOpenStoryViewer(card.item.authorId) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            if (myStories.isEmpty() && otherStoryAuthors.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.stories_empty_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.stories_empty_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

private sealed interface StoryGridCardModel {
    data class Create(val profile: UserProfile) : StoryGridCardModel
    data class Creator(val item: StoryTrayItem) : StoryGridCardModel
}

@Composable
private fun AddStoryGridCard(
    profile: UserProfile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
            .height(248.dp)
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .testTag("stories_tab_add_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                UserAvatar(
                    avatarData = profile.avatarData,
                    username = profile.username,
                    size = 74.dp,
                    hasActiveStory = false
                )
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onBackground)
                        .border(2.5.dp, MaterialTheme.colorScheme.background, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.stories_add_new),
                        tint = MaterialTheme.colorScheme.background,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.stories_add_new),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.stories_24h_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ActiveStoryGridCard(
    item: StoryTrayItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ringMod = if (!item.allSeen) {
        Modifier.border(2.dp, TuraburaneStoryBrush, RoundedCornerShape(18.dp))
    } else {
        Modifier.border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
    }
    Box(
        modifier = modifier
            .height(248.dp)
            .clip(RoundedCornerShape(18.dp))
            .then(ringMod)
            .background(Color(0xFF141418))
            .clickable { onClick() }
            .testTag("story_grid_card_${item.authorId}")
    ) {
        if (item.previewMedia.isNotBlank()) {
            TuraburaneImage(
                mediaData = item.previewMedia,
                contentDescription = item.username,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x88000000),
                            Color.Transparent,
                            Color(0xCC000000)
                        )
                    )
                )
        )
        // Top row: avatar + count pill / video icon
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            UserAvatar(
                avatarData = item.avatarData,
                username = item.username,
                size = 38.dp,
                hasActiveStory = true,
                storySeen = item.allSeen
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (item.isVideo) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
        // Bottom metadata
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
        ) {
            if (item.latestCaption.isNotBlank()) {
                Text(
                    text = item.latestCaption,
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
            Text(
                text = item.username,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            item.createdAt?.let { ts ->
                Text(
                    text = MediaUtils.formatRelativeTime(ts),
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun WelcomeEmptyFeedCard(
    onCreatePost: () -> Unit,
    onCreateStory: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_explore_kigali_1798057313454),
                        contentDescription = "Sunlit terrace inspiration",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1.3f)
                            .fillMaxSize()
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .padding(start = 2.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_story_coffee_1798057315283),
                            contentDescription = "Coffee story inspiration",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(bottom = 2.dp)
                        )
                        Image(
                            painter = painterResource(id = R.drawable.img_reel_sunset_1798057315183),
                            contentDescription = "Twilight lake reel inspiration",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp)
                ) {
                    Text(
                        text = stringResource(R.string.empty_feed_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.empty_feed_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onCreatePost,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("empty_feed_create_post_button")
            ) {
                Text(stringResource(R.string.create_first_post), fontWeight = FontWeight.SemiBold)
            }
            Box(
                modifier = Modifier
                    .weight(0.7f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.onBackground)
                    .clickable { onCreateStory() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Add story",
                    color = MaterialTheme.colorScheme.background,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
