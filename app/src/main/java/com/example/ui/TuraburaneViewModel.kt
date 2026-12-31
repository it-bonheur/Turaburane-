package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveSession
import com.example.data.BadgePlan
import com.example.data.BadgeSubscription
import com.example.data.CallSession
import com.example.data.ChatMessage
import com.example.data.Comment
import com.example.data.Conversation
import com.example.data.IceCandidateDoc
import com.example.data.LikedPostEntry
import com.example.data.MainTab
import com.example.data.MediaUtils
import com.example.data.MurabureGroup
import com.example.data.MurabureMessage
import com.example.data.NotificationItem
import com.example.data.OverlayScreen
import com.example.data.Post
import com.example.data.ReelPlaylist
import com.example.data.Story
import com.example.data.StoryHighlight
import com.example.data.TuraburaneRepository
import com.example.data.UiState
import com.example.data.UserCommentEntry
import com.example.data.UserNote
import com.example.data.UserProfile
import com.example.data.WatchedHistoryItem
import com.example.data.YouTubeTrackSelection
import com.example.data.userFriendlyMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class TuraburaneViewModel(
    private val repository: TuraburaneRepository,
    val currentUserId: String,
    private val currentUserEmail: String,
    private val initialDisplayName: String,
    private val initialPhotoUrl: String
) : ViewModel() {

    private val _activeTab = MutableStateFlow(MainTab.HOME)
    val activeTab: StateFlow<MainTab> = _activeTab.asStateFlow()

    private val _overlayStack = MutableStateFlow<List<OverlayScreen>>(emptyList())
    val currentOverlay: StateFlow<OverlayScreen> = _overlayStack
        .map { it.lastOrNull() ?: OverlayScreen.None }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), OverlayScreen.None)

    private val _darkThemeOverride = MutableStateFlow<Boolean?>(null)
    val darkThemeOverride: StateFlow<Boolean?> = _darkThemeOverride.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    private val _likedPostIds = MutableStateFlow<Set<String>>(emptySet())
    val likedPostIds: StateFlow<Set<String>> = _likedPostIds.asStateFlow()

    private val _seenStoryIds = MutableStateFlow<Set<String>>(emptySet())
    val seenStoryIds: StateFlow<Set<String>> = _seenStoryIds.asStateFlow()

    private val _isPublishing = MutableStateFlow(false)
    val isPublishing: StateFlow<Boolean> = _isPublishing.asStateFlow()

    private val _publishError = MutableStateFlow<String?>(null)
    val publishError: StateFlow<String?> = _publishError.asStateFlow()

    private val _activeCommentPostId = MutableStateFlow<String?>(null)
    val activeCommentPostId: StateFlow<String?> = _activeCommentPostId.asStateFlow()

    private val _activeChatId = MutableStateFlow<String?>(null)
    private val _activeChatIsGroup = MutableStateFlow(false)
    private val _activeMurabureGroupId = MutableStateFlow<String?>(null)
    private val _activeFollowListUserId = MutableStateFlow<String?>(null)
    private val _activeHighlightUserId = MutableStateFlow(currentUserId)

    private fun <T> Flow<T>.toUiState(tag: String, fallbackError: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "$tag stream error", root)
                emit(UiState.Error(root.userFriendlyMessage(fallbackError)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val profilesState: StateFlow<UiState<List<UserProfile>>> =
        repository.observeProfiles(currentUserId)
            .toUiState("profiles", "Unable to load profiles right now.")

    val postsState: StateFlow<UiState<List<Post>>> =
        repository.observePosts(currentUserId)
            .toUiState("posts", "Unable to load feed right now.")

    val storiesState: StateFlow<UiState<List<Story>>> =
        repository.observeStories(currentUserId)
            .toUiState("stories", "Unable to load stories right now.")

    val notesState: StateFlow<UiState<List<UserNote>>> =
        repository.observeNotes(currentUserId)
            .toUiState("notes", "Unable to load notes right now.")

    val myHighlightsState: StateFlow<List<StoryHighlight>> =
        repository.observeHighlights(currentUserId, currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val activeProfileHighlightsState: StateFlow<List<StoryHighlight>> =
        _activeHighlightUserId
            .flatMapLatest { uid ->
                if (uid.isBlank()) flowOf(emptyList())
                else repository.observeHighlights(uid, currentUserId)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val followingIds: StateFlow<Set<String>> =
        repository.observeFollowingIds(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val myFollowerIds: StateFlow<Set<String>> =
        repository.observeFollowerIds(currentUserId, currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val badgeSubscriptionsState: StateFlow<List<BadgeSubscription>> =
        repository.observeMyBadgeSubscriptions(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val savedPostIds: StateFlow<Set<String>> =
        repository.observeSavedPostIds(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val myReupIds: StateFlow<Set<String>> =
        repository.observeReupIds(currentUserId, currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val activeProfileReupIds: StateFlow<Set<String>> =
        _activeHighlightUserId
            .flatMapLatest { uid ->
                if (uid.isBlank()) flowOf(emptySet())
                else repository.observeReupIds(uid, currentUserId)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val myPlaylists: StateFlow<List<ReelPlaylist>> =
        repository.observePlaylists(currentUserId, currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val activeProfilePlaylists: StateFlow<List<ReelPlaylist>> =
        _activeHighlightUserId
            .flatMapLatest { uid ->
                if (uid.isBlank()) flowOf(emptyList())
                else repository.observePlaylists(uid, currentUserId)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val watchedHistory: StateFlow<List<WatchedHistoryItem>> =
        repository.observeWatchedHistory(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val myLikedPostEntries: StateFlow<List<LikedPostEntry>> =
        repository.observeMyLikedPostIds(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val myCommentEntries: StateFlow<List<UserCommentEntry>> =
        repository.observeMyCommentEntries(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val activeSessions: StateFlow<List<ActiveSession>> =
        repository.observeActiveSessions(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _isRefreshingFeed = MutableStateFlow(false)
    val isRefreshingFeed: StateFlow<Boolean> = _isRefreshingFeed.asStateFlow()

    private val _feedRefreshSeed = MutableStateFlow(System.currentTimeMillis())
    val feedRefreshSeed: StateFlow<Long> = _feedRefreshSeed.asStateFlow()

    val notificationsState: StateFlow<UiState<List<NotificationItem>>> =
        repository.observeNotifications(currentUserId)
            .toUiState("notifications", "Unable to load activity.")

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId)
            .toUiState("conversations", "Unable to load messages.")

    val activeCommentsState: StateFlow<UiState<List<Comment>>> =
        _activeCommentPostId
            .flatMapLatest { postId ->
                if (postId.isNullOrBlank()) flowOf(emptyList())
                else repository.observeComments(postId, currentUserId)
            }
            .toUiState("comments", "Unable to load comments.")

    val activeMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        kotlinx.coroutines.flow.combine(_activeChatId, _activeChatIsGroup) { convId, isGroup ->
            convId to isGroup
        }.flatMapLatest { (convId, isGroup) ->
            if (convId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMessages(convId, currentUserId, isGroup = isGroup)
        }.toUiState("messages", "Unable to load chat messages.")

    val murabureGroupsState: StateFlow<UiState<List<MurabureGroup>>> =
        repository.observeMurabureGroups(currentUserId)
            .toUiState("murabureGroups", "Unable to load Murabure groups.")

    val activeMurabureMessagesState: StateFlow<UiState<List<MurabureMessage>>> =
        _activeMurabureGroupId
            .flatMapLatest { gid ->
                if (gid.isNullOrBlank()) flowOf(emptyList())
                else repository.observeMurabureMessages(gid, currentUserId)
            }
            .toUiState("murabureMessages", "Unable to load anonymous messages.")

    private val _dismissedCallIds = MutableStateFlow<Set<String>>(emptySet())
    private val _activeCallId = MutableStateFlow<String?>(null)

    val userCallsState: StateFlow<List<CallSession>> =
        repository.observeUserCalls(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "calls stream error", firestoreError ?: error)
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeCall: StateFlow<CallSession?> =
        kotlinx.coroutines.flow.combine(userCallsState, _activeCallId, _dismissedCallIds) { calls, activeId, dismissed ->
            if (activeId == null) return@combine null
            calls.firstOrNull { (it.callId == activeId || it.id == activeId) && !dismissed.contains(it.callId.ifBlank { it.id }) }
                ?.takeIf { it.status == "ringing" || it.status == "accepted" }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val incomingCall: StateFlow<CallSession?> =
        kotlinx.coroutines.flow.combine(userCallsState, _activeCallId, _dismissedCallIds) { calls, activeId, dismissed ->
            val now = System.currentTimeMillis()
            calls.firstOrNull { call ->
                val cid = call.callId.ifBlank { call.id }
                val ageMs = call.createdAt?.toDate()?.time?.let { now - it } ?: 0L
                call.calleeId == currentUserId &&
                    call.status == "ringing" &&
                    ageMs < 90_000L &&
                    cid != activeId &&
                    !dismissed.contains(cid)
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val remoteIceCandidates: StateFlow<List<IceCandidateDoc>> =
        activeCall
            .flatMapLatest { call ->
                if (call == null) {
                    flowOf(emptyList())
                } else {
                    val cid = call.callId.ifBlank { call.id }
                    val remoteCollection = if (call.isCaller(currentUserId)) "answerCandidates" else "offerCandidates"
                    repository.observeIceCandidates(cid, remoteCollection, currentUserId)
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "ICE candidate stream error", firestoreError ?: error)
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeFollowerIds: StateFlow<Set<String>> =
        _activeFollowListUserId
            .flatMapLatest { uid ->
                if (uid.isNullOrBlank()) flowOf(emptySet())
                else repository.observeFollowerIds(uid, currentUserId)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val activeFollowingIdsForUser: StateFlow<Set<String>> =
        _activeFollowListUserId
            .flatMapLatest { uid ->
                if (uid.isNullOrBlank()) flowOf(emptySet())
                else repository.observeFollowingIds(uid)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    private val _bootstrapProfile = MutableStateFlow<UserProfile?>(null)

    init {
        viewModelScope.launch {
            repository.ensureUserInitialized(
                uid = currentUserId,
                email = currentUserEmail,
                displayName = initialDisplayName,
                photoUrl = initialPhotoUrl
            ).onSuccess { profile ->
                _bootstrapProfile.value = profile
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.userFriendlyMessage("Unable to initialize your profile."))
            }
        }

        viewModelScope.launch {
            postsState.collect { state ->
                if (state is UiState.Success && state.data.isNotEmpty()) {
                    val liked = repository.fetchLikedPostIds(state.data.map { it.id }, currentUserId)
                    _likedPostIds.value = liked
                }
            }
        }
    }

    fun myProfile(profiles: List<UserProfile>): UserProfile {
        val resolved = profiles.firstOrNull { it.userId == currentUserId }
            ?: _bootstrapProfile.value
            ?: UserProfile(
                id = currentUserId,
                userId = currentUserId,
                username = MediaUtils.sanitizeUsername(initialDisplayName, currentUserEmail),
                displayName = initialDisplayName.ifBlank { "Member" },
                avatarData = initialPhotoUrl
            )
        return if (resolved.avatarData.isBlank() && initialPhotoUrl.isNotBlank()) {
            resolved.copy(avatarData = initialPhotoUrl)
        } else {
            resolved
        }
    }

    fun clearPublishError() {
        _publishError.value = null
    }

    fun selectTab(tab: MainTab) {
        _overlayStack.value = emptyList()
        _activeTab.value = tab
    }

    fun pushOverlay(screen: OverlayScreen) {
        if (screen is OverlayScreen.Chat) {
            _activeChatIsGroup.value = false
            _activeChatId.value = MediaUtils.deterministicConversationId(currentUserId, screen.otherUserId)
        }
        if (screen is OverlayScreen.GroupChat) {
            _activeChatIsGroup.value = true
            _activeChatId.value = screen.conversationId
        }
        if (screen is OverlayScreen.MurabureChat) {
            _activeMurabureGroupId.value = screen.groupId
        }
        if (screen is OverlayScreen.FollowList) {
            _activeFollowListUserId.value = screen.userId
        }
        if (screen is OverlayScreen.UserProfileDetail) {
            _activeHighlightUserId.value = screen.userId
        }
        _overlayStack.update { it + screen }
    }

    fun popOverlay() {
        _overlayStack.update { stack ->
            if (stack.isNotEmpty()) stack.dropLast(1) else emptyList()
        }
    }

    fun toggleDarkTheme(currentSystemDark: Boolean) {
        val current = _darkThemeOverride.value ?: currentSystemDark
        _darkThemeOverride.value = !current
    }

    fun openComments(postId: String) {
        _activeCommentPostId.value = postId
    }

    fun closeComments() {
        _activeCommentPostId.value = null
    }

    fun restoreSeenStories(ids: Set<String>) {
        if (ids.isEmpty()) return
        _seenStoryIds.update { it + ids }
    }

    fun markStorySeen(storyId: String) {
        _seenStoryIds.update { it + storyId }
    }

    fun toggleLike(post: Post, actor: UserProfile) {
        val currentlyLiked = _likedPostIds.value.contains(post.id)
        _likedPostIds.update { if (currentlyLiked) it - post.id else it + post.id }
        viewModelScope.launch {
            repository.toggleLike(post, actor, currentlyLiked)
                .onFailure { err ->
                    _likedPostIds.update { if (currentlyLiked) it + post.id else it - post.id }
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not update like."))
                }
        }
    }

    fun toggleSave(postId: String) {
        val currentlySaved = savedPostIds.value.contains(postId)
        viewModelScope.launch {
            repository.toggleSavePost(postId, currentlySaved)
                .onSuccess { saved ->
                    _snackbarEvents.tryEmit(if (saved) "Saved to collection" else "Removed from saved")
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not update bookmark."))
                }
        }
    }

    fun toggleFollow(targetUserId: String, actor: UserProfile) {
        val currentlyFollowing = followingIds.value.contains(targetUserId)
        viewModelScope.launch {
            repository.toggleFollow(targetUserId, actor, currentlyFollowing)
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not update follow status."))
                }
        }
    }

    fun addComment(post: Post, actor: UserProfile, text: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.addComment(post, actor, text)
                .onSuccess { onSuccess() }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not post comment."))
                }
        }
    }

    fun deleteComment(postId: String, comment: Comment) {
        viewModelScope.launch {
            repository.deleteComment(postId, comment)
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not delete comment."))
                }
        }
    }

    fun publishPost(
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
        music: com.example.data.YouTubeTrackSelection? = null,
        onComplete: () -> Unit
    ) {
        if (_isPublishing.value) return
        _isPublishing.value = true
        _publishError.value = null
        viewModelScope.launch {
            repository.createPost(
                author = author,
                mediaData = mediaData,
                mediaType = mediaType,
                caption = caption,
                location = location,
                category = category,
                audioTrack = audioTrack,
                filterName = filterName,
                videoData = videoData,
                localVideoUri = localVideoUri,
                videoDurationMs = videoDurationMs,
                extraMedia = extraMedia,
                music = music
            ).onSuccess {
                val label = when (mediaType) {
                    "reel" -> "Reel shared!"
                    "video" -> "Video shared!"
                    "carousel" -> "Carousel shared!"
                    else -> "Post shared!"
                }
                _snackbarEvents.tryEmit(label)
                _activeTab.value = MainTab.HOME
                if (mediaType == "reel") {
                    _overlayStack.value = listOf(OverlayScreen.Reels())
                }
                onComplete()
            }.onFailure { err ->
                val msg = err.userFriendlyMessage("Failed to publish. Please try again.")
                _publishError.value = msg
                _snackbarEvents.tryEmit(msg)
            }
            _isPublishing.value = false
        }
    }

    fun editPost(
        postId: String,
        caption: String,
        location: String,
        category: String,
        audioTrack: String,
        filterName: String,
        music: YouTubeTrackSelection? = null,
        updateMusic: Boolean = false,
        onDone: () -> Unit
    ) {
        if (_isPublishing.value) return
        _isPublishing.value = true
        viewModelScope.launch {
            repository.editPost(
                postId = postId,
                caption = caption,
                location = location,
                category = category,
                audioTrack = audioTrack,
                filterName = filterName,
                music = music,
                updateMusic = updateMusic
            ).onSuccess {
                _snackbarEvents.tryEmit("Post updated!")
                onDone()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not update post."))
            }
            _isPublishing.value = false
        }
    }

    fun publishStory(
        author: UserProfile,
        mediaData: String,
        caption: String,
        filterName: String,
        mediaType: String = "photo",
        videoData: String = "",
        localVideoUri: String = "",
        videoDurationMs: Long = 0L,
        music: com.example.data.YouTubeTrackSelection? = null,
        onComplete: () -> Unit
    ) {
        if (_isPublishing.value) return
        _isPublishing.value = true
        _publishError.value = null
        viewModelScope.launch {
            repository.createStory(
                author = author,
                mediaData = mediaData,
                caption = caption,
                filterName = filterName,
                mediaType = mediaType,
                videoData = videoData,
                localVideoUri = localVideoUri,
                videoDurationMs = videoDurationMs,
                music = music
            ).onSuccess {
                _snackbarEvents.tryEmit("Story shared for 24 hours!")
                _activeTab.value = MainTab.HOME
                onComplete()
            }.onFailure { err ->
                val msg = err.userFriendlyMessage("Failed to share story.")
                _publishError.value = msg
                _snackbarEvents.tryEmit(msg)
            }
            _isPublishing.value = false
        }
    }

    fun deletePost(post: Post, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deletePost(post)
                .onSuccess {
                    _snackbarEvents.tryEmit("Post deleted")
                    onDeleted()
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not delete post."))
                }
        }
    }

    fun deleteStory(story: Story, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteStory(story)
                .onSuccess {
                    _snackbarEvents.tryEmit("Story deleted")
                    onDeleted()
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not delete story."))
                }
        }
    }

    fun likeStory(story: Story, actor: UserProfile) {
        viewModelScope.launch {
            repository.sendStoryLike(story, actor)
                .onSuccess { _snackbarEvents.tryEmit("Sent heart to story") }
        }
    }

    fun saveNote(author: UserProfile, text: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveNote(author, text)
                .onSuccess {
                    _snackbarEvents.tryEmit("Note updated for 24h")
                    onDone()
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not share note."))
                }
        }
    }

    fun deleteNote(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteNote()
                .onSuccess {
                    _snackbarEvents.tryEmit("Note deleted")
                    onDone()
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not delete note."))
                }
        }
    }

    fun addHighlight(
        title: String,
        coverMediaData: String,
        storyMediaData: String,
        storyCaption: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.addHighlight(title, coverMediaData, storyMediaData, storyCaption)
                .onSuccess {
                    _snackbarEvents.tryEmit("Added to Highlights")
                    onDone()
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not save highlight."))
                }
        }
    }

    fun deleteHighlight(highlightId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteHighlight(highlightId)
                .onSuccess {
                    _snackbarEvents.tryEmit("Highlight removed")
                    onDone()
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not remove highlight."))
                }
        }
    }

    fun updateProfile(
        username: String,
        displayName: String,
        bio: String,
        website: String,
        avatarData: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            repository.updateProfile(username, displayName, bio, website, avatarData)
                .onSuccess {
                    _snackbarEvents.tryEmit("Profile updated")
                    onDone()
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not update profile."))
                }
        }
    }

    fun sendMessage(
        sender: UserProfile,
        otherUserId: String,
        otherUsername: String,
        otherAvatar: String,
        text: String,
        sharedPostId: String = "",
        sharedAuthorId: String = "",
        sharedLabel: String = "post",
        attachment: com.example.data.ChatAttachmentPayload? = null,
        onSent: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.sendDirectMessage(
                sender = sender,
                otherUserId = otherUserId,
                otherUsername = otherUsername,
                otherAvatar = otherAvatar,
                text = text,
                sharedPostId = sharedPostId,
                sharedAuthorId = sharedAuthorId,
                sharedLabel = sharedLabel,
                attachment = attachment
            ).onSuccess {
                onSent()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not send message."))
            }
        }
    }

    fun deleteMessage(otherUserId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteDirectMessage(otherUserId, messageId)
                .onSuccess {
                    _snackbarEvents.tryEmit("Message unsent")
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not unsend message."))
                }
        }
    }

    fun setChatTyping(otherUserId: String, isTyping: Boolean) {
        viewModelScope.launch {
            repository.setConversationTyping(otherUserId, isTyping)
        }
    }

    fun markChatSeen(otherUserId: String) {
        viewModelScope.launch {
            repository.markConversationSeen(otherUserId)
        }
    }

    fun markChatUnread(otherUserId: String) {
        viewModelScope.launch {
            repository.markConversationUnread(otherUserId)
        }
    }

    fun createGroupChat(
        creator: UserProfile,
        members: List<UserProfile>,
        groupName: String,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            repository.createGroupConversation(creator, members, groupName)
                .onSuccess { convId -> onCreated(convId) }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not create group chat."))
                }
        }
    }

    fun sendGroupMessage(
        conversationId: String,
        sender: UserProfile,
        text: String,
        sharedPostId: String = "",
        attachment: com.example.data.ChatAttachmentPayload? = null
    ) {
        viewModelScope.launch {
            repository.sendGroupMessage(conversationId, sender, text, sharedPostId, attachment)
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not send message."))
                }
        }
    }

    fun renameGroupChat(conversationId: String, newName: String) {
        viewModelScope.launch {
            repository.updateGroupInfo(conversationId, newName)
                .onSuccess { _snackbarEvents.tryEmit("Group name updated") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not rename group.")) }
        }
    }

    fun addMembersToGroup(conversationId: String, newMembers: List<UserProfile>) {
        viewModelScope.launch {
            repository.addMembersToGroup(conversationId, newMembers)
                .onSuccess { _snackbarEvents.tryEmit("Members added") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not add members.")) }
        }
    }

    fun leaveOrRemoveGroupMember(conversationId: String, memberId: String, isSelf: Boolean, onLeft: () -> Unit = {}) {
        viewModelScope.launch {
            repository.removeMemberFromGroup(conversationId, memberId)
                .onSuccess {
                    _snackbarEvents.tryEmit(if (isSelf) "Left group" else "Member removed")
                    if (isSelf) onLeft()
                }
                .onFailure { err -> _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not update members.")) }
        }
    }

    fun deleteGroupMessage(conversationId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteGroupMessage(conversationId, messageId)
                .onSuccess { _snackbarEvents.tryEmit("Message unsent") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not unsend message.")) }
        }
    }

    fun createMurabureGroup(
        groupName: String,
        description: String,
        rawPassword: String,
        customReferralCode: String,
        creatorAlias: String,
        onCreated: (MurabureGroup) -> Unit
    ) {
        viewModelScope.launch {
            repository.createMurabureGroup(groupName, description, rawPassword, customReferralCode, creatorAlias)
                .onSuccess { group -> onCreated(group) }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not create Murabure group."))
                }
        }
    }

    fun joinMurabureByCode(
        code: String,
        password: String,
        alias: String,
        onJoined: (String) -> Unit,
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.joinMurabureByCode(code, password, alias)
                .onSuccess { gid -> onJoined(gid) }
                .onFailure { err ->
                    val msg = err.userFriendlyMessage("Could not join Murabure group.")
                    onError(msg)
                    _snackbarEvents.tryEmit(msg)
                }
        }
    }

    fun sendMurabureMessage(
        groupId: String,
        alias: String,
        color: Long,
        text: String,
        attachment: com.example.data.ChatAttachmentPayload? = null
    ) {
        viewModelScope.launch {
            repository.sendMurabureMessage(groupId, alias, color, text, attachment)
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not send anonymous message."))
                }
        }
    }

    fun updateMurabureSettings(
        group: MurabureGroup,
        newName: String,
        newDescription: String,
        newPassword: String?,
        clearPassword: Boolean,
        regenerateCode: Boolean,
        onUpdated: (MurabureGroup) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateMurabureSettings(group, newName, newDescription, newPassword, clearPassword, regenerateCode)
                .onSuccess { updated ->
                    _snackbarEvents.tryEmit("Murabure updated")
                    onUpdated(updated)
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not update Murabure."))
                }
        }
    }

    fun updateMurabureAlias(groupId: String, alias: String) {
        viewModelScope.launch {
            repository.updateMurabureAlias(groupId, alias)
                .onSuccess { _snackbarEvents.tryEmit("Anonymous alias updated") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not update alias.")) }
        }
    }

    fun leaveMurabureGroup(groupId: String, onLeft: () -> Unit) {
        viewModelScope.launch {
            repository.leaveMurabureGroup(groupId)
                .onSuccess {
                    _snackbarEvents.tryEmit("Left Murabure group")
                    onLeft()
                }
                .onFailure { err -> _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not leave group.")) }
        }
    }

    fun deleteMurabureGroup(group: MurabureGroup, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteMurabureGroup(group)
                .onSuccess {
                    _snackbarEvents.tryEmit("Murabure group deleted")
                    onDeleted()
                }
                .onFailure { err -> _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not delete group.")) }
        }
    }

    fun deleteMurabureMessage(groupId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteMurabureMessage(groupId, messageId)
                .onSuccess { _snackbarEvents.tryEmit("Message removed") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not remove message.")) }
        }
    }

    fun notifyShareToStory(recipientId: String, actor: UserProfile, postId: String, label: String) {
        if (recipientId.isBlank() || recipientId == actor.userId) return
        viewModelScope.launch {
            repository.notifyShare(
                recipientId = recipientId,
                actor = actor,
                postId = postId,
                message = "shared your $label to their story."
            )
        }
    }

    fun sendStoryReply(story: Story, actor: UserProfile, text: String, onSent: () -> Unit = {}) {
        viewModelScope.launch {
            repository.sendStoryReply(story, actor, text)
                .onSuccess {
                    _snackbarEvents.tryEmit("Reply sent")
                    onSent()
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not send reply."))
                }
        }
    }

    fun markNotificationsSeen(items: List<NotificationItem>) {
        val unseen = items.filter { !it.seen }
        if (unseen.isEmpty()) return
        viewModelScope.launch {
            unseen.take(20).forEach { item ->
                repository.markNotificationSeen(item.id)
            }
        }
    }

    fun startCall(
        caller: UserProfile,
        calleeId: String,
        calleeName: String,
        calleeAvatar: String,
        type: String
    ) {
        if (calleeId.isBlank() || calleeId == currentUserId) return
        viewModelScope.launch {
            repository.startCall(caller, calleeId, calleeName, calleeAvatar, type)
                .onSuccess { session ->
                    _activeCallId.value = session.callId
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not start call."))
                }
        }
    }

    fun openCallById(callId: String) {
        if (callId.isBlank()) return
        _activeCallId.value = callId
    }

    fun acceptCallById(callId: String) {
        if (callId.isBlank()) return
        val existing = userCallsState.value.firstOrNull { it.callId == callId || it.id == callId }
        if (existing != null) {
            acceptCall(existing)
        } else {
            _activeCallId.value = callId
            viewModelScope.launch {
                repository.updateCallStatus(
                    callId = callId,
                    status = "accepted",
                    answeredAtEpochMs = System.currentTimeMillis()
                )
            }
        }
    }

    fun declineCallById(callId: String, actor: UserProfile) {
        if (callId.isBlank()) return
        val existing = userCallsState.value.firstOrNull { it.callId == callId || it.id == callId }
        if (existing != null) {
            declineCall(existing, actor)
        } else {
            _dismissedCallIds.update { it + callId }
            if (_activeCallId.value == callId) _activeCallId.value = null
            viewModelScope.launch {
                repository.updateCallStatus(
                    callId = callId,
                    status = "declined",
                    endedAtEpochMs = System.currentTimeMillis()
                )
            }
        }
    }

    fun acceptCall(call: CallSession) {
        val cid = call.callId.ifBlank { call.id }
        _activeCallId.value = cid
        viewModelScope.launch {
            repository.updateCallStatus(
                callId = cid,
                status = "accepted",
                answeredAtEpochMs = System.currentTimeMillis()
            ).onFailure { err ->
                _snackbarEvents.tryEmit(err.userFriendlyMessage("Could not answer call."))
            }
        }
    }

    fun declineCall(call: CallSession, actor: UserProfile) {
        val cid = call.callId.ifBlank { call.id }
        _dismissedCallIds.update { it + cid }
        if (_activeCallId.value == cid) _activeCallId.value = null
        viewModelScope.launch {
            repository.updateCallStatus(
                callId = cid,
                status = "declined",
                endedAtEpochMs = System.currentTimeMillis()
            )
            val peerId = call.peerUserId(currentUserId)
            val peerName = call.peerName(currentUserId)
            val peerAvatar = call.peerAvatar(currentUserId)
            val label = if (call.isVideo()) "Declined video call" else "Declined audio call"
            repository.sendDirectMessage(
                sender = actor,
                otherUserId = peerId,
                otherUsername = peerName,
                otherAvatar = peerAvatar,
                text = label,
                emitNotification = false
            )
        }
    }

    fun endCall(call: CallSession, actor: UserProfile, durationSeconds: Long = 0L, wasMissed: Boolean = false) {
        val cid = call.callId.ifBlank { call.id }
        _dismissedCallIds.update { it + cid }
        if (_activeCallId.value == cid) _activeCallId.value = null
        val targetStatus = when {
            wasMissed -> "missed"
            call.status == "ringing" && call.callerId == currentUserId -> "missed"
            else -> "ended"
        }
        viewModelScope.launch {
            repository.updateCallStatus(
                callId = cid,
                status = targetStatus,
                endedAtEpochMs = System.currentTimeMillis()
            )
            val peerId = call.peerUserId(currentUserId)
            val peerName = call.peerName(currentUserId)
            val peerAvatar = call.peerAvatar(currentUserId)
            val kind = if (call.isVideo()) "video call" else "audio call"
            val summary = if (call.status == "accepted" || durationSeconds > 0L) {
                val mins = durationSeconds / 60L
                val secs = durationSeconds % 60L
                "${if (call.isVideo()) "Video call" else "Audio call"} · $mins:${secs.toString().padStart(2, '0')}"
            } else {
                "Missed $kind"
            }
            repository.sendDirectMessage(
                sender = actor,
                otherUserId = peerId,
                otherUsername = peerName,
                otherAvatar = peerAvatar,
                text = summary,
                emitNotification = targetStatus == "missed"
            )
        }
    }

    private var lastSyncedUsernameKey: String = ""

    fun syncMyUsernameLookup(username: String, email: String) {
        val cleanEmail = email.ifBlank { currentUserEmail }.trim().lowercase()
        val cleanUsername = username.trim().removePrefix("@").lowercase().replace(Regex("[^a-z0-9._]"), "")
        if (cleanEmail.length < 3 || cleanUsername.length !in 2..30) return
        val key = "$currentUserId|$cleanUsername|$cleanEmail"
        if (key == lastSyncedUsernameKey) return
        lastSyncedUsernameKey = key
        viewModelScope.launch {
            repository.syncUsernameLookup(
                uid = currentUserId,
                username = cleanUsername,
                email = cleanEmail
            )
        }
    }

    fun saveCallOffer(callId: String, sdp: String, type: String) {
        viewModelScope.launch {
            repository.setCallOffer(callId, sdp, type)
                .onFailure { err ->
                    Log.w(TAG, "Failed to save call offer", err)
                }
        }
    }

    fun saveCallAnswer(callId: String, sdp: String, type: String) {
        viewModelScope.launch {
            repository.setCallAnswer(callId, sdp, type)
                .onFailure { err ->
                    Log.w(TAG, "Failed to save call answer", err)
                }
        }
    }

    fun sendIceCandidate(call: CallSession, candidate: String, sdpMid: String, sdpMLineIndex: Int) {
        val cid = call.callId.ifBlank { call.id }
        val localCollection = if (call.isCaller(currentUserId)) "offerCandidates" else "answerCandidates"
        val participants = call.participantIds.ifEmpty {
            listOf(call.callerId, call.calleeId)
        }
        viewModelScope.launch {
            repository.addIceCandidate(
                callId = cid,
                collectionName = localCollection,
                participantIds = participants,
                candidate = candidate,
                sdpMid = sdpMid,
                sdpMLineIndex = sdpMLineIndex
            )
        }
    }

    fun submitBadgeSubscription(
        plan: BadgePlan,
        username: String,
        normalizedPhone: String,
        transactionRef: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isPublishing.value = true
            _publishError.value = null
            repository.submitBadgeSubscription(plan, username, normalizedPhone, transactionRef)
                .onSuccess {
                    _isPublishing.value = false
                    _snackbarEvents.tryEmit("Subscription request submitted for verification")
                    onSuccess()
                }
                .onFailure { err ->
                    _isPublishing.value = false
                    _snackbarEvents.tryEmit(err.message ?: "Could not submit subscription request")
                }
        }
    }

    fun setFreeVerifiedBadge(
        enabled: Boolean,
        username: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isPublishing.value = true
            _publishError.value = null
            repository.setFreeVerifiedBadge(enabled, username)
                .onSuccess {
                    _bootstrapProfile.value = _bootstrapProfile.value?.copy(isVerified = enabled)
                    _isPublishing.value = false
                    _snackbarEvents.tryEmit(
                        if (enabled) "Your free verified badge is now active!"
                        else "Verified badge cancelled"
                    )
                    onDone()
                }
                .onFailure { err ->
                    _isPublishing.value = false
                    _snackbarEvents.tryEmit(err.message ?: "Could not update verified badge")
                }
        }
    }

    fun cancelBadgeSubscription(subscriptionId: String) {
        viewModelScope.launch {
            repository.cancelBadgeSubscription(subscriptionId)
                .onSuccess {
                    _snackbarEvents.tryEmit("Verified badge cancelled")
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.message ?: "Could not cancel request")
                }
        }
    }

    fun showMessage(msg: String) {
        _snackbarEvents.tryEmit(msg)
    }

    fun refreshFeed() {
        if (_isRefreshingFeed.value) return
        viewModelScope.launch {
            _isRefreshingFeed.value = true
            try {
                repository.refreshPublicPostsServer()
                kotlinx.coroutines.delay(550L)
                _feedRefreshSeed.value = System.currentTimeMillis()
            } finally {
                _isRefreshingFeed.value = false
            }
        }
    }

    fun toggleReup(post: Post, actor: UserProfile) {
        val currentlyReupped = myReupIds.value.contains(post.id)
        viewModelScope.launch {
            repository.toggleReup(post, actor, currentlyReupped)
                .onSuccess { nowReupped ->
                    _snackbarEvents.tryEmit(
                        if (nowReupped) "Re-upped to your profile"
                        else "Re-up removed"
                    )
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.message ?: "Could not update Re-up")
                }
        }
    }

    fun createPlaylist(
        title: String,
        description: String,
        initialReel: Post? = null,
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.createPlaylist(title, description, initialReel)
                .onSuccess { id ->
                    _snackbarEvents.tryEmit(
                        if (initialReel != null) "Created playlist and added reel"
                        else "Playlist created"
                    )
                    onCreated(id)
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.message ?: "Could not create playlist")
                }
        }
    }

    fun updatePlaylist(playlistId: String, title: String, description: String) {
        viewModelScope.launch {
            repository.updatePlaylist(playlistId, title, description)
                .onSuccess { _snackbarEvents.tryEmit("Playlist updated") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.message ?: "Could not update playlist") }
        }
    }

    fun toggleReelInPlaylist(playlist: ReelPlaylist, reel: Post) {
        viewModelScope.launch {
            repository.toggleReelInPlaylist(playlist, reel)
                .onSuccess { added ->
                    _snackbarEvents.tryEmit(
                        if (added) "Added to ${playlist.title}"
                        else "Removed from ${playlist.title}"
                    )
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.message ?: "Could not update playlist")
                }
        }
    }

    fun deletePlaylist(playlistId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
                .onSuccess {
                    _snackbarEvents.tryEmit("Playlist deleted")
                    onDeleted()
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.message ?: "Could not delete playlist")
                }
        }
    }

    private val recentlyRecordedWatches = mutableMapOf<String, Long>()
    fun recordWatch(post: Post) {
        if (post.mediaType != "reel" && post.mediaType != "video") return
        val now = System.currentTimeMillis()
        val last = recentlyRecordedWatches[post.id] ?: 0L
        if (now - last < 30_000L) return
        recentlyRecordedWatches[post.id] = now
        viewModelScope.launch {
            repository.recordWatchHistory(post)
        }
    }

    fun registerCurrentSession(sessionId: String, deviceName: String, osVersion: String) {
        viewModelScope.launch {
            repository.upsertCurrentSession(sessionId, deviceName, osVersion)
        }
    }

    fun removeSession(sessionId: String) {
        viewModelScope.launch {
            repository.removeSession(sessionId)
                .onSuccess { _snackbarEvents.tryEmit("Logged out device session") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.message ?: "Could not remove session") }
        }
    }

    fun deleteAccount(
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            repository.deleteMyAccount()
                .onSuccess {
                    _snackbarEvents.tryEmit("Account deleted")
                    onSuccess()
                }
                .onFailure { err ->
                    val msg = err.userFriendlyMessage("Could not delete account.")
                    _snackbarEvents.tryEmit(msg)
                    onError(msg)
                }
        }
    }

    private companion object {
        const val TAG = "TuraburaneVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
