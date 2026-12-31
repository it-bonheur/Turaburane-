package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.ui.draw.rotate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MainTab
import com.example.ui.theme.HeartRed

data class FloatingNavItem(
    val tab: MainTab,
    val labelRes: Int,
    val icon: ImageVector? = null,
    val selectedIcon: ImageVector? = null,
    val testTag: String,
    @DrawableRes val iconRes: Int? = null,
    @DrawableRes val selectedIconRes: Int? = null
)

/**
 * Latest YouTube-inspired docked edge-to-edge bottom navigation bar:
 * - Clean flat surface with subtle top hairline divider (adapts to Light & Dark themes)
 * - Outlined icons swap to filled icons when active, paired with crisp 10.sp labels below
 * - Centered tonal circular '+' Create button with no label beneath it
 * - Circular Profile avatar with active ring and unread badge dot on Chats
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FloatingBottomNavBar(
    items: List<FloatingNavItem>,
    activeTab: MainTab,
    avatarData: String,
    username: String,
    onSelectTab: (MainTab) -> Unit,
    onProfileLongPress: (() -> Unit)? = null,
    hasUnreadChats: Boolean = false,
    isRefreshingUpdates: Boolean = false,
    modifier: Modifier = Modifier
) {
    val barBackground = MaterialTheme.colorScheme.background
    val dividerColor = MaterialTheme.colorScheme.outlineVariant
    val activeContent = MaterialTheme.colorScheme.onBackground
    val inactiveContent = MaterialTheme.colorScheme.onSurfaceVariant
    val refreshTransition = rememberInfiniteTransition(label = "updates_refresh_spin")
    val refreshAngle by refreshTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "updates_refresh_angle"
    )

    Surface(
        color = barBackground,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = dividerColor
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val showLabels = maxWidth >= 420.dp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (showLabels) 58.dp else 52.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                items.forEach { item ->
                    val selected = activeTab == item.tab
                    val isCreate = item.tab == MainTab.CREATE
                    val tint by animateColorAsState(
                        targetValue = if (selected) activeContent else inactiveContent,
                        animationSpec = tween(durationMillis = 180),
                        label = "yt_nav_tint_${item.tab.name}"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.05f else 1.0f,
                        animationSpec = spring(
                            dampingRatio = 0.7f,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "yt_nav_scale_${item.tab.name}"
                    )
                    val interactionSource = remember { MutableInteractionSource() }
                    val isPressed by interactionSource.collectIsPressedAsState()
                    val createScale by animateFloatAsState(
                        targetValue = if (isPressed && isCreate) 0.9f else if (selected && isCreate) 1.06f else 1.0f,
                        animationSpec = spring(
                            dampingRatio = 0.65f,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "yt_create_scale"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .combinedClickable(
                                interactionSource = interactionSource,
                                indication = ripple(bounded = false, radius = 28.dp),
                                role = Role.Tab,
                                onClick = { onSelectTab(item.tab) },
                                onLongClick = if (item.tab == MainTab.PROFILE) onProfileLongPress else null
                            )
                            .testTag(item.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCreate) {
                            // Centered tonal circular '+' Create button with crisp ring & spring feedback
                            Box(
                                modifier = Modifier
                                    .scale(createScale)
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) activeContent
                                        else activeContent.copy(alpha = 0.1f)
                                    )
                                    .then(
                                        if (selected) Modifier
                                        else Modifier.border(
                                            width = 1.dp,
                                            color = dividerColor,
                                            shape = CircleShape
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(item.labelRes),
                                    tint = if (selected) barBackground else activeContent,
                                    modifier = Modifier.size(25.dp)
                                )
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            ) {
                                if (item.tab == MainTab.PROFILE) {
                                    Box(
                                        modifier = Modifier
                                            .scale(iconScale)
                                            .size(26.dp)
                                            .then(
                                                if (selected) {
                                                    Modifier.border(
                                                        width = 1.8.dp,
                                                        color = activeContent,
                                                        shape = CircleShape
                                                    )
                                                } else {
                                                    Modifier.border(
                                                        width = 1.dp,
                                                        color = inactiveContent.copy(alpha = 0.35f),
                                                        shape = CircleShape
                                                    )
                                                }
                                            )
                                            .padding(1.5.dp)
                                            .clip(CircleShape)
                                    ) {
                                        UserAvatar(
                                            avatarData = avatarData,
                                            username = username,
                                            size = 23.dp
                                        )
                                    }
                                } else {
                                    Box(contentAlignment = Alignment.Center) {
                                        val drawableRes = if (selected) item.selectedIconRes ?: item.iconRes else item.iconRes
                                        val vectorIcon = if (selected) item.selectedIcon ?: item.icon else item.icon
                                        if (item.tab == MainTab.HOME && isRefreshingUpdates) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = "Refreshing updates",
                                                tint = tint,
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .rotate(refreshAngle)
                                            )
                                        } else if (vectorIcon != null) {
                                            Icon(
                                                imageVector = vectorIcon,
                                                contentDescription = stringResource(item.labelRes),
                                                tint = tint,
                                                modifier = Modifier
                                                    .scale(iconScale)
                                                    .size(24.dp)
                                            )
                                        } else if (drawableRes != null) {
                                            Icon(
                                                painter = painterResource(id = drawableRes),
                                                contentDescription = stringResource(item.labelRes),
                                                tint = tint,
                                                modifier = Modifier
                                                    .scale(iconScale)
                                                    .size(23.dp)
                                            )
                                        }
                                        if (item.tab == MainTab.CHATS && hasUnreadChats && !selected) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .offset(x = 4.dp, y = (-2).dp)
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(HeartRed)
                                                    .border(1.2.dp, barBackground, CircleShape)
                                            )
                                        }
                                    }
                                }
                                if (showLabels) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = stringResource(item.labelRes),
                                        fontSize = 10.sp,
                                        lineHeight = 11.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = tint,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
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
}
