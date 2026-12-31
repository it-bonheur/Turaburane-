package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.NotificationItem
import com.example.notifications.TuraburaneNotifier
import com.example.ui.theme.HeartRed
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Real-time Instagram-style floating push notification banner shown at the top of the screen
 * whenever a new like, comment, share, follow, or message arrives while using the app.
 */
@Composable
fun InstagramNotificationBanner(
    notification: NotificationItem?,
    postThumbnailData: String?,
    onOpen: (NotificationItem) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var dragOffsetY by remember(notification?.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(notification?.id) {
        if (notification != null) {
            delay(4200L)
            onDismiss()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(
            visible = notification != null,
            enter = slideInVertically(
                initialOffsetY = { -it - 40 },
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(animationSpec = tween(180)),
            exit = slideOutVertically(
                targetOffsetY = { -it - 40 },
                animationSpec = tween(220)
            ) + fadeOut(animationSpec = tween(180))
        ) {
            val item = notification ?: return@AnimatedVisibility
            val actor = item.actorUsername.ifBlank { "Someone" }
            val body = TuraburaneNotifier.formatBodyText(item)

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xF7161618),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .offset { IntOffset(0, dragOffsetY.coerceAtMost(0f).roundToInt()) }
                    .shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(18.dp),
                        ambientColor = Color.Black.copy(alpha = 0.4f),
                        spotColor = Color.Black.copy(alpha = 0.5f)
                    )
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, Color(0x2AFFFFFF), RoundedCornerShape(18.dp))
                    .pointerInput(item.id) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, delta ->
                                dragOffsetY = (dragOffsetY + delta).coerceAtMost(0f)
                            },
                            onDragEnd = {
                                if (dragOffsetY < -48f) {
                                    onDismiss()
                                } else {
                                    dragOffsetY = 0f
                                }
                            },
                            onDragCancel = { dragOffsetY = 0f }
                        )
                    }
                    .clickable {
                        onOpen(item)
                        onDismiss()
                    }
                    .testTag("realtime_push_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(44.dp)) {
                        UserAvatar(
                            avatarData = item.actorAvatar,
                            username = actor,
                            size = 42.dp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(
                                    when (item.type) {
                                        "like", "story_like" -> HeartRed
                                        else -> Color.White
                                    }
                                )
                                .border(1.5.dp, Color(0xFF161618), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            when (item.type) {
                                "like", "story_like" -> Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(10.dp)
                                )
                                "follow" -> Icon(
                                    imageVector = Icons.Rounded.PersonAdd,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(10.dp)
                                )
                                "share" -> Icon(
                                    painter = painterResource(id = R.drawable.ic_share),
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(10.dp)
                                )
                                else -> Icon(
                                    painter = painterResource(id = R.drawable.ic_chat_nav),
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                                    append(actor)
                                }
                                append(" ")
                                withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = Color(0xFFE4E4E7))) {
                                    append(body)
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (item.type) {
                                "message" -> "Direct · now"
                                "story_reply" -> "Story reply · now"
                                "share" -> "Shared · now"
                                "follow" -> "Followers · now"
                                "comment" -> "Comment · now"
                                else -> "Turaburane · now"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA1A1AA),
                            maxLines = 1
                        )
                    }

                    if (!postThumbnailData.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        TuraburaneImage(
                            mediaData = postThumbnailData,
                            contentDescription = "Post preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("realtime_push_banner_dismiss")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss notification",
                            tint = Color(0xFFA1A1AA),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
