package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.POST_CATEGORIES
import com.example.data.Post
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.ExploreGridSkeleton
import com.example.ui.components.TuraburaneEmptyState
import com.example.ui.components.TuraburaneImage
import com.example.ui.components.UserAvatar

@Composable
fun ExploreScreen(
    currentUserId: String,
    profilesState: UiState<List<UserProfile>>,
    postsState: UiState<List<Post>>,
    followingIds: Set<String>,
    followerIds: Set<String> = emptySet(),
    onFollowToggle: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onPostClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    val allProfiles = (profilesState as? UiState.Success)?.data.orEmpty()
    val allPosts = (postsState as? UiState.Success)?.data.orEmpty()

    val trimmedQuery = query.trim().lowercase()
    val matchingUsers = remember(allProfiles, trimmedQuery, currentUserId) {
        if (trimmedQuery.isEmpty()) {
            allProfiles.filter { it.userId != currentUserId }.take(6)
        } else {
            allProfiles.filter {
                it.username.lowercase().contains(trimmedQuery) ||
                    it.displayName.lowercase().contains(trimmedQuery)
            }
        }
    }

    val filteredPosts = remember(allPosts, trimmedQuery, selectedCategory) {
        allPosts.filter { post ->
            val categoryMatch = selectedCategory == "All" ||
                post.category.equals(selectedCategory, ignoreCase = true)
            val queryMatch = trimmedQuery.isEmpty() ||
                post.caption.lowercase().contains(trimmedQuery) ||
                post.location.lowercase().contains(trimmedQuery) ||
                post.authorUsername.lowercase().contains(trimmedQuery) ||
                post.category.lowercase().contains(trimmedQuery)
            categoryMatch && queryMatch
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = {
                Text(
                    stringResource(R.string.search_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search"
                        )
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
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("explore_search_input")
        )

        if (trimmedQuery.isNotEmpty() && matchingUsers.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
                contentPadding = PaddingValues(horizontal = 14.dp)
            ) {
                item {
                    Text(
                        text = "Accounts",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
                items(matchingUsers, key = { it.userId }) { user ->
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
        } else {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(POST_CATEGORIES) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }

            if (trimmedQuery.isEmpty() && matchingUsers.isNotEmpty()) {
                Column(modifier = Modifier.padding(bottom = 8.dp)) {
                    Text(
                        text = "People to discover",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(matchingUsers, key = { it.userId }) { user ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { onUserClick(user.userId) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    avatarData = user.avatarData,
                                    username = user.username,
                                    size = 34.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = user.username,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1
                                        )
                                        if (user.isVerified) {
                                            Spacer(modifier = Modifier.width(4.dp))
                                            com.example.ui.components.VerifiedBadge(size = 13.dp)
                                        }
                                    }
                                    val isUserFollowing = followingIds.contains(user.userId)
                                    val userFollowsMe = followerIds.contains(user.userId)
                                    Text(
                                        text = when {
                                            isUserFollowing -> "Following"
                                            userFollowsMe -> "Follows you"
                                            else -> "Tap to view"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (postsState is UiState.Loading) {
            ExploreGridSkeleton()
        } else if (filteredPosts.isEmpty()) {
            TuraburaneEmptyState(
                icon = Icons.Rounded.Explore,
                title = "Nothing to explore yet",
                body = if (trimmedQuery.isNotEmpty()) "No posts matched \"$query\"."
                else "Posts and reels shared on Turaburane will appear here."
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 1.dp, end = 1.dp, top = 1.dp, bottom = 104.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(filteredPosts, key = { it.id }) { post ->
                    GridMediaTile(
                        post = post,
                        onClick = { onPostClick(post.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun GridMediaTile(
    post: Post,
    onClick: () -> Unit,
    aspectRatio: Float = 1f
) {
    Box(
        modifier = Modifier
            .aspectRatio(aspectRatio)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onClick() }
    ) {
        TuraburaneImage(
            mediaData = post.mediaData,
            contentDescription = post.caption.ifBlank { "Post tile" },
            filterName = post.filterName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        val badgeIcon = when {
            post.mediaType == "reel" -> Icons.Rounded.PlayArrow
            post.mediaType == "video" -> Icons.Rounded.Videocam
            post.extraMedia.isNotEmpty() || post.mediaType == "carousel" -> Icons.Rounded.Collections
            else -> null
        }
        if (badgeIcon != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = post.mediaType,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun UserDiscoveryRow(
    user: UserProfile,
    isSelf: Boolean,
    isFollowing: Boolean,
    followsYou: Boolean = false,
    onClick: () -> Unit,
    onFollowClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatar(
            avatarData = user.avatarData,
            username = user.username,
            size = 44.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = user.username,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (user.isVerified) {
                    Spacer(modifier = Modifier.width(4.dp))
                    com.example.ui.components.VerifiedBadge(size = 14.dp)
                }
            }
            Text(
                text = if (followsYou && !isFollowing && !isSelf) "Follows you" else user.displayName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!isSelf) {
            val label = when {
                isFollowing -> "Following"
                followsYou -> "Follow back"
                else -> "Follow"
            }
            Button(
                onClick = onFollowClick,
                shape = RoundedCornerShape(8.dp),
                colors = if (isFollowing) ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) else ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.background
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                modifier = Modifier.height(36.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
