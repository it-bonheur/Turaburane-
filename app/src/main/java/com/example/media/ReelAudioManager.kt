package com.example.media

import android.content.Context
import android.net.Uri
import com.example.data.MediaUtils
import com.example.data.Post
import com.example.data.YouTubeTrackSelection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveReelAudio(
    val postId: String,
    val title: String,
    val artist: String,
    val thumbnail: String,
    val authorUsername: String,
    val isPlaying: Boolean,
    val isMuted: Boolean,
    val isYouTube: Boolean,
    val isLoading: Boolean = false,
    val videoUri: Uri? = null,
    val musicTrack: YouTubeTrackSelection? = null
)

/**
 * Process-wide coordinator for Reel "Play as audio" mode so both the Compose UI
 * (Reels screen + floating mini-player) and ReelAudioService stay in sync.
 */
object ReelAudioManager {

    private val _activeAudio = MutableStateFlow<ActiveReelAudio?>(null)
    val activeAudio: StateFlow<ActiveReelAudio?> = _activeAudio.asStateFlow()

    fun startForReel(context: Context, reel: Post, startMuted: Boolean = false): Boolean {
        val music = reel.musicSelection()
        val videoUri = if (music == null) {
            MediaUtils.resolvePlayableVideoUri(context, reel.videoData, reel.localVideoUri)
        } else {
            null
        }
        if (music == null && videoUri == null) return false

        val title = when {
            music != null && music.title.isNotBlank() -> music.title
            reel.audioTrack.isNotBlank() -> reel.audioTrack
            reel.caption.isNotBlank() -> reel.caption.take(48)
            else -> "Reel audio"
        }
        val artist = when {
            music != null && music.artist.isNotBlank() -> music.artist
            else -> "@${reel.authorUsername}"
        }
        val thumbnail = when {
            music != null && music.thumbnailUrl.isNotBlank() -> music.thumbnailUrl
            reel.mediaData.isNotBlank() -> reel.mediaData
            else -> reel.authorAvatar
        }

        val session = ActiveReelAudio(
            postId = reel.id,
            title = title,
            artist = artist,
            thumbnail = thumbnail,
            authorUsername = reel.authorUsername,
            isPlaying = true,
            isMuted = startMuted,
            isYouTube = music != null,
            isLoading = music == null,
            videoUri = videoUri,
            musicTrack = music
        )
        _activeAudio.value = session
        ReelAudioService.start(
            context = context,
            title = title,
            artist = artist,
            videoUri = videoUri,
            isMuted = startMuted,
            isYouTube = music != null,
            artwork = thumbnail
        )
        return true
    }

    fun togglePlayPause(context: Context) {
        val current = _activeAudio.value ?: return
        val nextPlaying = !current.isPlaying
        _activeAudio.value = current.copy(isPlaying = nextPlaying)
        ReelAudioService.setPlaying(context, nextPlaying)
    }

    fun setPlaying(context: Context, playing: Boolean) {
        val current = _activeAudio.value ?: return
        if (current.isPlaying == playing) return
        _activeAudio.value = current.copy(isPlaying = playing)
        ReelAudioService.setPlaying(context, playing)
    }

    fun toggleMute(context: Context) {
        val current = _activeAudio.value ?: return
        val nextMuted = !current.isMuted
        _activeAudio.value = current.copy(isMuted = nextMuted)
        ReelAudioService.setMuted(context, nextMuted)
    }

    fun setMuted(context: Context, muted: Boolean) {
        val current = _activeAudio.value ?: return
        if (current.isMuted == muted) return
        _activeAudio.value = current.copy(isMuted = muted)
        ReelAudioService.setMuted(context, muted)
    }

    fun stop(context: Context) {
        _activeAudio.value = null
        ReelAudioService.stop(context)
    }

    fun syncFromService(isPlaying: Boolean) {
        val current = _activeAudio.value ?: return
        _activeAudio.value = current.copy(isPlaying = isPlaying)
    }

    fun syncMuteFromService(isMuted: Boolean) {
        val current = _activeAudio.value ?: return
        _activeAudio.value = current.copy(isMuted = isMuted)
    }

    fun syncLoadingFromService(isLoading: Boolean) {
        val current = _activeAudio.value ?: return
        _activeAudio.value = current.copy(isLoading = isLoading)
    }

    fun clearFromService() {
        _activeAudio.value = null
    }
}
