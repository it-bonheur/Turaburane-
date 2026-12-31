package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TuraburaneRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun <T> Flow<T>.logFirestoreErrors(
        operationType: OperationType,
        path: String,
        expectedUid: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // --- ONBOARDING / SELF-HEALING PROFILE ---

    private suspend fun ensureProfileDocExists(
        uid: String,
        fallbackDisplayName: String = "",
        fallbackEmail: String = "",
        fallbackAvatar: String = ""
    ) {
        val profileRef = db.collection("userProfiles").document(uid)
        val snap = profileRef.get().await()
        if (snap.exists()) return

        val authUser = auth.currentUser
        val safeDisplay = fallbackDisplayName
            .ifBlank { authUser?.displayName.orEmpty() }
            .ifBlank { "Turaburane Member" }
            .take(60)
        val safeEmail = fallbackEmail.ifBlank { authUser?.email.orEmpty() }
        val safeUsername = MediaUtils.sanitizeUsername(safeDisplay, safeEmail).take(30)
        val safeAvatar = fallbackAvatar
            .ifBlank { authUser?.photoUrl?.toString().orEmpty() }
            .take(250_000)

        profileRef.set(
            mapOf(
                "userId" to uid,
                "username" to safeUsername,
                "displayName" to safeDisplay,
                "bio" to "",
                "website" to "",
                "avatarData" to safeAvatar,
                "postsCount" to 0L,
                "followersCount" to 0L,
                "followingCount" to 0L,
                "visibility" to "public",
                "isVerified" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    private fun DocumentSnapshot.toUserProfile(): UserProfile? {
        val parsed = toObject(
            UserProfile::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        ) ?: return null
        val verified = getBoolean("isVerified") ?: getBoolean("verified") ?: parsed.isVerified
        return if (parsed.isVerified == verified) parsed else parsed.copy(isVerified = verified)
    }

    suspend fun ensureUserInitialized(
        uid: String,
        email: String,
        displayName: String,
        photoUrl: String
    ): Result<UserProfile> {
        val profilePath = "userProfiles/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Signed-in account mismatch." }

            val privateRef = db.collection("users").document(uid)
            val privateSnap = privateRef.get().await()
            if (!privateSnap.exists()) {
                privateRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to email.take(200),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            ensureProfileDocExists(
                uid = uid,
                fallbackDisplayName = displayName,
                fallbackEmail = email,
                fallbackAvatar = photoUrl
            )

            val profileSnap = db.collection("userProfiles").document(uid).get().await()
            val profile = profileSnap.toUserProfile() ?: UserProfile(
                id = uid,
                userId = uid,
                username = MediaUtils.sanitizeUsername(displayName, email),
                displayName = displayName.ifBlank { "Turaburane Member" }.take(60),
                avatarData = photoUrl.take(250_000),
                visibility = "public"
            )
            syncUsernameLookup(
                uid = uid,
                username = profile.username,
                email = auth.currentUser?.email.orEmpty().ifBlank { email }
            )
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }

    suspend fun syncUsernameLookup(
        uid: String,
        username: String,
        email: String,
        oldUsername: String = ""
    ) {
        val cleanEmail = email.trim().lowercase().take(200)
        val cleanHandle = username.trim().removePrefix("@").lowercase().replace(Regex("[^a-z0-9._]"), "")
        if (cleanEmail.length < 3 || cleanHandle.length !in 2..30) return
        val path = "usernames/$cleanHandle"
        try {
            val docRef = db.collection("usernames").document(cleanHandle)
            val existing = try {
                docRef.get(com.google.firebase.firestore.Source.SERVER).await()
            } catch (_: FirebaseFirestoreException) {
                docRef.get().await()
            }
            if (existing.exists()) {
                val ownerUid = existing.getString("userId").orEmpty()
                if (ownerUid != uid) {
                    android.util.Log.w("TuraburaneRepo", "Handle '$cleanHandle' already mapped to another user")
                    return
                }
                val existingEmail = existing.getString("email").orEmpty().trim().lowercase()
                val existingHandle = existing.getString("username").orEmpty()
                if (existingEmail == cleanEmail && existingHandle == cleanHandle && oldUsername.isBlank()) {
                    return
                }
            }
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "username" to cleanHandle,
                    "email" to cleanEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val cleanOld = oldUsername.trim().removePrefix("@").lowercase().replace(Regex("[^a-z0-9._]"), "")
            if (cleanOld.length in 2..30 && cleanOld != cleanHandle) {
                val oldRef = db.collection("usernames").document(cleanOld)
                val oldSnap = oldRef.get().await()
                if (oldSnap.exists() && oldSnap.getString("userId") == uid) {
                    oldRef.delete().await()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("TuraburaneRepo", "Username lookup sync failed for '$cleanHandle'", e)
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    // --- REALTIME STREAMS ---

    fun observeProfiles(currentUserId: String): Flow<List<UserProfile>> = flow {
        emitAll(
            db.collection("userProfiles")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.documents
                        .mapNotNull { it.toUserProfile() }
                        .sortedBy { it.username.lowercase() }
                }
                .logFirestoreErrors(OperationType.LIST, "userProfiles", currentUserId)
        )
    }

    fun observePosts(currentUserId: String): Flow<List<Post>> = flow {
        emitAll(
            db.collection("posts")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        Post::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "posts", currentUserId)
        )
    }

    fun observeStories(currentUserId: String): Flow<List<Story>> = flow {
        emitAll(
            db.collection("stories")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    val now = System.currentTimeMillis()
                    snap.toObjects(
                        Story::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .filter { it.expiresAtEpochMs == 0L || it.expiresAtEpochMs > now }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "stories", currentUserId)
        )
    }

    fun observeNotes(currentUserId: String): Flow<List<UserNote>> = flow {
        emitAll(
            db.collection("notes")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    val now = System.currentTimeMillis()
                    snap.toObjects(
                        UserNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .filter { it.expiresAtEpochMs == 0L || it.expiresAtEpochMs > now }
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "notes", currentUserId)
        )
    }

    fun observeHighlights(userId: String, currentUserId: String): Flow<List<StoryHighlight>> = flow {
        val path = "userProfiles/$userId/highlights"
        emitAll(
            db.collection("userProfiles").document(userId)
                .collection("highlights")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        StoryHighlight::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, path, currentUserId)
        )
    }

    fun observeFollowingIds(userId: String): Flow<Set<String>> = flow {
        val path = "userProfiles/$userId/following"
        emitAll(
            db.collection("userProfiles").document(userId)
                .collection("following")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    fun observeFollowerIds(targetUserId: String, currentUserId: String): Flow<Set<String>> = flow {
        val path = "userProfiles/$targetUserId/followers"
        emitAll(
            db.collection("userProfiles").document(targetUserId)
                .collection("followers")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(OperationType.LIST, path, currentUserId)
        )
    }

    fun observeSavedPostIds(userId: String): Flow<Set<String>> = flow {
        val path = "userProfiles/$userId/savedPosts"
        emitAll(
            db.collection("userProfiles").document(userId)
                .collection("savedPosts")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    fun observeNotifications(userId: String): Flow<List<NotificationItem>> = flow {
        val path = "userProfiles/$userId/notifications"
        emitAll(
            db.collection("userProfiles").document(userId)
                .collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        NotificationItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participantIds", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        Conversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "conversations", userId)
        )
    }

    fun observeMessages(
        conversationId: String,
        currentUserId: String,
        isGroup: Boolean = false
    ): Flow<List<ChatMessage>> = flow {
        val path = "conversations/$conversationId/messages"
        val col = db.collection("conversations").document(conversationId).collection("messages")
        val query = if (isGroup) col else col.whereArrayContains("participantIds", currentUserId)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, path, currentUserId)
        )
    }

    fun observeMurabureGroups(userId: String): Flow<List<MurabureGroup>> = flow {
        emitAll(
            db.collection("murabureGroups")
                .whereArrayContains("memberIds", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        MurabureGroup::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "murabureGroups", userId)
        )
    }

    fun observeMurabureMessages(groupId: String, currentUserId: String): Flow<List<MurabureMessage>> = flow {
        val path = "murabureGroups/$groupId/messages"
        emitAll(
            db.collection("murabureGroups").document(groupId)
                .collection("messages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        MurabureMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, path, currentUserId)
        )
    }

    fun observeUserCalls(currentUserId: String): Flow<List<CallSession>> = flow {
        emitAll(
            db.collection("calls")
                .whereArrayContains("participantIds", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CallSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "calls", currentUserId)
        )
    }

    fun observeComments(postId: String, currentUserId: String): Flow<List<Comment>> = flow {
        val path = "posts/$postId/comments"
        emitAll(
            db.collection("posts").document(postId)
                .collection("comments")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        Comment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, path, currentUserId)
        )
    }

    suspend fun fetchLikedPostIds(postIds: List<String>, uid: String): Set<String> {
        val liked = mutableSetOf<String>()
        for (postId in postIds.take(40)) {
            try {
                val doc = db.collection("posts").document(postId)
                    .collection("likes").document(uid).get().await()
                if (doc.exists()) liked.add(postId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Skip individual lookup failures
            }
        }
        return liked
    }

    // --- MUTATIONS ---

    suspend fun updateProfile(
        username: String,
        displayName: String,
        bio: String,
        website: String,
        avatarData: String
    ): Result<Unit> {
        var path = "userProfiles"
        return try {
            val uid = requireUserId()
            val cleanUsername = username.trim().lowercase().replace(Regex("[^a-z0-9._]"), "")
            require(cleanUsername.length in 2..30) { "Username must be 2 to 30 characters (letters, numbers, . or _)." }
            val cleanDisplay = displayName.trim()
            require(cleanDisplay.length in 1..60) { "Display name is required (max 60 chars)." }
            val cleanBio = bio.trim()
            require(cleanBio.length <= 180) { "Bio must be 180 characters or fewer." }
            val cleanWebsite = website.trim()
            require(cleanWebsite.length <= 120) { "Website must be 120 characters or fewer." }
            require(avatarData.length <= 250_000) { "Avatar image is too large." }

            path = "userProfiles/$uid"
            val profileRef = db.collection("userProfiles").document(uid)
            val snap = profileRef.get().await()
            val oldUsername = snap.getString("username").orEmpty()
            val lookupRef = db.collection("usernames").document(cleanUsername)
            val existingLookup = try {
                lookupRef.get().await()
            } catch (_: Exception) {
                null
            }
            if (existingLookup != null && existingLookup.exists() && existingLookup.getString("userId") != uid) {
                throw IllegalArgumentException("That username is already taken.")
            }
            if (!snap.exists()) {
                profileRef.set(
                    mapOf(
                        "userId" to uid,
                        "username" to cleanUsername,
                        "displayName" to cleanDisplay,
                        "bio" to cleanBio,
                        "website" to cleanWebsite,
                        "avatarData" to avatarData,
                        "postsCount" to 0L,
                        "followersCount" to 0L,
                        "followingCount" to 0L,
                        "visibility" to "public",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                profileRef.update(
                    mapOf(
                        "username" to cleanUsername,
                        "displayName" to cleanDisplay,
                        "bio" to cleanBio,
                        "website" to cleanWebsite,
                        "avatarData" to avatarData,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            syncUsernameLookup(
                uid = uid,
                username = cleanUsername,
                email = auth.currentUser?.email.orEmpty(),
                oldUsername = oldUsername
            )

            // Sync author handle & avatar on user's existing public posts (best effort)
            try {
                val ownPosts = db.collection("posts")
                    .whereEqualTo("visibility", "public")
                    .get().await()
                    .documents.filter { it.getString("authorId") == uid }
                if (ownPosts.isNotEmpty()) {
                    val syncBatch = db.batch()
                    ownPosts.take(25).forEach { doc ->
                        syncBatch.update(
                            doc.reference,
                            mapOf(
                                "authorUsername" to cleanUsername,
                                "authorAvatar" to avatarData,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    syncBatch.commit().await()
                }
            } catch (_: Exception) {
                // Non-fatal cosmetic sync
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createPost(
        author: UserProfile,
        mediaData: String,
        mediaType: String,
        caption: String,
        location: String,
        category: String,
        audioTrack: String,
        filterName: String,
        videoData: String = "",
        localVideoUri: String = "",
        videoDurationMs: Long = 0L,
        extraMedia: List<String> = emptyList(),
        music: YouTubeTrackSelection? = null
    ): Result<String> {
        var path = "posts"
        return try {
            val uid = requireUserId()
            require(mediaData.isNotBlank() && mediaData.length <= 340_000) {
                "Please select a valid photo or video."
            }
            val safeType = when (mediaType) {
                "photo", "video", "reel", "carousel" -> mediaType
                else -> "photo"
            }
            require(caption.length <= 1000) { "Caption must be 1000 characters or fewer." }

            // Guard total Firestore document size (< 1 MiB safe budget).
            // Prioritize preserving cloud videoData so reels/videos play on every device!
            val safeExtra = extraMedia.filter { it.isNotBlank() }.take(4).toMutableList()
            val isCloudVideoUrl = CloudinaryUploader.isHttpsUrl(videoData)
            val hasCandidateVideo = isCloudVideoUrl ||
                (videoData.isNotBlank() && videoData.length <= MediaUtils.MAX_VIDEO_CLOUD_BASE64_LENGTH)
            var safeMediaData = mediaData
            var safeAuthorAvatar = author.avatarData.take(250_000)
            if (hasCandidateVideo && !isCloudVideoUrl) {
                val budgetAfterVideo = (920_000 - videoData.length).coerceAtLeast(0)
                if (safeMediaData.length + safeAuthorAvatar.length > budgetAfterVideo) {
                    val targetThumbLen = minOf(safeMediaData.length, 64_000)
                    safeMediaData = MediaUtils.shrinkBase64Image(safeMediaData, targetThumbLen, 420)
                        .ifBlank { "res:img_reel_sunset" }
                    val avatarBudget = (budgetAfterVideo - safeMediaData.length).coerceAtLeast(0)
                    if (safeAuthorAvatar.length > avatarBudget) {
                        safeAuthorAvatar = if (avatarBudget >= 8_000) {
                            MediaUtils.shrinkBase64Image(safeAuthorAvatar, avatarBudget, 180)
                        } else {
                            ""
                        }
                    }
                }
            }
            val baseTotal = safeMediaData.length + safeAuthorAvatar.length
            while (safeExtra.isNotEmpty() && baseTotal + safeExtra.sumOf { it.length } > 820_000) {
                safeExtra.removeAt(safeExtra.lastIndex)
            }
            val cloudVideoData = if (
                hasCandidateVideo && (isCloudVideoUrl || baseTotal + videoData.length <= 920_000)
            ) {
                videoData
            } else {
                ""
            }

            // Ensure profile doc exists before updating postsCount so publish never fails with NOT_FOUND
            ensureProfileDocExists(
                uid = uid,
                fallbackDisplayName = author.displayName,
                fallbackAvatar = author.avatarData
            )

            val postRef = db.collection("posts").document()
            path = postRef.path

            val payload = mutableMapOf<String, Any>(
                "authorId" to uid,
                "authorUsername" to author.username.ifBlank { "member" }.take(40),
                "authorAvatar" to safeAuthorAvatar,
                "mediaData" to safeMediaData,
                "mediaType" to safeType,
                "caption" to caption.trim().take(1000),
                "location" to location.trim().take(80),
                "category" to category.ifBlank { "Life" }.take(40),
                "audioTrack" to audioTrack.trim().take(80),
                "filterName" to filterName.ifBlank { "Original" }.take(30),
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "visibility" to "public",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cloudVideoData.isNotBlank()) payload["videoData"] = cloudVideoData
            if (localVideoUri.isNotBlank()) payload["localVideoUri"] = localVideoUri.take(500)
            if (videoDurationMs > 0L) payload["videoDurationMs"] = videoDurationMs
            if (safeExtra.isNotEmpty()) payload["extraMedia"] = safeExtra
            if (music != null && music.videoId.isNotBlank()) {
                payload["musicVideoId"] = music.videoId.trim().take(32)
                payload["musicTitle"] = music.title.trim().take(120)
                payload["musicArtist"] = music.artist.trim().take(80)
                payload["musicThumbnail"] = music.thumbnailUrl.trim().take(500)
                payload["musicStartSec"] = music.startSec.coerceAtLeast(0)
                payload["musicClipSec"] = music.clipSec.coerceIn(5, 90)
                if (audioTrack.isBlank()) {
                    payload["audioTrack"] = music.displayLabel()
                }
            }

            postRef.set(payload).await()

            // Increment postsCount safely without rolling back the published post
            try {
                db.collection("userProfiles").document(uid).update(
                    mapOf(
                        "postsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (_: Exception) {
                // Profile counter will resync from post count on next action
            }

            Result.success(postRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun editPost(
        postId: String,
        caption: String,
        location: String,
        category: String,
        audioTrack: String,
        filterName: String,
        music: YouTubeTrackSelection? = null,
        updateMusic: Boolean = false
    ): Result<Unit> {
        val path = "posts/$postId"
        return try {
            val uid = requireUserId()
            require(postId.isNotBlank()) { "Post ID missing." }
            require(caption.length <= 1000) { "Caption must be 1000 characters or fewer." }
            require(location.length <= 80) { "Location must be 80 characters or fewer." }
            require(audioTrack.length <= 80) { "Audio name must be 80 characters or fewer." }

            val postRef = db.collection("posts").document(postId)
            val snap = postRef.get().await()
            check(snap.exists()) { "This post no longer exists." }
            check(snap.getString("authorId") == uid) { "Only the author can edit this post." }

            val updates = hashMapOf<String, Any>(
                "caption" to caption.trim().take(1000),
                "location" to location.trim().take(80),
                "category" to category.ifBlank { "Life" }.take(40),
                "audioTrack" to audioTrack.trim().take(80),
                "filterName" to filterName.ifBlank { "Original" }.take(30),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (updateMusic) {
                if (music != null && music.videoId.isNotBlank()) {
                    updates["musicVideoId"] = music.videoId.take(32)
                    updates["musicTitle"] = music.title.trim().take(120)
                    updates["musicArtist"] = music.artist.trim().take(80)
                    updates["musicThumbnail"] = music.thumbnailUrl.trim().take(500)
                    updates["musicStartSec"] = music.startSec.coerceAtLeast(0).toLong()
                    updates["musicClipSec"] = music.clipSec.coerceIn(5, 90).toLong()
                    if (audioTrack.isBlank()) {
                        updates["audioTrack"] = music.displayLabel().take(80)
                    }
                } else {
                    updates["musicVideoId"] = ""
                    updates["musicTitle"] = ""
                    updates["musicArtist"] = ""
                    updates["musicThumbnail"] = ""
                    updates["musicStartSec"] = 0L
                    updates["musicClipSec"] = 0L
                }
            }
            postRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(post: Post): Result<Unit> {
        val path = "posts/${post.id}"
        return try {
            val uid = requireUserId()
            require(post.id.isNotBlank()) { "Post ID missing." }
            check(post.authorId == uid) { "Only the author can delete this post." }

            db.collection("posts").document(post.id).delete().await()
            queueCloudinaryDelete(post.mediaData, uid)
            queueCloudinaryDelete(post.videoData, uid)
            post.extraMedia.forEach { queueCloudinaryDelete(it, uid) }

            // Guard against negative postsCount which would violate Firestore rules
            try {
                val profileRef = db.collection("userProfiles").document(uid)
                val profileSnap = profileRef.get().await()
                val currentCount = profileSnap.getLong("postsCount") ?: 0L
                if (currentCount > 0L) {
                    profileRef.update(
                        mapOf(
                            "postsCount" to (currentCount - 1L).coerceAtLeast(0L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } catch (_: Exception) {
                // Non-fatal counter cleanup
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createStory(
        author: UserProfile,
        mediaData: String,
        caption: String,
        filterName: String,
        mediaType: String = "photo",
        videoData: String = "",
        localVideoUri: String = "",
        videoDurationMs: Long = 0L,
        music: YouTubeTrackSelection? = null
    ): Result<Unit> {
        var path = "stories"
        return try {
            val uid = requireUserId()
            require(mediaData.isNotBlank() && mediaData.length <= 340_000) {
                "Please select a valid photo or video."
            }
            require(caption.length <= 200) { "Story text must be 200 characters or fewer." }
            val safeType = if (mediaType == "video") "video" else "photo"

            ensureProfileDocExists(
                uid = uid,
                fallbackDisplayName = author.displayName,
                fallbackAvatar = author.avatarData
            )

            val ref = db.collection("stories").document()
            path = ref.path
            val expiresAt = System.currentTimeMillis() + 24L * 60L * 60L * 1000L
            val isCloudVideoUrl = CloudinaryUploader.isHttpsUrl(videoData)
            val hasCandidateVideo = isCloudVideoUrl ||
                (videoData.isNotBlank() && videoData.length <= MediaUtils.MAX_VIDEO_CLOUD_BASE64_LENGTH)
            var safeMediaData = mediaData
            var safeAuthorAvatar = author.avatarData.take(250_000)
            if (hasCandidateVideo && !isCloudVideoUrl) {
                val budgetAfterVideo = (920_000 - videoData.length).coerceAtLeast(0)
                if (safeMediaData.length + safeAuthorAvatar.length > budgetAfterVideo) {
                    val targetThumbLen = minOf(safeMediaData.length, 64_000)
                    safeMediaData = MediaUtils.shrinkBase64Image(safeMediaData, targetThumbLen, 420)
                        .ifBlank { "res:img_reel_sunset" }
                    val avatarBudget = (budgetAfterVideo - safeMediaData.length).coerceAtLeast(0)
                    if (safeAuthorAvatar.length > avatarBudget) {
                        safeAuthorAvatar = if (avatarBudget >= 8_000) {
                            MediaUtils.shrinkBase64Image(safeAuthorAvatar, avatarBudget, 180)
                        } else {
                            ""
                        }
                    }
                }
            }
            val baseTotal = safeMediaData.length + safeAuthorAvatar.length
            val payload = mutableMapOf<String, Any>(
                "authorId" to uid,
                "authorUsername" to author.username.ifBlank { "member" }.take(40),
                "authorAvatar" to safeAuthorAvatar,
                "mediaData" to safeMediaData,
                "mediaType" to safeType,
                "caption" to caption.trim().take(200),
                "filterName" to filterName.ifBlank { "Original" }.take(30),
                "visibility" to "public",
                "expiresAtEpochMs" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (hasCandidateVideo && (isCloudVideoUrl || baseTotal + videoData.length <= 920_000)) {
                payload["videoData"] = videoData
            }
            if (localVideoUri.isNotBlank()) payload["localVideoUri"] = localVideoUri.take(500)
            if (videoDurationMs > 0L) payload["videoDurationMs"] = videoDurationMs
            if (music != null && music.videoId.isNotBlank()) {
                payload["musicVideoId"] = music.videoId.trim().take(32)
                payload["musicTitle"] = music.title.trim().take(120)
                payload["musicArtist"] = music.artist.trim().take(80)
                payload["musicThumbnail"] = music.thumbnailUrl.trim().take(500)
                payload["musicStartSec"] = music.startSec.coerceAtLeast(0)
                payload["musicClipSec"] = music.clipSec.coerceIn(5, 90)
            }

            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(story: Story): Result<Unit> {
        val path = "stories/${story.id}"
        return try {
            val uid = requireUserId()
            check(story.authorId == uid) { "Only the author can delete this story." }
            db.collection("stories").document(story.id).delete().await()
            queueCloudinaryDelete(story.mediaData, uid)
            queueCloudinaryDelete(story.videoData, uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- INSTAGRAM NOTES ---

    suspend fun saveNote(author: UserProfile, text: String): Result<Unit> {
        var path = "notes"
        return try {
            val uid = requireUserId()
            val trimmed = text.trim()
            require(trimmed.length in 1..60) { "Note must be 1 to 60 characters." }

            ensureProfileDocExists(
                uid = uid,
                fallbackDisplayName = author.displayName,
                fallbackAvatar = author.avatarData
            )

            val noteRef = db.collection("notes").document(uid)
            path = noteRef.path
            val expiresAt = System.currentTimeMillis() + 24L * 60L * 60L * 1000L
            val existing = noteRef.get().await()
            if (!existing.exists()) {
                noteRef.set(
                    mapOf(
                        "userId" to uid,
                        "username" to author.username.ifBlank { "member" }.take(40),
                        "avatarData" to author.avatarData.take(250_000),
                        "text" to trimmed,
                        "visibility" to "public",
                        "expiresAtEpochMs" to expiresAt,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                noteRef.update(
                    mapOf(
                        "username" to author.username.ifBlank { "member" }.take(40),
                        "avatarData" to author.avatarData.take(250_000),
                        "text" to trimmed,
                        "expiresAtEpochMs" to expiresAt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(): Result<Unit> {
        var path = "notes"
        return try {
            val uid = requireUserId()
            path = "notes/$uid"
            db.collection("notes").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- STORY HIGHLIGHTS ---

    suspend fun addHighlight(
        title: String,
        coverMediaData: String,
        storyMediaData: String,
        storyCaption: String
    ): Result<Unit> {
        var path = "userProfiles"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            require(cleanTitle.length in 1..24) { "Highlight title must be 1 to 24 characters." }
            require(coverMediaData.isNotBlank() && coverMediaData.length <= 340_000) { "Cover image required." }
            require(storyMediaData.isNotBlank() && storyMediaData.length <= 340_000) { "Story media required." }

            ensureProfileDocExists(uid)
            val ref = db.collection("userProfiles").document(uid)
                .collection("highlights").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "coverMediaData" to coverMediaData,
                    "storyMediaData" to storyMediaData,
                    "storyCaption" to storyCaption.trim().take(200),
                    "visibility" to "public",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHighlight(highlightId: String): Result<Unit> {
        var path = "userProfiles"
        return try {
            val uid = requireUserId()
            path = "userProfiles/$uid/highlights/$highlightId"
            db.collection("userProfiles").document(uid)
                .collection("highlights").document(highlightId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- LIKES, COMMENTS, BOOKMARKS, FOLLOWS ---

    suspend fun toggleLike(post: Post, actor: UserProfile, currentlyLiked: Boolean): Result<Boolean> {
        val path = "posts/${post.id}/likes"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("posts").document(post.id)
            val likeRef = postRef.collection("likes").document(uid)
            val userLikeRef = db.collection("userProfiles").document(uid).collection("likedPosts").document(post.id)
            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(likeRef)
                batch.delete(userLikeRef)
                batch.update(
                    postRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    likeRef,
                    mapOf(
                        "postId" to post.id,
                        "userId" to uid,
                        "visibility" to "public",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    userLikeRef,
                    mapOf(
                        "userId" to uid,
                        "postId" to post.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    postRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()

            if (!currentlyLiked && post.authorId != uid) {
                sendNotification(
                    recipientId = post.authorId,
                    actor = actor,
                    type = "like",
                    postId = post.id,
                    message = "liked your ${if (post.mediaType == "reel") "reel" else "post"}."
                )
            }
            Result.success(!currentlyLiked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addComment(post: Post, author: UserProfile, text: String): Result<Unit> {
        val path = "posts/${post.id}/comments"
        return try {
            val uid = requireUserId()
            val trimmed = text.trim()
            require(trimmed.isNotEmpty() && trimmed.length <= 500) { "Comment must be 1 to 500 characters." }

            val postRef = db.collection("posts").document(post.id)
            val commentRef = postRef.collection("comments").document()
            val myCommentRef = db.collection("userProfiles").document(uid).collection("myComments").document(commentRef.id)
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "postId" to post.id,
                    "authorId" to uid,
                    "authorUsername" to author.username.ifBlank { "member" }.take(40),
                    "authorAvatar" to author.avatarData.take(250_000),
                    "text" to trimmed,
                    "visibility" to "public",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                myCommentRef,
                mapOf(
                    "userId" to uid,
                    "postId" to post.id,
                    "commentId" to commentRef.id,
                    "text" to trimmed,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                postRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            if (post.authorId != uid) {
                sendNotification(
                    recipientId = post.authorId,
                    actor = author,
                    type = "comment",
                    postId = post.id,
                    message = "commented: ${trimmed.take(120)}"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(postId: String, comment: Comment): Result<Unit> {
        val path = "posts/$postId/comments/${comment.id}"
        return try {
            val uid = requireUserId()
            check(comment.authorId == uid) { "Only the author can delete this comment." }
            val postRef = db.collection("posts").document(postId)
            val postSnap = postRef.get().await()
            val currentCount = postSnap.getLong("commentsCount") ?: 0L
            val commentRef = postRef.collection("comments").document(comment.id)
            val myCommentRef = db.collection("userProfiles").document(uid).collection("myComments").document(comment.id)
            val batch = db.batch()
            batch.delete(commentRef)
            batch.delete(myCommentRef)
            if (currentCount > 0L) {
                batch.update(
                    postRef,
                    mapOf(
                        "commentsCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSavePost(postId: String, currentlySaved: Boolean): Result<Boolean> {
        var path = "userProfiles"
        return try {
            val uid = requireUserId()
            val ref = db.collection("userProfiles").document(uid)
                .collection("savedPosts").document(postId)
            path = ref.path
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to postId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(!currentlySaved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(
        targetUserId: String,
        actor: UserProfile,
        currentlyFollowing: Boolean
    ): Result<Boolean> {
        var path = "userProfiles/$targetUserId/followers"
        return try {
            val uid = requireUserId()
            check(uid != targetUserId) { "You cannot follow yourself." }
            ensureProfileDocExists(
                uid = uid,
                fallbackDisplayName = actor.displayName,
                fallbackAvatar = actor.avatarData
            )
            val targetRef = db.collection("userProfiles").document(targetUserId)
            val myRef = db.collection("userProfiles").document(uid)
            val followerEdgeRef = targetRef.collection("followers").document(uid)
            val followingEdgeRef = myRef.collection("following").document(targetUserId)
            path = followerEdgeRef.path

            val batch = db.batch()
            if (currentlyFollowing) {
                batch.delete(followerEdgeRef)
                batch.delete(followingEdgeRef)
                batch.update(
                    targetRef,
                    mapOf(
                        "followersCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    myRef,
                    mapOf(
                        "followingCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    followerEdgeRef,
                    mapOf(
                        "followerId" to uid,
                        "targetUserId" to targetUserId,
                        "visibility" to "public",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    followingEdgeRef,
                    mapOf(
                        "followerId" to uid,
                        "targetUserId" to targetUserId,
                        "visibility" to "public",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    targetRef,
                    mapOf(
                        "followersCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    myRef,
                    mapOf(
                        "followingCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()

            if (!currentlyFollowing) {
                sendNotification(
                    recipientId = targetUserId,
                    actor = actor,
                    type = "follow",
                    postId = "",
                    message = "started following you."
                )
            }
            Result.success(!currentlyFollowing)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun sendStoryLike(story: Story, actor: UserProfile): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (story.authorId != uid) {
                sendNotification(
                    recipientId = story.authorId,
                    actor = actor,
                    type = "story_like",
                    postId = "",
                    message = "liked your story."
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendStoryReply(story: Story, actor: UserProfile, text: String): Result<Unit> {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || story.authorId == actor.userId) return Result.success(Unit)
        return sendDirectMessage(
            sender = actor,
            otherUserId = story.authorId,
            otherUsername = story.authorUsername,
            otherAvatar = story.authorAvatar,
            text = "Replied to your story: $trimmed",
            sharedPostId = "",
            emitNotification = false
        ).also { result ->
            if (result.isSuccess) {
                sendNotification(
                    recipientId = story.authorId,
                    actor = actor,
                    type = "story_reply",
                    postId = "",
                    message = "replied to your story: ${trimmed.take(100)}"
                )
            }
        }
    }

    suspend fun sendDirectMessage(
        sender: UserProfile,
        otherUserId: String,
        otherUsername: String,
        otherAvatar: String,
        text: String,
        sharedPostId: String = "",
        sharedAuthorId: String = "",
        sharedLabel: String = "post",
        attachment: ChatAttachmentPayload? = null,
        emitNotification: Boolean = true
    ): Result<Unit> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            val isSelf = uid == otherUserId
            val trimmed = text.trim()
            val hasAttachment = attachment != null && attachment.dataUri.isNotBlank()
            require(trimmed.isNotEmpty() || sharedPostId.isNotBlank() || hasAttachment) { "Message cannot be empty." }

            val convId = MediaUtils.deterministicConversationId(uid, otherUserId)
            val participantList = if (isSelf) listOf(uid) else listOf(uid, otherUserId).sorted()
            val isUserA = participantList[0] == uid
            val convRef = db.collection("conversations").document(convId)
            path = convRef.path

            val convSnap = convRef.get().await()
            val attachmentLabel = attachment?.let {
                ChatFileUtils.formatPreviewLabel(it.type, it.fileName)
            }.orEmpty()
            val previewText = when {
                attachment != null && trimmed.isNotEmpty() -> "$attachmentLabel: ${trimmed.take(220)}".take(300)
                attachment != null -> attachmentLabel.take(300)
                trimmed.isNotEmpty() -> trimmed.take(300)
                else -> "Shared a $sharedLabel"
            }

            if (!convSnap.exists()) {
                convRef.set(
                    mapOf(
                        "participantIds" to participantList,
                        "conversationType" to if (isSelf) "self" else "dm",
                        "userAId" to participantList[0],
                        "userAName" to (if (isSelf || isUserA) sender.username else otherUsername).take(60),
                        "userAAvatar" to (if (isSelf || isUserA) sender.avatarData else otherAvatar).take(250_000),
                        "userBId" to if (isSelf) uid else participantList[1],
                        "userBName" to (if (isSelf || !isUserA) sender.username else otherUsername).take(60),
                        "userBAvatar" to (if (isSelf || !isUserA) sender.avatarData else otherAvatar).take(250_000),
                        "lastMessageText" to previewText,
                        "lastMessageSenderId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val nowMs = System.currentTimeMillis()
                val updateMap = if (isSelf) {
                    mapOf(
                        "lastMessageText" to previewText,
                        "lastMessageSenderId" to uid,
                        "userAName" to sender.username.take(60),
                        "userAAvatar" to sender.avatarData.take(250_000),
                        "userBName" to sender.username.take(60),
                        "userBAvatar" to sender.avatarData.take(250_000),
                        "userATypingAtMs" to 0L,
                        "userASeenAtMs" to nowMs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                } else {
                    mapOf(
                        "lastMessageText" to previewText,
                        "lastMessageSenderId" to uid,
                        (if (isUserA) "userAName" else "userBName") to sender.username.take(60),
                        (if (isUserA) "userAAvatar" else "userBAvatar") to sender.avatarData.take(250_000),
                        (if (isUserA) "userATypingAtMs" else "userBTypingAtMs") to 0L,
                        (if (isUserA) "userASeenAtMs" else "userBSeenAtMs") to nowMs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                }
                convRef.update(updateMap).await()
            }

            val msgRef = convRef.collection("messages").document()
            path = msgRef.path
            val msgMap = mutableMapOf<String, Any>(
                "conversationId" to convId,
                "participantIds" to participantList,
                "senderId" to uid,
                "senderName" to sender.username.take(60),
                "senderAvatar" to sender.avatarData.take(250_000),
                "text" to trimmed.take(1000),
                "sharedPostId" to sharedPostId.take(128),
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (attachment != null && attachment.dataUri.isNotBlank()) {
                msgMap["attachmentType"] = attachment.type
                msgMap["attachmentData"] = attachment.dataUri.take(ChatFileUtils.MAX_BASE64_DATA_URI_CHARS)
                msgMap["attachmentName"] = attachment.fileName.take(160)
                msgMap["attachmentMime"] = attachment.mimeType.take(100)
                msgMap["attachmentSizeBytes"] = attachment.sizeBytes.coerceAtLeast(0L)
            }
            msgRef.set(msgMap).await()

            if (emitNotification && !isSelf) {
                val isShare = sharedPostId.isNotBlank() ||
                    (trimmed.startsWith("Shared @") && trimmed.contains("story"))
                if (isShare) {
                    val shareMsg = if (trimmed.isNotBlank() && sharedPostId.isNotBlank()) {
                        "shared a $sharedLabel with you: ${trimmed.take(80)}"
                    } else if (trimmed.isNotBlank()) {
                        trimmed.take(120)
                    } else {
                        "shared a $sharedLabel with you."
                    }
                    sendNotification(
                        recipientId = otherUserId,
                        actor = sender,
                        type = "share",
                        postId = sharedPostId,
                        message = shareMsg
                    )
                    if (sharedAuthorId.isNotBlank() && sharedAuthorId != uid && sharedAuthorId != otherUserId) {
                        sendNotification(
                            recipientId = sharedAuthorId,
                            actor = sender,
                            type = "share",
                            postId = sharedPostId,
                            message = "shared your $sharedLabel."
                        )
                    }
                } else {
                    val notifBody = when {
                        attachment != null && trimmed.isNotEmpty() -> "sent $attachmentLabel: ${trimmed.take(80)}"
                        attachment != null -> "sent you $attachmentLabel"
                        else -> "sent you a message: ${trimmed.take(100)}"
                    }
                    sendNotification(
                        recipientId = otherUserId,
                        actor = sender,
                        type = "message",
                        postId = "",
                        message = notifBody
                    )
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun notifyShare(
        recipientId: String,
        actor: UserProfile,
        postId: String,
        message: String
    ) {
        sendNotification(
            recipientId = recipientId,
            actor = actor,
            type = "share",
            postId = postId,
            message = message
        )
    }

    suspend fun deleteDirectMessage(otherUserId: String, messageId: String): Result<Unit> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            val convId = MediaUtils.deterministicConversationId(uid, otherUserId)
            val ref = db.collection("conversations").document(convId)
                .collection("messages").document(messageId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun setConversationTyping(otherUserId: String, isTyping: Boolean) {
        try {
            val uid = auth.currentUser?.uid ?: return
            if (otherUserId.isBlank() || uid == otherUserId) return
            val convId = MediaUtils.deterministicConversationId(uid, otherUserId)
            val isUserA = listOf(uid, otherUserId).sorted()[0] == uid
            val field = if (isUserA) "userATypingAtMs" else "userBTypingAtMs"
            val value = if (isTyping) System.currentTimeMillis() else 0L
            db.collection("conversations").document(convId)
                .update(field, value)
                .await()
        } catch (_: CancellationException) {
            // Ignored on cancellation
        } catch (_: Exception) {
            // Silently ignore if conversation does not exist yet or user is offline
        }
    }

    suspend fun markConversationSeen(otherUserId: String) {
        try {
            val uid = auth.currentUser?.uid ?: return
            if (otherUserId.isBlank() || uid == otherUserId) return
            val convId = MediaUtils.deterministicConversationId(uid, otherUserId)
            val isUserA = listOf(uid, otherUserId).sorted()[0] == uid
            val field = if (isUserA) "userASeenAtMs" else "userBSeenAtMs"
            db.collection("conversations").document(convId)
                .update(field, System.currentTimeMillis())
                .await()
        } catch (_: CancellationException) {
            // Ignored on cancellation
        } catch (_: Exception) {
            // Silently ignore if conversation does not exist yet or user is offline
        }
    }

    suspend fun markConversationUnread(otherUserId: String) {
        try {
            val uid = auth.currentUser?.uid ?: return
            if (otherUserId.isBlank() || uid == otherUserId) return
            val convId = MediaUtils.deterministicConversationId(uid, otherUserId)
            val isUserA = listOf(uid, otherUserId).sorted()[0] == uid
            val field = if (isUserA) "userASeenAtMs" else "userBSeenAtMs"
            db.collection("conversations").document(convId)
                .update(field, 0L)
                .await()
        } catch (_: CancellationException) {
            // Ignored on cancellation
        } catch (_: Exception) {
            // Silently ignore if conversation does not exist yet or user is offline
        }
    }

    suspend fun markNotificationSeen(notificationId: String): Result<Unit> {
        var path = "userProfiles"
        return try {
            val uid = requireUserId()
            val ref = db.collection("userProfiles").document(uid)
                .collection("notifications").document(notificationId)
            path = ref.path
            ref.update("seen", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- REAL-TIME CALL SIGNALING ---

    suspend fun startCall(
        caller: UserProfile,
        calleeId: String,
        calleeName: String,
        calleeAvatar: String,
        type: String
    ): Result<CallSession> {
        var path = "calls"
        return try {
            val uid = requireUserId()
            check(uid != calleeId) { "Cannot call yourself." }
            val safeType = if (type == "video") "video" else "audio"
            val callRef = db.collection("calls").document()
            path = callRef.path
            val participants = listOf(uid, calleeId).sorted()

            callRef.set(
                mapOf(
                    "callId" to callRef.id,
                    "callerId" to uid,
                    "callerName" to caller.username.ifBlank { caller.displayName }.take(60),
                    "callerAvatar" to caller.avatarData.take(250_000),
                    "calleeId" to calleeId,
                    "calleeName" to calleeName.ifBlank { "Member" }.take(60),
                    "calleeAvatar" to calleeAvatar.take(250_000),
                    "participantIds" to participants,
                    "type" to safeType,
                    "status" to "ringing",
                    "answeredAtEpochMs" to 0L,
                    "endedAtEpochMs" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            sendNotification(
                recipientId = calleeId,
                actor = caller,
                type = "message",
                postId = "",
                message = if (safeType == "video") "started a video call" else "started an audio call"
            )

            Result.success(
                CallSession(
                    id = callRef.id,
                    callId = callRef.id,
                    callerId = uid,
                    callerName = caller.username.ifBlank { caller.displayName }.take(60),
                    callerAvatar = caller.avatarData.take(250_000),
                    calleeId = calleeId,
                    calleeName = calleeName.ifBlank { "Member" }.take(60),
                    calleeAvatar = calleeAvatar.take(250_000),
                    participantIds = participants,
                    type = safeType,
                    status = "ringing"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallStatus(
        callId: String,
        status: String,
        answeredAtEpochMs: Long? = null,
        endedAtEpochMs: Long? = null
    ): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            require(callId.isNotBlank()) { "Call ID missing." }
            val safeStatus = when (status) {
                "ringing", "accepted", "declined", "ended", "missed" -> status
                else -> "ended"
            }
            val updates = mutableMapOf<String, Any>(
                "status" to safeStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (answeredAtEpochMs != null) updates["answeredAtEpochMs"] = answeredAtEpochMs.coerceAtLeast(0L)
            if (endedAtEpochMs != null) updates["endedAtEpochMs"] = endedAtEpochMs.coerceAtLeast(0L)
            db.collection("calls").document(callId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setCallOffer(callId: String, sdp: String, type: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            require(callId.isNotBlank() && sdp.isNotBlank()) { "Offer SDP missing." }
            db.collection("calls").document(callId).update(
                mapOf(
                    "offerSdp" to sdp.take(30_000),
                    "offerType" to type.ifBlank { "offer" }.take(20),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setCallAnswer(callId: String, sdp: String, type: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            require(callId.isNotBlank() && sdp.isNotBlank()) { "Answer SDP missing." }
            db.collection("calls").document(callId).update(
                mapOf(
                    "answerSdp" to sdp.take(30_000),
                    "answerType" to type.ifBlank { "answer" }.take(20),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addIceCandidate(
        callId: String,
        collectionName: String,
        participantIds: List<String>,
        candidate: String,
        sdpMid: String,
        sdpMLineIndex: Int
    ): Result<Unit> {
        val safeCollection = if (collectionName == "answerCandidates") "answerCandidates" else "offerCandidates"
        val path = "calls/$callId/$safeCollection"
        return try {
            val uid = requireUserId()
            require(callId.isNotBlank() && candidate.isNotBlank() && participantIds.size == 2) {
                "Invalid ICE candidate payload."
            }
            db.collection("calls").document(callId)
                .collection(safeCollection)
                .document()
                .set(
                    mapOf(
                        "participantIds" to participantIds.sorted(),
                        "senderId" to uid,
                        "candidate" to candidate.take(2_000),
                        "sdpMid" to sdpMid.take(64),
                        "sdpMLineIndex" to sdpMLineIndex.coerceAtLeast(0).toLong(),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeIceCandidates(
        callId: String,
        collectionName: String,
        currentUserId: String
    ): Flow<List<IceCandidateDoc>> = flow {
        val safeCollection = if (collectionName == "answerCandidates") "answerCandidates" else "offerCandidates"
        val path = "calls/$callId/$safeCollection"
        emitAll(
            db.collection("calls").document(callId)
                .collection(safeCollection)
                .whereArrayContains("participantIds", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        IceCandidateDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(OperationType.LIST, path, currentUserId)
        )
    }

    private suspend fun sendNotification(
        recipientId: String,
        actor: UserProfile,
        type: String,
        postId: String,
        message: String
    ) {
        if (recipientId.isBlank() || recipientId == actor.userId) return
        val path = "userProfiles/$recipientId/notifications"
        try {
            db.collection("userProfiles").document(recipientId)
                .collection("notifications").document()
                .set(
                    mapOf(
                        "recipientId" to recipientId,
                        "actorId" to actor.userId,
                        "actorUsername" to actor.username.ifBlank { "member" }.take(40),
                        "actorAvatar" to actor.avatarData.take(250_000),
                        "type" to type,
                        "postId" to postId.take(128),
                        "message" to message.take(200),
                        "seen" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    // --- GROUP CHAT (Instagram-style) ---

    suspend fun createGroupConversation(
        creator: UserProfile,
        members: List<UserProfile>,
        groupName: String,
        groupAvatar: String = ""
    ): Result<String> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            val allMembers = (listOf(creator) + members).distinctBy { it.userId }.take(50)
            require(allMembers.size >= 2) { "Select at least one other person for a group chat." }
            val memberIds = allMembers.map { it.userId }
            val memberNames = allMembers.associate { it.userId to it.username.ifBlank { it.displayName }.take(60) }
            val memberAvatars = allMembers.associate { it.userId to it.avatarData.take(250_000) }
            val defaultName = allMembers.filter { it.userId != uid }.take(3).joinToString(", ") {
                it.username.ifBlank { it.displayName }
            }.ifBlank { "Group chat" }
            val finalName = groupName.trim().ifBlank { defaultName }.take(80)
            val convRef = db.collection("conversations").document()
            path = convRef.path
            convRef.set(
                mapOf(
                    "participantIds" to memberIds,
                    "conversationType" to "group",
                    "groupName" to finalName,
                    "groupAvatar" to groupAvatar.take(250_000),
                    "createdBy" to uid,
                    "adminIds" to listOf(uid),
                    "memberNames" to memberNames,
                    "memberAvatars" to memberAvatars,
                    "userAId" to memberIds[0],
                    "userAName" to finalName.take(60),
                    "userAAvatar" to groupAvatar.take(250_000),
                    "userBId" to memberIds.getOrElse(1) { uid },
                    "userBName" to finalName.take(60),
                    "userBAvatar" to groupAvatar.take(250_000),
                    "lastMessageText" to "${creator.username.ifBlank { "Someone" }} created the group",
                    "lastMessageSenderId" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(convRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendGroupMessage(
        conversationId: String,
        sender: UserProfile,
        text: String,
        sharedPostId: String = "",
        attachment: ChatAttachmentPayload? = null
    ): Result<Unit> {
        var path = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val trimmed = text.trim()
            val hasAttachment = attachment != null && attachment.dataUri.isNotBlank()
            require(trimmed.isNotEmpty() || sharedPostId.isNotBlank() || hasAttachment) { "Message cannot be empty." }

            val convRef = db.collection("conversations").document(conversationId)
            val snap = convRef.get().await()
            val participantIds = (snap.get("participantIds") as? List<*>)
                ?.filterIsInstance<String>()
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(uid)

            val attachmentLabel = attachment?.let {
                ChatFileUtils.formatPreviewLabel(it.type, it.fileName)
            }.orEmpty()
            val previewText = when {
                attachment != null && trimmed.isNotEmpty() -> "$attachmentLabel: ${trimmed.take(200)}".take(300)
                attachment != null -> attachmentLabel.take(300)
                trimmed.isNotEmpty() -> trimmed.take(300)
                else -> "Shared a post"
            }

            val msgRef = convRef.collection("messages").document()
            path = msgRef.path
            val msgMap = mutableMapOf<String, Any>(
                "conversationId" to conversationId,
                "participantIds" to participantIds,
                "senderId" to uid,
                "senderName" to sender.username.ifBlank { sender.displayName }.take(60),
                "senderAvatar" to sender.avatarData.take(250_000),
                "text" to trimmed.take(1000),
                "sharedPostId" to sharedPostId.take(128),
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (attachment != null && attachment.dataUri.isNotBlank()) {
                msgMap["attachmentType"] = attachment.type
                msgMap["attachmentData"] = attachment.dataUri.take(ChatFileUtils.MAX_BASE64_DATA_URI_CHARS)
                msgMap["attachmentName"] = attachment.fileName.take(160)
                msgMap["attachmentMime"] = attachment.mimeType.take(100)
                msgMap["attachmentSizeBytes"] = attachment.sizeBytes.coerceAtLeast(0L)
            }
            msgRef.set(msgMap).await()

            convRef.update(
                mapOf(
                    "lastMessageText" to "${sender.username.ifBlank { "Member" }}: $previewText".take(300),
                    "lastMessageSenderId" to uid,
                    "memberNames.$uid" to sender.username.ifBlank { sender.displayName }.take(60),
                    "memberAvatars.$uid" to sender.avatarData.take(250_000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGroupInfo(
        conversationId: String,
        newName: String
    ): Result<Unit> {
        val path = "conversations/$conversationId"
        return try {
            requireUserId()
            val cleaned = newName.trim().take(80)
            require(cleaned.isNotEmpty()) { "Group name cannot be empty." }
            db.collection("conversations").document(conversationId)
                .update(
                    mapOf(
                        "groupName" to cleaned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addMembersToGroup(
        conversationId: String,
        newMembers: List<UserProfile>
    ): Result<Unit> {
        val path = "conversations/$conversationId"
        return try {
            requireUserId()
            if (newMembers.isEmpty()) return Result.success(Unit)
            val convRef = db.collection("conversations").document(conversationId)
            val snap = convRef.get().await()
            val existingIds = (snap.get("participantIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
            val updatedIds = (existingIds + newMembers.map { it.userId }).distinct().take(50)
            val updates = mutableMapOf<String, Any>(
                "participantIds" to updatedIds,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            newMembers.forEach { m ->
                updates["memberNames.${m.userId}"] = m.username.ifBlank { m.displayName }.take(60)
                updates["memberAvatars.${m.userId}"] = m.avatarData.take(250_000)
            }
            convRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeMemberFromGroup(
        conversationId: String,
        memberId: String
    ): Result<Unit> {
        val path = "conversations/$conversationId"
        return try {
            requireUserId()
            val convRef = db.collection("conversations").document(conversationId)
            val snap = convRef.get().await()
            val existingIds = (snap.get("participantIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
            val updatedIds = existingIds.filterNot { it == memberId }
            require(updatedIds.isNotEmpty()) { "Group must have at least one member." }
            convRef.update(
                mapOf(
                    "participantIds" to updatedIds,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteGroupMessage(conversationId: String, messageId: String): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- MURABURE (Anonymous Groups with Password & Referral Code) ---

    suspend fun createMurabureGroup(
        groupName: String,
        description: String,
        rawPassword: String,
        customReferralCode: String,
        creatorAlias: String
    ): Result<MurabureGroup> {
        var path = "murabureGroups"
        return try {
            val uid = requireUserId()
            val cleanName = groupName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Enter a group name." }
            val cleanDesc = description.trim().take(200)
            val code = MurabureUtils.normalizeReferralCode(customReferralCode)
                .takeIf { it.length >= 4 }
                ?: MurabureUtils.generateReferralCode()

            // Check if referral code already exists
            val codeRef = db.collection("murabureCodes").document(code)
            val existingCode = codeRef.get().await()
            require(!existingCode.exists()) { "Referral code $code is already taken. Try another code." }

            val trimmedPass = rawPassword.trim()
            val hasPassword = trimmedPass.isNotEmpty()
            val salt = if (hasPassword) MurabureUtils.generateSalt() else ""
            val hash = if (hasPassword) MurabureUtils.hashPassword(salt, trimmedPass) else ""
            val safeAlias = creatorAlias.trim().ifBlank { MurabureUtils.randomAlias() }.take(40)
            val color = MurabureUtils.randomColor()

            val groupRef = db.collection("murabureGroups").document()
            path = groupRef.path
            groupRef.set(
                mapOf(
                    "groupName" to cleanName,
                    "description" to cleanDesc,
                    "referralCode" to code,
                    "passwordProtected" to hasPassword,
                    "passwordSalt" to salt,
                    "passwordHash" to hash,
                    "creatorId" to uid,
                    "memberIds" to listOf(uid),
                    "memberAliases" to mapOf(uid to safeAlias),
                    "memberColors" to mapOf(uid to color),
                    "lastMessageText" to "Anonymous group created",
                    "lastMessageAlias" to safeAlias,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            path = codeRef.path
            codeRef.set(
                mapOf(
                    "groupId" to groupRef.id,
                    "groupName" to cleanName,
                    "description" to cleanDesc,
                    "passwordProtected" to hasPassword,
                    "passwordSalt" to salt,
                    "passwordHash" to hash,
                    "creatorId" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(
                MurabureGroup(
                    id = groupRef.id,
                    groupName = cleanName,
                    description = cleanDesc,
                    referralCode = code,
                    passwordProtected = hasPassword,
                    passwordSalt = salt,
                    passwordHash = hash,
                    creatorId = uid,
                    memberIds = listOf(uid),
                    memberAliases = mapOf(uid to safeAlias),
                    memberColors = mapOf(uid to color),
                    lastMessageText = "Anonymous group created",
                    lastMessageAlias = safeAlias
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinMurabureByCode(
        rawCode: String,
        rawPassword: String,
        alias: String
    ): Result<String> {
        var path = "murabureCodes"
        return try {
            val uid = requireUserId()
            val code = MurabureUtils.normalizeReferralCode(rawCode)
            require(code.length >= 4) { "Enter a valid referral code." }

            val codeRef = db.collection("murabureCodes").document(code)
            path = codeRef.path
            val codeSnap = codeRef.get().await()
            require(codeSnap.exists()) { "No Murabure group found for code $code." }

            val groupId = codeSnap.getString("groupId").orEmpty()
            require(groupId.isNotBlank()) { "Invalid group referral code." }

            val isProtected = codeSnap.getBoolean("passwordProtected") == true
            val salt = codeSnap.getString("passwordSalt").orEmpty()
            val expectedHash = codeSnap.getString("passwordHash").orEmpty()
            if (isProtected) {
                require(rawPassword.isNotBlank()) { "This Murabure group requires a password." }
                require(MurabureUtils.verifyPassword(salt, rawPassword, expectedHash)) {
                    "Incorrect password. Please try again."
                }
            }

            val safeAlias = alias.trim().ifBlank { MurabureUtils.randomAlias() }.take(40)
            val color = MurabureUtils.randomColor()
            val groupRef = db.collection("murabureGroups").document(groupId)
            path = groupRef.path
            groupRef.update(
                mapOf(
                    "memberIds" to FieldValue.arrayUnion(uid),
                    "memberAliases.$uid" to safeAlias,
                    "memberColors.$uid" to color,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(groupId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMurabureMessage(
        groupId: String,
        alias: String,
        color: Long,
        text: String,
        attachment: ChatAttachmentPayload? = null
    ): Result<Unit> {
        var path = "murabureGroups/$groupId"
        return try {
            val uid = requireUserId()
            val trimmed = text.trim()
            val hasAttachment = attachment != null && attachment.dataUri.isNotBlank()
            require(trimmed.isNotEmpty() || hasAttachment) { "Message cannot be empty." }

            val groupRef = db.collection("murabureGroups").document(groupId)
            val snap = groupRef.get().await()
            val memberIds = (snap.get("memberIds") as? List<*>)
                ?.filterIsInstance<String>()
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(uid)
            val safeAlias = alias.trim().ifBlank { "Anonymous" }.take(40)

            val attachmentLabel = attachment?.let {
                ChatFileUtils.formatPreviewLabel(it.type, it.fileName)
            }.orEmpty()
            val previewText = when {
                attachment != null && trimmed.isNotEmpty() -> "$attachmentLabel: ${trimmed.take(200)}".take(300)
                attachment != null -> attachmentLabel.take(300)
                else -> trimmed.take(300)
            }

            val msgRef = groupRef.collection("messages").document()
            path = msgRef.path
            val msgMap = mutableMapOf<String, Any>(
                "groupId" to groupId,
                "memberIds" to memberIds,
                "senderId" to uid,
                "senderAlias" to safeAlias,
                "senderColor" to color,
                "text" to trimmed.take(1000),
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (attachment != null && attachment.dataUri.isNotBlank()) {
                msgMap["attachmentType"] = attachment.type
                msgMap["attachmentData"] = attachment.dataUri.take(ChatFileUtils.MAX_BASE64_DATA_URI_CHARS)
                msgMap["attachmentName"] = attachment.fileName.take(160)
                msgMap["attachmentMime"] = attachment.mimeType.take(100)
                msgMap["attachmentSizeBytes"] = attachment.sizeBytes.coerceAtLeast(0L)
            }
            msgRef.set(msgMap).await()

            groupRef.update(
                mapOf(
                    "lastMessageText" to previewText,
                    "lastMessageAlias" to safeAlias,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMurabureSettings(
        group: MurabureGroup,
        newName: String,
        newDescription: String,
        newPassword: String?,
        clearPassword: Boolean,
        regenerateCode: Boolean
    ): Result<MurabureGroup> {
        var path = "murabureGroups/${group.id}"
        return try {
            val uid = requireUserId()
            require(group.creatorId == uid) { "Only the creator can update these settings." }
            val cleanName = newName.trim().ifBlank { group.groupName }.take(60)
            val cleanDesc = newDescription.trim().take(200)
            val nextCode = if (regenerateCode) MurabureUtils.generateReferralCode() else group.referralCode
            val (nextProtected, nextSalt, nextHash) = when {
                clearPassword -> Triple(false, "", "")
                !newPassword.isNullOrBlank() -> {
                    val s = MurabureUtils.generateSalt()
                    Triple(true, s, MurabureUtils.hashPassword(s, newPassword))
                }
                else -> Triple(group.passwordProtected, group.passwordSalt, group.passwordHash)
            }

            if (regenerateCode && nextCode != group.referralCode) {
                runCatching { db.collection("murabureCodes").document(group.referralCode).delete().await() }
            }
            db.collection("murabureGroups").document(group.id).update(
                mapOf(
                    "groupName" to cleanName,
                    "description" to cleanDesc,
                    "referralCode" to nextCode,
                    "passwordProtected" to nextProtected,
                    "passwordSalt" to nextSalt,
                    "passwordHash" to nextHash,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            path = "murabureCodes/$nextCode"
            db.collection("murabureCodes").document(nextCode).set(
                mapOf(
                    "groupId" to group.id,
                    "groupName" to cleanName,
                    "description" to cleanDesc,
                    "passwordProtected" to nextProtected,
                    "passwordSalt" to nextSalt,
                    "passwordHash" to nextHash,
                    "creatorId" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(
                group.copy(
                    groupName = cleanName,
                    description = cleanDesc,
                    referralCode = nextCode,
                    passwordProtected = nextProtected,
                    passwordSalt = nextSalt,
                    passwordHash = nextHash
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMurabureAlias(groupId: String, newAlias: String): Result<Unit> {
        val path = "murabureGroups/$groupId"
        return try {
            val uid = requireUserId()
            val cleaned = newAlias.trim().take(40)
            require(cleaned.isNotEmpty()) { "Alias cannot be empty." }
            db.collection("murabureGroups").document(groupId).update(
                mapOf(
                    "memberAliases.$uid" to cleaned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveMurabureGroup(groupId: String): Result<Unit> {
        val path = "murabureGroups/$groupId"
        return try {
            val uid = requireUserId()
            db.collection("murabureGroups").document(groupId).update(
                mapOf(
                    "memberIds" to FieldValue.arrayRemove(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMurabureGroup(group: MurabureGroup): Result<Unit> {
        val path = "murabureGroups/${group.id}"
        return try {
            val uid = requireUserId()
            require(group.creatorId == uid) { "Only the creator can delete this group." }
            runCatching {
                db.collection("murabureCodes").document(group.referralCode).delete().await()
            }
            db.collection("murabureGroups").document(group.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMurabureMessage(groupId: String, messageId: String): Result<Unit> {
        val path = "murabureGroups/$groupId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("murabureGroups").document(groupId)
                .collection("messages").document(messageId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- VERIFIED BADGE SUBSCRIPTIONS (MTN MoMo Rwanda) ---

    fun observeMyBadgeSubscriptions(userId: String): Flow<List<BadgeSubscription>> = callbackFlow {
        val reg = db.collection("badgeSubscriptions")
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { it.toObject(BadgeSubscription::class.java) }
                    ?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun submitBadgeSubscription(
        plan: BadgePlan,
        username: String,
        normalizedMomoPhone: String,
        transactionRef: String
    ): Result<Unit> {
        val path = "badgeSubscriptions"
        return try {
            val uid = requireUserId()
            require(normalizedMomoPhone.matches(Regex("^2507[89][0-9]{7}$"))) {
                "Enter a valid MTN Rwanda number (078 or 079)."
            }
            val cleanUsername = username.trim().ifBlank { "member" }.take(40)
            val cleanRef = transactionRef.trim().take(64)
            val docRef = db.collection(path).document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "username" to cleanUsername,
                    "planId" to plan.id,
                    "planName" to plan.title,
                    "amountFrw" to plan.priceFrw.toLong(),
                    "momoPhone" to normalizedMomoPhone,
                    "transactionRef" to cleanRef,
                    "paymentMethod" to "MTN_MOMO_RW",
                    "status" to "pending_verification",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun setFreeVerifiedBadge(
        enabled: Boolean,
        username: String
    ): Result<Unit> {
        val path = "userProfiles"
        return try {
            val uid = requireUserId()
            ensureProfileDocExists(uid = uid, fallbackDisplayName = username)
            db.collection("userProfiles").document(uid)
                .update(
                    mapOf(
                        "isVerified" to enabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            if (enabled) {
                val cleanUsername = username.trim().ifBlank { "member" }.take(40)
                runCatching {
                    db.collection("badgeSubscriptions").document()
                        .set(
                            mapOf(
                                "userId" to uid,
                                "username" to cleanUsername,
                                "planId" to BadgePlan.FREE.id,
                                "planName" to BadgePlan.FREE.title,
                                "amountFrw" to 0L,
                                "momoPhone" to "",
                                "transactionRef" to "",
                                "paymentMethod" to "FREE",
                                "status" to "active",
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelBadgeSubscription(subscriptionId: String): Result<Unit> {
        val path = "badgeSubscriptions/$subscriptionId"
        return try {
            requireUserId()
            db.collection("badgeSubscriptions").document(subscriptionId)
                .update(
                    mapOf(
                        "status" to "cancelled",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- RE-UP (REPOST) ---

    fun observeReupIds(userId: String, currentUserId: String): Flow<Set<String>> = flow {
        emitAll(
            db.collection("userProfiles")
                .document(userId)
                .collection("reups")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap -> snap.documents.mapNotNull { it.getString("postId") ?: it.id }.toSet() }
                .logFirestoreErrors(OperationType.LIST, "userProfiles/$userId/reups", currentUserId)
        )
    }

    suspend fun toggleReup(post: Post, actor: UserProfile, currentlyReupped: Boolean): Result<Boolean> {
        val path = "posts/${post.id}/reups"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("posts").document(post.id)
            val postReupRef = postRef.collection("reups").document(uid)
            val userReupRef = db.collection("userProfiles").document(uid).collection("reups").document(post.id)
            val batch = db.batch()
            if (currentlyReupped) {
                batch.delete(postReupRef)
                batch.delete(userReupRef)
                if (post.reupsCount > 0L) {
                    batch.update(
                        postRef,
                        mapOf(
                            "reupsCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            } else {
                val edge = mapOf(
                    "postId" to post.id,
                    "userId" to uid,
                    "visibility" to "public",
                    "createdAt" to FieldValue.serverTimestamp()
                )
                batch.set(postReupRef, edge)
                batch.set(userReupRef, edge)
                batch.update(
                    postRef,
                    mapOf(
                        "reupsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()

            if (!currentlyReupped && post.authorId != uid) {
                sendNotification(
                    recipientId = post.authorId,
                    actor = actor,
                    type = "reup",
                    postId = post.id,
                    message = "re-upped your ${if (post.mediaType == "reel") "reel" else "post"}."
                )
            }
            Result.success(!currentlyReupped)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- YOUTUBE-STYLE REELS PLAYLISTS ---

    fun observePlaylists(userId: String, currentUserId: String): Flow<List<ReelPlaylist>> = flow {
        emitAll(
            db.collection("userProfiles")
                .document(userId)
                .collection("playlists")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.documents
                        .mapNotNull {
                            it.toObject(
                                ReelPlaylist::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "userProfiles/$userId/playlists", currentUserId)
        )
    }

    suspend fun createPlaylist(
        title: String,
        description: String,
        initialReel: Post? = null
    ): Result<String> {
        val path = "userProfiles/playlists"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(60)
            require(cleanTitle.isNotEmpty()) { "Playlist title is required." }
            val cleanDesc = description.trim().take(200)
            val reelIds = if (initialReel != null) listOf(initialReel.id) else emptyList()
            val cover = initialReel?.mediaData?.take(340_000).orEmpty()
            val ref = db.collection("userProfiles").document(uid).collection("playlists").document()
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "reelIds" to reelIds,
                    "coverMediaData" to cover,
                    "visibility" to "public",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePlaylist(
        playlistId: String,
        title: String,
        description: String
    ): Result<Unit> {
        val path = "userProfiles/playlists/$playlistId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(60)
            require(cleanTitle.isNotEmpty()) { "Playlist title is required." }
            db.collection("userProfiles").document(uid).collection("playlists").document(playlistId)
                .update(
                    mapOf(
                        "title" to cleanTitle,
                        "description" to description.trim().take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReelInPlaylist(
        playlist: ReelPlaylist,
        reel: Post
    ): Result<Boolean> {
        val path = "userProfiles/playlists/${playlist.id}"
        return try {
            val uid = requireUserId()
            val alreadyIn = playlist.reelIds.contains(reel.id)
            val nextIds = if (alreadyIn) {
                playlist.reelIds.filterNot { it == reel.id }
            } else {
                (listOf(reel.id) + playlist.reelIds).distinct().take(200)
            }
            val nextCover = when {
                alreadyIn && playlist.coverMediaData == reel.mediaData -> ""
                playlist.coverMediaData.isBlank() && !alreadyIn -> reel.mediaData.take(340_000)
                else -> playlist.coverMediaData.take(340_000)
            }
            db.collection("userProfiles").document(uid).collection("playlists").document(playlist.id)
                .update(
                    mapOf(
                        "reelIds" to nextIds,
                        "coverMediaData" to nextCover,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(!alreadyIn)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> {
        val path = "userProfiles/playlists/$playlistId"
        return try {
            val uid = requireUserId()
            db.collection("userProfiles").document(uid).collection("playlists").document(playlistId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- YOUR ACTIVITY: WATCHED HISTORY (REELS/VIDEOS ONLY), LIKED, COMMENTS ---

    fun observeWatchedHistory(userId: String): Flow<List<WatchedHistoryItem>> = flow {
        emitAll(
            db.collection("userProfiles")
                .document(userId)
                .collection("watchedHistory")
                .snapshots()
                .map { snap ->
                    snap.documents
                        .mapNotNull {
                            it.toObject(
                                WatchedHistoryItem::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }
                        .filter { it.mediaType == "reel" || it.mediaType == "video" }
                        .sortedByDescending { it.watchedAtMs }
                }
                .logFirestoreErrors(OperationType.LIST, "userProfiles/$userId/watchedHistory", userId)
        )
    }

    suspend fun recordWatchHistory(post: Post) {
        if (post.mediaType != "reel" && post.mediaType != "video") return
        val uid = auth.currentUser?.uid ?: return
        val path = "userProfiles/$uid/watchedHistory/${post.id}"
        try {
            db.collection("userProfiles").document(uid).collection("watchedHistory").document(post.id)
                .set(
                    mapOf(
                        "userId" to uid,
                        "postId" to post.id,
                        "mediaType" to post.mediaType,
                        "watchedAtMs" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    fun observeMyLikedPostIds(userId: String): Flow<List<LikedPostEntry>> = flow {
        emitAll(
            db.collection("userProfiles")
                .document(userId)
                .collection("likedPosts")
                .snapshots()
                .map { snap ->
                    snap.documents
                        .mapNotNull {
                            it.toObject(
                                LikedPostEntry::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "userProfiles/$userId/likedPosts", userId)
        )
    }

    fun observeMyCommentEntries(userId: String): Flow<List<UserCommentEntry>> = flow {
        emitAll(
            db.collection("userProfiles")
                .document(userId)
                .collection("myComments")
                .snapshots()
                .map { snap ->
                    snap.documents
                        .mapNotNull {
                            it.toObject(
                                UserCommentEntry::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, "userProfiles/$userId/myComments", userId)
        )
    }

    // --- ACTIVE SESSIONS ("WHERE YOU'RE LOGGED IN") ---

    fun observeActiveSessions(userId: String): Flow<List<ActiveSession>> = flow {
        emitAll(
            db.collection("userProfiles")
                .document(userId)
                .collection("sessions")
                .snapshots()
                .map { snap ->
                    snap.documents
                        .mapNotNull {
                            it.toObject(
                                ActiveSession::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }
                        .sortedByDescending { it.lastActiveAtMs }
                }
                .logFirestoreErrors(OperationType.LIST, "userProfiles/$userId/sessions", userId)
        )
    }

    suspend fun upsertCurrentSession(sessionId: String, deviceName: String, osVersion: String) {
        val uid = auth.currentUser?.uid ?: return
        val cleanSessionId = sessionId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        if (cleanSessionId.isBlank()) return
        val path = "userProfiles/$uid/sessions/$cleanSessionId"
        try {
            db.collection("userProfiles").document(uid).collection("sessions").document(cleanSessionId)
                .set(
                    mapOf(
                        "userId" to uid,
                        "sessionId" to cleanSessionId,
                        "deviceName" to deviceName.take(100),
                        "osVersion" to osVersion.take(40),
                        "lastActiveAtMs" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    suspend fun removeSession(sessionId: String): Result<Unit> {
        val path = "userProfiles/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            db.collection("userProfiles").document(uid).collection("sessions").document(sessionId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun refreshPublicPostsServer(): Result<Unit> {
        val path = "posts"
        return try {
            requireUserId()
            db.collection("posts")
                .whereEqualTo("visibility", "public")
                .get(com.google.firebase.firestore.Source.SERVER)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    private suspend fun queueCloudinaryDelete(url: String, uid: String) {
        if (url.isBlank() || uid.isBlank()) return
        val asset = CloudinaryUploader.parseAssetFromUrl(url) ?: return
        try {
            val jobRef = db.collection("cloudinaryDeleteQueue").document()
            jobRef.set(
                mapOf(
                    "userId" to uid,
                    "url" to url.take(2048),
                    "publicId" to asset.publicId.take(512),
                    "resourceType" to asset.resourceType,
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("TuraburaneRepo", "Unable to queue Cloudinary delete for ${asset.publicId}: ${e.message}")
        }
    }

    /**
     * Cascading account deletion: deletes user's database records (posts, stories, profile,
     * subcollections, username handle, note), queues Cloudinary media assets for server-side
     * cleanup, and deletes the Firebase Auth account.
     */
    suspend fun deleteMyAccount(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
        val uid = user.uid
        return try {
            // 1. Capture profile avatar & username before deleting profile doc
            val profileRef = db.collection("userProfiles").document(uid)
            val profileSnap = runCatching { profileRef.get().await() }.getOrNull()
            val avatarUrl = profileSnap?.getString("avatarData").orEmpty()
            val username = profileSnap?.getString("username").orEmpty().lowercase()
            queueCloudinaryDelete(avatarUrl, uid)

            // 2. Delete all posts by this user & queue their Cloudinary media
            val postsSnap = runCatching {
                db.collection("posts").whereEqualTo("authorId", uid).get().await()
            }.getOrNull()
            postsSnap?.documents?.forEach { doc ->
                queueCloudinaryDelete(doc.getString("mediaData").orEmpty(), uid)
                queueCloudinaryDelete(doc.getString("videoData").orEmpty(), uid)
                val extras = doc.get("extraMedia") as? List<*>
                extras?.forEach { entry ->
                    if (entry is String) queueCloudinaryDelete(entry, uid)
                }
                runCatching { doc.reference.delete().await() }
            }

            // 3. Delete all stories by this user & queue their Cloudinary media
            val storiesSnap = runCatching {
                db.collection("stories").whereEqualTo("authorId", uid).get().await()
            }.getOrNull()
            storiesSnap?.documents?.forEach { doc ->
                queueCloudinaryDelete(doc.getString("mediaData").orEmpty(), uid)
                queueCloudinaryDelete(doc.getString("videoData").orEmpty(), uid)
                runCatching { doc.reference.delete().await() }
            }

            // 4. Delete user's note
            runCatching { db.collection("notes").document(uid).delete().await() }

            // 5. Delete owner subcollections under userProfiles/{uid}
            val subcollections = listOf(
                "highlights", "playlists", "reups", "savedPosts",
                "watchedHistory", "likedPosts", "myComments",
                "sessions", "notifications", "following"
            )
            subcollections.forEach { sub ->
                val snap = runCatching { profileRef.collection(sub).get().await() }.getOrNull()
                snap?.documents?.forEach { doc ->
                    if (sub == "highlights") {
                        queueCloudinaryDelete(doc.getString("coverMediaData").orEmpty(), uid)
                        queueCloudinaryDelete(doc.getString("storyMediaData").orEmpty(), uid)
                    } else if (sub == "playlists") {
                        queueCloudinaryDelete(doc.getString("coverMediaData").orEmpty(), uid)
                    }
                    runCatching { doc.reference.delete().await() }
                }
            }

            // 6. Delete username lookup doc, public profile doc, and private user doc
            if (username.isNotBlank()) {
                runCatching { db.collection("usernames").document(username).delete().await() }
            }
            runCatching { profileRef.delete().await() }
            runCatching { db.collection("users").document(uid).delete().await() }

            // 7. Delete Firebase Auth account
            user.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) {
            Result.failure(
                IllegalStateException("For security, please sign out and sign back in before deleting your account.")
            )
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }
}
