package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MediaUtils
import com.example.data.Post
import com.example.data.ReelPlaylist
import com.example.data.StoryHighlight
import com.example.data.UserProfile
import com.example.ui.components.TuraburaneEmptyState
import com.example.ui.components.TuraburaneImage
import com.example.ui.components.UserAvatar
import com.example.ui.theme.BrandBlue

@Composable
fun ProfileScreen(
    profile: UserProfile,
    isOwnProfile: Boolean,
    allPosts: List<Post>,
    savedPostIds: Set<String> = emptySet(),
    reuppedPostIds: Set<String> = emptySet(),
    playlists: List<ReelPlaylist> = emptyList(),
    highlights: List<StoryHighlight>,
    isFollowing: Boolean,
    followsYou: Boolean = false,
    followingIds: Set<String> = emptySet(),
    followerIds: Set<String> = emptySet(),
    suggestedUsers: List<UserProfile> = emptyList(),
    hasActiveStory: Boolean,
    storySeen: Boolean = false,
    onBack: (() -> Unit)? = null,
    onCreatePostClick: () -> Unit,
    onCreateStoryClick: () -> Unit = onCreatePostClick,
    onEditProfileClick: () -> Unit,
    onShareProfileClick: () -> Unit,
    onFollowToggle: () -> Unit,
    onFollowUserToggle: (String) -> Unit = {},
    onUserClick: (String) -> Unit = {},
    onMessageClick: () -> Unit,
    onFollowersClick: () -> Unit,
    onFollowingClick: () -> Unit,
    onStoryRingClick: () -> Unit,
    onHighlightClick: (StoryHighlight) -> Unit,
    onAddHighlight: (title: String, coverMediaData: String, caption: String) -> Unit,
    onPostClick: (String) -> Unit,
    onCreatePlaylist: (title: String, description: String) -> Unit = { _, _ -> },
    onUpdatePlaylist: (playlistId: String, title: String, description: String) -> Unit = { _, _, _ -> },
    onDeletePlaylist: (playlistId: String) -> Unit = {},
    onOpenPlaylist: (ReelPlaylist) -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenBadgeSubscription: () -> Unit = {},
    onOpenAccountSwitcher: () -> Unit = {},
    onToggleTheme: () -> Unit,
    onSignOutClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (onBack != null) {
        BackHandler { onBack() }
    }

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showDiscover by remember { mutableStateOf(false) }
    var showAddHighlightDialog by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<ReelPlaylist?>(null) }
    var deletingPlaylist by remember { mutableStateOf<ReelPlaylist?>(null) }
    var newHighlightTitle by remember { mutableStateOf("") }
    var newHighlightMedia by remember { mutableStateOf("res:img_explore_kigali") }

    val userPosts = remember(allPosts, profile.userId) {
        allPosts.filter { it.authorId == profile.userId }
    }
    val userReels = remember(userPosts) {
        userPosts.filter { it.mediaType == "reel" || it.mediaType == "video" }
    }
    val reuppedPosts = remember(allPosts, reuppedPostIds) {
        allPosts.filter { reuppedPostIds.contains(it.id) }
    }
    val postsById = remember(allPosts) { allPosts.associateBy { it.id } }
    val discoverList = remember(suggestedUsers, profile.userId) {
        suggestedUsers.filter { it.userId != profile.userId }
    }

    val displayedPosts = when (selectedTabIndex) {
        0 -> userPosts
        1 -> userReels
        2 -> reuppedPosts
        else -> emptyList()
    }
    val tabCount = 4

    val followLabel = when {
        isFollowing -> stringResource(R.string.following)
        followsYou -> stringResource(R.string.follow_back)
        else -> stringResource(R.string.follow)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Instagram Profile Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .padding(start = if (onBack != null) 4.dp else 16.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            }
            if (isOwnProfile) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpenAccountSwitcher() }
                        .padding(vertical = 8.dp, horizontal = 2.dp)
                        .testTag("profile_account_switcher_trigger")
                ) {
                    Text(
                        text = profile.username.ifBlank { "profile" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        letterSpacing = (-0.3).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (profile.isVerified) {
                        Spacer(modifier = Modifier.width(5.dp))
                        com.example.ui.components.VerifiedBadge(size = 18.dp)
                    }
                    Spacer(modifier = Modifier.width(3.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Switch account",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = profile.username.ifBlank { "profile" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        letterSpacing = (-0.2).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (profile.isVerified) {
                        Spacer(modifier = Modifier.width(5.dp))
                        com.example.ui.components.VerifiedBadge(size = 17.dp)
                    }
                }
            }

            if (isOwnProfile) {
                IconButton(
                    onClick = onCreatePostClick,
                    modifier = Modifier.testTag("profile_create_button")
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Create post",
                                tint = MaterialTheme.colorScheme.background,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("profile_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = "Profile menu",
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (profile.isVerified) R.string.badge_sub_menu_manage
                                        else R.string.badge_sub_menu_get
                                    )
                                )
                            },
                            leadingIcon = {
                                com.example.ui.components.VerifiedBadge(size = 20.dp)
                            },
                            modifier = Modifier.testTag("profile_menu_verified_badge"),
                            onClick = {
                                menuExpanded = false
                                onOpenBadgeSubscription()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Settings and activity") },
                            leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenSettings()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Switch or add account") },
                            leadingIcon = { Icon(Icons.Rounded.SwitchAccount, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenAccountSwitcher()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Switch light / dark theme") },
                            leadingIcon = { Icon(Icons.Rounded.DarkMode, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onToggleTheme()
                            }
                        )
                    }
                }
            } else {
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.share_profile)) },
                            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onShareProfileClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.message)) },
                            onClick = {
                                menuExpanded = false
                                onMessageClick()
                            }
                        )
                    }
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(bottom = 104.dp),
            horizontalArrangement = Arrangement.spacedBy(1.5.dp),
            verticalArrangement = Arrangement.spacedBy(1.5.dp)
        ) {
            // Instagram Profile Header
            item(span = { GridItemSpan(3) }, key = "profile_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Avatar with Story Ring + "+" badge on own profile
                        Box(contentAlignment = Alignment.BottomEnd) {
                            UserAvatar(
                                avatarData = profile.avatarData,
                                username = profile.username,
                                size = 86.dp,
                                hasActiveStory = hasActiveStory,
                                storySeen = storySeen,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        if (hasActiveStory) onStoryRingClick()
                                        else if (isOwnProfile) onCreateStoryClick()
                                    }
                            )
                            if (isOwnProfile && !hasActiveStory) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onBackground)
                                        .border(2.5.dp, MaterialTheme.colorScheme.background, CircleShape)
                                        .clickable { onCreateStoryClick() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Add story",
                                        tint = MaterialTheme.colorScheme.background,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(20.dp))

                        // Instagram Stats Column (Display Name above or clean 3-stat row)
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                ProfileStatItem(
                                    count = userPosts.size.toLong(),
                                    label = "posts",
                                    onClick = {}
                                )
                                ProfileStatItem(
                                    count = profile.followersCount,
                                    label = "followers",
                                    onClick = onFollowersClick
                                )
                                ProfileStatItem(
                                    count = profile.followingCount,
                                    label = "following",
                                    onClick = onFollowingClick
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Display name + optional "Follows you" pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = profile.displayName.ifBlank { profile.username },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (profile.isVerified) {
                                com.example.ui.components.VerifiedBadge(size = 14.dp)
                            }
                        }
                        if (!isOwnProfile && followsYou) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = stringResource(R.string.follows_you),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (profile.bio.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = profile.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 19.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    if (profile.website.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = BrandBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = profile.website,
                                style = MaterialTheme.typography.labelLarge,
                                color = BrandBlue,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Instagram Action Buttons Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isOwnProfile) {
                            Button(
                                onClick = onEditProfileClick,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .testTag("edit_profile_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.edit_profile),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                            Button(
                                onClick = onShareProfileClick,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.share_profile),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        } else {
                            Button(
                                onClick = onFollowToggle,
                                shape = RoundedCornerShape(8.dp),
                                colors = if (isFollowing) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    )
                                } else {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.onBackground,
                                        contentColor = MaterialTheme.colorScheme.background
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .testTag("profile_follow_button")
                            ) {
                                Text(
                                    text = followLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                            Button(
                                onClick = onMessageClick,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.message),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }

                        if (discoverList.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showDiscover = !showDiscover }
                                    .testTag("profile_discover_toggle")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (showDiscover) Icons.Rounded.PersonAdd else Icons.Outlined.PersonAdd,
                                        contentDescription = stringResource(R.string.discover_people),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Expandable Instagram "Discover people" horizontal cards
                    AnimatedVisibility(
                        visible = showDiscover && discoverList.isNotEmpty(),
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(modifier = Modifier.padding(top = 14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.discover_people),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(end = 4.dp)
                            ) {
                                items(discoverList, key = { it.userId }) { user ->
                                    val userIsFollowing = followingIds.contains(user.userId)
                                    val userFollowsMe = followerIds.contains(user.userId)
                                    DiscoverPersonCard(
                                        user = user,
                                        isFollowing = userIsFollowing,
                                        followsYou = userFollowsMe,
                                        onClick = { onUserClick(user.userId) },
                                        onFollowClick = { onFollowUserToggle(user.userId) }
                                    )
                                }
                            }
                        }
                    }

                    // Instagram Story Highlights Row
                    if (isOwnProfile || highlights.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(highlights, key = { it.id }) { item ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(68.dp)
                                        .clickable { onHighlightClick(item) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                            .padding(3.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        TuraburaneImage(
                                            mediaData = item.coverMediaData,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(5.dp))
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (isOwnProfile) {
                                item(key = "add_highlight") {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(68.dp)
                                            .clickable { showAddHighlightDialog = true }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                                .clip(CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "New highlight",
                                                tint = MaterialTheme.colorScheme.onBackground,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(5.dp))
                                        Text(
                                            text = "New",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Instagram Profile Grid Tabs (Posts / Reels / Re-up / Playlists)
            item(span = { GridItemSpan(3) }, key = "profile_tabs") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                    TabRow(
                        selectedTabIndex = selectedTabIndex.coerceIn(0, tabCount - 1),
                        containerColor = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        indicator = { tabPositions ->
                            val safeIndex = selectedTabIndex.coerceIn(0, tabPositions.lastIndex)
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[safeIndex]),
                                height = 1.5.dp,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        },
                        divider = {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                thickness = 0.5.dp
                            )
                        }
                    ) {
                        Tab(
                            selected = selectedTabIndex == 0,
                            onClick = { selectedTabIndex = 0 },
                            modifier = Modifier.testTag("profile_tab_posts"),
                            icon = {
                                Icon(
                                    imageVector = if (selectedTabIndex == 0) Icons.Rounded.GridOn else Icons.Outlined.GridOn,
                                    contentDescription = "Posts grid",
                                    tint = if (selectedTabIndex == 0) MaterialTheme.colorScheme.onBackground
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                        )
                        Tab(
                            selected = selectedTabIndex == 1,
                            onClick = { selectedTabIndex = 1 },
                            modifier = Modifier.testTag("profile_tab_reels"),
                            icon = {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_reels),
                                    contentDescription = "Reels grid",
                                    tint = if (selectedTabIndex == 1) MaterialTheme.colorScheme.onBackground
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        )
                        Tab(
                            selected = selectedTabIndex == 2,
                            onClick = { selectedTabIndex = 2 },
                            modifier = Modifier.testTag("profile_tab_reup"),
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.Repeat,
                                    contentDescription = stringResource(R.string.reup_label),
                                    tint = if (selectedTabIndex == 2) MaterialTheme.colorScheme.onBackground
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        )
                        Tab(
                            selected = selectedTabIndex == 3,
                            onClick = { selectedTabIndex = 3 },
                            modifier = Modifier.testTag("profile_tab_playlists"),
                            icon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                    contentDescription = stringResource(R.string.playlist_title),
                                    tint = if (selectedTabIndex == 3) MaterialTheme.colorScheme.onBackground
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        )
                    }
                }
            }

            if (selectedTabIndex == 3) {
                if (isOwnProfile) {
                    item(span = { GridItemSpan(3) }, key = "profile_new_playlist_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.playlist_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Button(
                                onClick = { showCreatePlaylistDialog = true },
                                shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.onBackground,
                                    contentColor = MaterialTheme.colorScheme.background
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("profile_new_playlist_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.playlist_new),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                if (playlists.isEmpty()) {
                    item(span = { GridItemSpan(3) }, key = "profile_playlists_empty") {
                        TuraburaneEmptyState(
                            icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                            title = stringResource(R.string.playlist_empty_title),
                            body = if (isOwnProfile) stringResource(R.string.playlist_empty_body)
                            else "No playlists yet.",
                            actionLabel = if (isOwnProfile) stringResource(R.string.playlist_new) else null,
                            onAction = if (isOwnProfile) ({ showCreatePlaylistDialog = true }) else null
                        )
                    }
                } else {
                    items(
                        items = playlists,
                        span = { GridItemSpan(3) },
                        key = { "playlist_${it.id}" }
                    ) { playlist ->
                        PlaylistCard(
                            playlist = playlist,
                            postsById = postsById,
                            ownerUsername = profile.username,
                            isOwner = isOwnProfile,
                            onClick = { onOpenPlaylist(playlist) },
                            onEdit = { editingPlaylist = playlist },
                            onDelete = { deletingPlaylist = playlist }
                        )
                    }
                }
            } else if (displayedPosts.isEmpty()) {
                item(span = { GridItemSpan(3) }, key = "profile_empty") {
                    TuraburaneEmptyState(
                        icon = when (selectedTabIndex) {
                            1 -> Icons.Rounded.VideoLibrary
                            2 -> Icons.Rounded.Repeat
                            else -> Icons.Outlined.CameraAlt
                        },
                        title = when (selectedTabIndex) {
                            1 -> "No reels yet"
                            2 -> "No re-ups yet"
                            else -> "Share photos"
                        },
                        body = when (selectedTabIndex) {
                            1 -> "Reels and videos shared by ${profile.username} will show up here."
                            2 -> stringResource(R.string.activity_empty_reups)
                            else -> if (isOwnProfile) "When you share photos, they will appear on your profile."
                            else "No posts yet."
                        },
                        actionLabel = if (isOwnProfile && selectedTabIndex == 0) "Share your first photo" else null,
                        onAction = if (isOwnProfile && selectedTabIndex == 0) onCreatePostClick else null
                    )
                }
            } else {
                items(displayedPosts, key = { it.id }) { post ->
                    GridMediaTile(
                        post = post,
                        aspectRatio = 0.8f,
                        onClick = { onPostClick(post.id) }
                    )
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        CreateOrEditPlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            onConfirm = { title, desc ->
                showCreatePlaylistDialog = false
                onCreatePlaylist(title, desc)
            }
        )
    }

    editingPlaylist?.let { target ->
        CreateOrEditPlaylistDialog(
            initialTitle = target.title,
            initialDescription = target.description,
            isEditing = true,
            onDismiss = { editingPlaylist = null },
            onConfirm = { title, desc ->
                editingPlaylist = null
                onUpdatePlaylist(target.id, title, desc)
            }
        )
    }

    deletingPlaylist?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingPlaylist = null },
            title = { Text(stringResource(R.string.playlist_delete)) },
            text = { Text("Delete \"${target.title}\"? Your reels will stay on your profile.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = target.id
                        deletingPlaylist = null
                        onDeletePlaylist(id)
                    }
                ) {
                    Text(
                        stringResource(R.string.delete_post),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingPlaylist = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showAddHighlightDialog) {
        AlertDialog(
            onDismissRequest = { showAddHighlightDialog = false },
            title = { Text("New Story Highlight") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newHighlightTitle,
                        onValueChange = { if (it.length <= 24) newHighlightTitle = it },
                        label = { Text("Title") },
                        placeholder = { Text("Travel, Moments, Favs...") },
                        singleLine = true,
                        supportingText = { Text("${newHighlightTitle.length}/24") }
                    )
                    Text("Cover photo", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(MediaUtils.starterMediaKeys, key = { it.first }) { (key, _) ->
                            val selected = newHighlightMedia == key
                            TuraburaneImage(
                                mediaData = key,
                                contentDescription = "Highlight cover",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) BrandBlue
                                        else MaterialTheme.colorScheme.outlineVariant,
                                        shape = CircleShape
                                    )
                                    .clickable { newHighlightMedia = key }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val title = newHighlightTitle.trim()
                        if (title.isNotEmpty()) {
                            onAddHighlight(title, newHighlightMedia, title)
                            newHighlightTitle = ""
                            showAddHighlightDialog = false
                        }
                    },
                    enabled = newHighlightTitle.trim().isNotEmpty()
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddHighlightDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DiscoverPersonCard(
    user: UserProfile,
    isFollowing: Boolean,
    followsYou: Boolean,
    onClick: () -> Unit,
    onFollowClick: () -> Unit
) {
    val label = when {
        isFollowing -> stringResource(R.string.following)
        followsYou -> stringResource(R.string.follow_back)
        else -> stringResource(R.string.follow)
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .width(138.dp)
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            UserAvatar(
                avatarData = user.avatarData,
                username = user.username,
                size = 64.dp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = user.username,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (user.isVerified) {
                    Spacer(modifier = Modifier.width(3.dp))
                    com.example.ui.components.VerifiedBadge(size = 13.dp)
                }
            }
            Text(
                text = if (followsYou && !isFollowing) stringResource(R.string.follows_you)
                else user.displayName.ifBlank { "Suggested for you" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onFollowClick,
                shape = RoundedCornerShape(8.dp),
                colors = if (isFollowing) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onBackground,
                        contentColor = MaterialTheme.colorScheme.background
                    )
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ProfileStatItem(
    count: Long,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Text(
            text = MediaUtils.formatCount(count),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1
        )
    }
}
