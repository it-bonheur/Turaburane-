package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwitchAccount
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MainTab
import com.example.data.UserProfile
import com.example.ui.theme.HeartRed
import com.example.ui.theme.VerifiedBlue

/**
 * Full Turaburane sidebar drawer menu containing all app navigation menus
 * EXCEPT the Home upper filter chips (Home, Story, Live, Followings).
 * Uses the signed-in user's actual profile picture in both the header and Profile row.
 */
@Composable
fun AppSidebarDrawerContent(
    currentProfile: UserProfile,
    activeTab: MainTab,
    unreadChatsCount: Int,
    hasUnreadNotifications: Boolean,
    onSelectUpdates: () -> Unit,
    onSelectExplore: () -> Unit,
    onSelectReels: () -> Unit,
    onSelectCreatePost: () -> Unit,
    onSelectCreateStory: () -> Unit,
    onSelectCreateReel: () -> Unit,
    onSelectChats: () -> Unit,
    onSelectGroups: () -> Unit,
    onSelectActivity: () -> Unit,
    onSelectSaved: () -> Unit,
    onSelectVerified: () -> Unit,
    onSelectEditProfile: () -> Unit = {},
    onSelectProfile: () -> Unit,
    onSelectSettings: () -> Unit,
    onSwitchAccount: () -> Unit,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    ModalDrawerSheet(
        modifier = modifier
            .width(304.dp)
            .fillMaxHeight(),
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp)
        ) {
            // Drawer Header with User's Actual Profile Picture
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onSelectProfile)
                    .padding(horizontal = 20.dp, vertical = 18.dp)
                    .testTag("drawer_header_profile"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    avatarData = currentProfile.avatarData,
                    username = currentProfile.username,
                    size = 52.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = currentProfile.displayName.ifBlank { currentProfile.username.ifBlank { "Member" } },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (currentProfile.isVerified) {
                            Spacer(modifier = Modifier.width(5.dp))
                            VerifiedBadge(size = 16.dp)
                        }
                    }
                    Text(
                        text = "@${currentProfile.username.ifBlank { "member" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(8.dp))

            // Primary Navigation (no upper filter chips: Home, Story, Live, Followings)
            SidebarItem(
                label = stringResource(R.string.nav_home),
                selected = activeTab == MainTab.HOME,
                iconRes = R.drawable.ic_home_nav,
                testTag = "drawer_nav_updates",
                onClick = onSelectUpdates
            )
            SidebarItem(
                label = stringResource(R.string.nav_explore),
                selected = activeTab == MainTab.EXPLORE,
                icon = Icons.Outlined.Explore,
                testTag = "drawer_nav_explore",
                onClick = onSelectExplore
            )
            SidebarItem(
                label = stringResource(R.string.nav_reels),
                selected = false,
                iconRes = R.drawable.ic_reels,
                testTag = "drawer_nav_reels",
                onClick = onSelectReels
            )
            SidebarItem(
                label = stringResource(R.string.nav_chats),
                selected = activeTab == MainTab.CHATS,
                iconRes = R.drawable.ic_chat_nav,
                showDot = unreadChatsCount > 0,
                testTag = "drawer_nav_chats",
                onClick = onSelectChats
            )
            SidebarItem(
                label = stringResource(R.string.nav_groups),
                selected = false,
                icon = Icons.Outlined.Groups,
                testTag = "drawer_nav_groups",
                onClick = onSelectGroups
            )
            SidebarItem(
                label = stringResource(R.string.nav_activity),
                selected = false,
                icon = Icons.Outlined.Notifications,
                showDot = hasUnreadNotifications,
                testTag = "drawer_nav_activity",
                onClick = onSelectActivity
            )
            SidebarItem(
                label = stringResource(R.string.nav_saved),
                selected = false,
                icon = Icons.Outlined.BookmarkBorder,
                testTag = "drawer_nav_saved",
                onClick = onSelectSaved
            )

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                thickness = 0.5.dp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))

            // Create Actions
            SidebarItem(
                label = stringResource(R.string.nav_create_post),
                selected = false,
                icon = Icons.Outlined.AddBox,
                testTag = "drawer_create_post",
                onClick = onSelectCreatePost
            )
            SidebarItem(
                label = stringResource(R.string.nav_create_story),
                selected = false,
                icon = Icons.Outlined.AddCircleOutline,
                testTag = "drawer_create_story",
                onClick = onSelectCreateStory
            )
            SidebarItem(
                label = stringResource(R.string.nav_create_reel),
                selected = false,
                icon = Icons.Outlined.VideoLibrary,
                testTag = "drawer_create_reel",
                onClick = onSelectCreateReel
            )

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                thickness = 0.5.dp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))

            // Profile (uses user's actual profile picture as the icon)
            NavigationDrawerItem(
                label = {
                    Text(
                        text = stringResource(R.string.nav_profile),
                        fontWeight = if (activeTab == MainTab.PROFILE) FontWeight.SemiBold else FontWeight.Normal
                    )
                },
                selected = activeTab == MainTab.PROFILE,
                onClick = onSelectProfile,
                icon = {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .then(
                                if (activeTab == MainTab.PROFILE) {
                                    Modifier.border(1.8.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                } else Modifier
                            )
                            .padding(if (activeTab == MainTab.PROFILE) 1.5.dp else 0.dp)
                            .clip(CircleShape)
                    ) {
                        UserAvatar(
                            avatarData = currentProfile.avatarData,
                            username = currentProfile.username,
                            size = 24.dp
                        )
                    }
                },
                modifier = Modifier
                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                    .testTag("drawer_nav_profile")
            )
            // Free Verified Badge row with custom blue badge icon + Free/Active pill
            NavigationDrawerItem(
                label = { Text(stringResource(R.string.badge_sub_title)) },
                selected = false,
                onClick = onSelectVerified,
                icon = { VerifiedBadge(size = 22.dp) },
                badge = {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = VerifiedBlue.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (currentProfile.isVerified) stringResource(R.string.badge_sub_active_tag)
                            else stringResource(R.string.badge_sub_price_from),
                            style = MaterialTheme.typography.labelSmall,
                            color = VerifiedBlue,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                },
                modifier = Modifier
                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                    .testTag("drawer_nav_verified")
            )
            SidebarItem(
                label = stringResource(R.string.nav_settings),
                selected = false,
                icon = Icons.Outlined.Settings,
                testTag = "drawer_nav_settings",
                onClick = onSelectSettings
            )
            SidebarItem(
                label = stringResource(R.string.nav_switch_account),
                selected = false,
                icon = Icons.Outlined.SwitchAccount,
                testTag = "drawer_switch_account",
                onClick = onSwitchAccount
            )
            SidebarItem(
                label = stringResource(R.string.nav_toggle_theme),
                selected = false,
                icon = Icons.Outlined.DarkMode,
                testTag = "drawer_toggle_theme",
                onClick = onToggleTheme
            )
        }
    }
}

@Composable
private fun SidebarItem(
    label: String,
    selected: Boolean,
    icon: ImageVector? = null,
    iconRes: Int? = null,
    showDot: Boolean = false,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    testTag: String,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        label = {
            Text(
                text = label,
                color = tint,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        selected = selected,
        onClick = onClick,
        icon = {
            Box {
                when {
                    icon != null -> Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    iconRes != null -> Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                }
                if (showDot && !selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(HeartRed)
                    )
                }
            }
        },
        modifier = Modifier
            .padding(NavigationDrawerItemDefaults.ItemPadding)
            .testTag(testTag)
    )
}
