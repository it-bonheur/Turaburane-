package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val website: String = "",
    val avatarData: String = "",
    val postsCount: Long = 0L,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val visibility: String = "public",
    @get:PropertyName("isVerified")
    val isVerified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorAvatar: String = "",
    val mediaData: String = "", // Photo data OR video poster thumbnail
    val mediaType: String = "photo", // "photo", "video", "reel", or "carousel"
    val videoData: String = "", // Optional base64 MP4 for short clips (<= 700 KB)
    val localVideoUri: String = "", // Optional app-private local MP4 path for larger videos
    val videoDurationMs: Long = 0L,
    val extraMedia: List<String> = emptyList(), // Extra slides for carousel posts (up to 4)
    val caption: String = "",
    val location: String = "",
    val category: String = "Life",
    val audioTrack: String = "",
    val filterName: String = "Original",
    val musicVideoId: String = "",
    val musicTitle: String = "",
    val musicArtist: String = "",
    val musicThumbnail: String = "",
    val musicStartSec: Int = 0,
    val musicClipSec: Int = 30,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val reupsCount: Long = 0L,
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasPlayableVideo(): Boolean = videoData.isNotBlank() || localVideoUri.isNotBlank()
    fun hasMusic(): Boolean = musicVideoId.isNotBlank()
    fun musicSelection(): YouTubeTrackSelection? = if (musicVideoId.isNotBlank()) {
        YouTubeTrackSelection(
            videoId = musicVideoId,
            title = musicTitle,
            artist = musicArtist,
            thumbnailUrl = musicThumbnail,
            startSec = musicStartSec.coerceAtLeast(0),
            clipSec = musicClipSec.coerceIn(5, 90)
        )
    } else null
    fun allSlides(): List<String> = buildList {
        if (mediaData.isNotBlank()) add(mediaData)
        addAll(extraMedia.filter { it.isNotBlank() })
    }
}

@Keep
@IgnoreExtraProperties
data class Comment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorAvatar: String = "",
    val text: String = "",
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorAvatar: String = "",
    val mediaData: String = "",
    val mediaType: String = "photo", // "photo" or "video"
    val videoData: String = "",
    val localVideoUri: String = "",
    val videoDurationMs: Long = 0L,
    val caption: String = "",
    val filterName: String = "Original",
    val musicVideoId: String = "",
    val musicTitle: String = "",
    val musicArtist: String = "",
    val musicThumbnail: String = "",
    val musicStartSec: Int = 0,
    val musicClipSec: Int = 30,
    val visibility: String = "public",
    val expiresAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun hasPlayableVideo(): Boolean = videoData.isNotBlank() || localVideoUri.isNotBlank()
    fun hasMusic(): Boolean = musicVideoId.isNotBlank()
    fun musicSelection(): YouTubeTrackSelection? = if (musicVideoId.isNotBlank()) {
        YouTubeTrackSelection(
            videoId = musicVideoId,
            title = musicTitle,
            artist = musicArtist,
            thumbnailUrl = musicThumbnail,
            startSec = musicStartSec.coerceAtLeast(0),
            clipSec = musicClipSec.coerceIn(5, 90)
        )
    } else null
}

@Keep
@IgnoreExtraProperties
data class UserNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val avatarData: String = "",
    val text: String = "",
    val visibility: String = "public",
    val expiresAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryHighlight(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val coverMediaData: String = "",
    val storyMediaData: String = "",
    val storyCaption: String = "",
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowEdge(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val targetUserId: String = "",
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedPost(
    @DocumentId val id: String = "",
    val userId: String = "",
    val postId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReupEdge(
    @DocumentId val id: String = "",
    val postId: String = "",
    val userId: String = "",
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReelPlaylist(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val reelIds: List<String> = emptyList(),
    val coverMediaData: String = "",
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchedHistoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val postId: String = "",
    val mediaType: String = "reel",
    val watchedAtMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LikedPostEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val postId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserCommentEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val postId: String = "",
    val commentId: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActiveSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val deviceName: String = "",
    val osVersion: String = "",
    val lastActiveAtMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorUsername: String = "",
    val actorAvatar: String = "",
    val type: String = "like", // "like", "comment", "follow", "story_reply", "story_like"
    val postId: String = "",
    val message: String = "",
    val seen: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val userAId: String = "",
    val userAName: String = "",
    val userAAvatar: String = "",
    val userBId: String = "",
    val userBName: String = "",
    val userBAvatar: String = "",
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    val userATypingAtMs: Long = 0L,
    val userBTypingAtMs: Long = 0L,
    val userASeenAtMs: Long = 0L,
    val userBSeenAtMs: Long = 0L,
    val conversationType: String = "dm", // "dm", "self", "group"
    val groupName: String = "",
    val groupAvatar: String = "",
    val createdBy: String = "",
    val adminIds: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val memberAvatars: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isGroupChat(): Boolean = conversationType == "group"

    fun isSelfChat(currentUserId: String): Boolean =
        conversationType == "self" || (participantIds.size == 1 && participantIds.firstOrNull() == currentUserId)

    fun otherUserId(currentUserId: String): String = when {
        isGroupChat() -> id
        isSelfChat(currentUserId) -> currentUserId
        userAId == currentUserId -> userBId
        else -> userAId
    }

    fun otherUserName(currentUserId: String): String = when {
        isGroupChat() -> groupName.ifBlank {
            val others = memberNames.filterKeys { it != currentUserId }.values.filter { it.isNotBlank() }
            if (others.isNotEmpty()) others.take(3).joinToString(", ") else "Group chat"
        }
        isSelfChat(currentUserId) -> if (userAName.isNotBlank()) userAName else "You"
        userAId == currentUserId -> userBName
        else -> userAName
    }

    fun otherUserAvatar(currentUserId: String): String = when {
        isGroupChat() -> groupAvatar.ifBlank {
            memberAvatars.filterKeys { it != currentUserId }.values.firstOrNull { it.isNotBlank() }.orEmpty()
        }
        isSelfChat(currentUserId) -> userAAvatar
        userAId == currentUserId -> userBAvatar
        else -> userAAvatar
    }

    fun isOtherTyping(currentUserId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (isGroupChat() || isSelfChat(currentUserId)) return false
        val ts = if (userAId == currentUserId) userBTypingAtMs else userATypingAtMs
        return ts > 0L && (nowMs - ts) in 0L..6500L
    }

    fun otherSeenAtMs(currentUserId: String): Long {
        if (isGroupChat() || isSelfChat(currentUserId)) return 0L
        return if (userAId == currentUserId) userBSeenAtMs else userASeenAtMs
    }

    fun mySeenAtMs(currentUserId: String): Long {
        if (isGroupChat()) return 0L
        return if (userAId == currentUserId) userASeenAtMs else userBSeenAtMs
    }

    fun isUnreadFor(currentUserId: String): Boolean {
        if (isSelfChat(currentUserId)) return false
        if (lastMessageSenderId.isBlank() || lastMessageSenderId == currentUserId) return false
        if (isGroupChat()) return false
        val lastMs = updatedAt?.toDate()?.time ?: return true
        return mySeenAtMs(currentUserId) < lastMs
    }

    fun isLastMessageSeenByOther(currentUserId: String): Boolean {
        if (isGroupChat() || isSelfChat(currentUserId)) return false
        if (lastMessageSenderId != currentUserId) return false
        val otherSeen = otherSeenAtMs(currentUserId)
        if (otherSeen <= 0L) return false
        val lastMs = updatedAt?.toDate()?.time ?: 0L
        return otherSeen >= lastMs
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val participantIds: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
    val senderAvatar: String = "",
    val text: String = "",
    val sharedPostId: String = "",
    val attachmentType: String = "", // "", "image", "video", "document", "audio"
    val attachmentData: String = "",
    val attachmentName: String = "",
    val attachmentMime: String = "",
    val attachmentSizeBytes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun hasAttachment(): Boolean = attachmentType.isNotBlank() && attachmentData.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class MurabureGroup(
    @DocumentId val id: String = "",
    val groupName: String = "",
    val description: String = "",
    val referralCode: String = "",
    val passwordProtected: Boolean = false,
    val passwordSalt: String = "",
    val passwordHash: String = "",
    val creatorId: String = "",
    val memberIds: List<String> = emptyList(),
    val memberAliases: Map<String, String> = emptyMap(),
    val memberColors: Map<String, Long> = emptyMap(),
    val lastMessageText: String = "",
    val lastMessageAlias: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun myAlias(uid: String): String = memberAliases[uid].orEmpty().ifBlank { "Anonymous" }
    fun myColor(uid: String): Long = memberColors[uid] ?: 0xFF6366F1L
}

@Keep
@IgnoreExtraProperties
data class MurabureMessage(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val memberIds: List<String> = emptyList(),
    val senderId: String = "",
    val senderAlias: String = "Anonymous",
    val senderColor: Long = 0xFF6366F1L,
    val text: String = "",
    val attachmentType: String = "",
    val attachmentData: String = "",
    val attachmentName: String = "",
    val attachmentMime: String = "",
    val attachmentSizeBytes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun hasAttachment(): Boolean = attachmentType.isNotBlank() && attachmentData.isNotBlank()
    fun toChatMessage(): ChatMessage = ChatMessage(
        id = id,
        conversationId = groupId,
        participantIds = memberIds,
        senderId = senderId,
        senderName = senderAlias,
        senderAvatar = "",
        text = text,
        sharedPostId = "",
        attachmentType = attachmentType,
        attachmentData = attachmentData,
        attachmentName = attachmentName,
        attachmentMime = attachmentMime,
        attachmentSizeBytes = attachmentSizeBytes,
        createdAt = createdAt
    )
}

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val callId: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerAvatar: String = "",
    val calleeId: String = "",
    val calleeName: String = "",
    val calleeAvatar: String = "",
    val participantIds: List<String> = emptyList(),
    val type: String = "audio", // "audio" or "video"
    val status: String = "ringing", // "ringing", "accepted", "declined", "ended", "missed"
    val answeredAtEpochMs: Long = 0L,
    val endedAtEpochMs: Long = 0L,
    val offerSdp: String = "",
    val offerType: String = "",
    val answerSdp: String = "",
    val answerType: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isVideo(): Boolean = type == "video"
    fun isCaller(uid: String): Boolean = callerId == uid
    fun peerUserId(uid: String): String = if (callerId == uid) calleeId else callerId
    fun peerName(uid: String): String = if (callerId == uid) calleeName else callerName
    fun peerAvatar(uid: String): String = if (callerId == uid) calleeAvatar else callerAvatar
}

@Keep
@IgnoreExtraProperties
data class IceCandidateDoc(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val senderId: String = "",
    val candidate: String = "",
    val sdpMid: String = "",
    val sdpMLineIndex: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class MainTab(val route: String) {
    HOME("home"),
    EXPLORE("explore"),
    CREATE("create"),
    CHATS("chats"),
    PROFILE("profile")
}

sealed interface OverlayScreen {
    data object None : OverlayScreen
    data class Reels(
        val initialReelId: String = "",
        val playlistReelIds: List<String> = emptyList(),
        val playlistTitle: String = ""
    ) : OverlayScreen
    data object Notifications : OverlayScreen
    data object Messages : OverlayScreen
    data class Chat(val otherUserId: String, val otherUsername: String, val otherAvatar: String) : OverlayScreen
    data class GroupChat(val conversationId: String) : OverlayScreen
    data object MurabureHub : OverlayScreen
    data class MurabureChat(val groupId: String) : OverlayScreen
    data class UserProfileDetail(val userId: String) : OverlayScreen
    data class PostDetail(val postId: String) : OverlayScreen
    data class StoryViewer(val authorId: String) : OverlayScreen
    data class HighlightViewer(val highlight: StoryHighlight) : OverlayScreen
    data object EditProfile : OverlayScreen
    data class EditPost(val postId: String) : OverlayScreen
    data class FollowList(val userId: String, val showFollowers: Boolean) : OverlayScreen
    data object Settings : OverlayScreen
    data object ManageAccount : OverlayScreen
    data object PasswordAndSecurity : OverlayScreen
    data class YourActivity(val initialTab: Int = 0) : OverlayScreen
    data class PlaylistDetail(val ownerUserId: String, val playlistId: String) : OverlayScreen
    data object SavedPosts : OverlayScreen
    data object BadgeSubscription : OverlayScreen
}

enum class BadgePlan(
    val id: String,
    val title: String,
    val priceFrw: Int,
    val badgeLabel: String
) {
    FREE(
        id = "free_verified",
        title = "Verified",
        priceFrw = 0,
        badgeLabel = "Free"
    ),
    STANDARD(
        id = "standard_500",
        title = "Standard",
        priceFrw = 500,
        badgeLabel = "Verified"
    ),
    CREATOR_PLUS(
        id = "creator_1500",
        title = "Creator Plus",
        priceFrw = 1500,
        badgeLabel = "Popular"
    );

    companion object {
        fun fromId(id: String): BadgePlan =
            entries.firstOrNull { it.id == id } ?: FREE
    }
}

@Keep
@IgnoreExtraProperties
data class BadgeSubscription(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val planId: String = BadgePlan.FREE.id,
    val planName: String = BadgePlan.FREE.title,
    val amountFrw: Long = 0L,
    val momoPhone: String = "",
    val transactionRef: String = "",
    val paymentMethod: String = "FREE",
    val status: String = "active", // "active", "pending_verification", "rejected", "cancelled"
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class PhotoFilter(val label: String) {
    ORIGINAL("Original"),
    WARM("Golden"),
    COOL("Arctic"),
    NOIR("Noir"),
    VINTAGE("Vintage"),
    FADE("Fade")
}

val POST_CATEGORIES = listOf("All", "Photography", "Travel", "Food", "Art", "Life")
val CREATE_CATEGORIES = listOf("Photography", "Travel", "Food", "Art", "Life")
