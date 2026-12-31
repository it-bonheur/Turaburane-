package com.example.calls

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CallActionType {
    ACCEPT,
    DECLINE,
    HANGUP,
    TOGGLE_MUTE,
    OPEN_CALL
}

data class CallNotificationAction(
    val type: CallActionType,
    val callId: String,
    val nonce: Long = System.nanoTime()
)

data class ActiveCallPiPInfo(
    val callId: String,
    val peerName: String,
    val isVideo: Boolean,
    val isAccepted: Boolean
)

/**
 * Process-wide bridge between external Android CallStyle notification actions,
 * the foreground VoIP service, Activity Picture-in-Picture mode, and Compose CallScreen.
 */
object CallStateBridge {
    private val _actions = MutableSharedFlow<CallNotificationAction>(extraBufferCapacity = 16)
    val actions: SharedFlow<CallNotificationAction> = _actions.asSharedFlow()

    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

    private val _isCallMinimized = MutableStateFlow(false)
    val isCallMinimized: StateFlow<Boolean> = _isCallMinimized.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _pipInfo = MutableStateFlow<ActiveCallPiPInfo?>(null)
    val pipInfo: StateFlow<ActiveCallPiPInfo?> = _pipInfo.asStateFlow()

    fun emitAction(type: CallActionType, callId: String) {
        _actions.tryEmit(CallNotificationAction(type = type, callId = callId))
    }

    fun setInPipMode(inPip: Boolean) {
        _isInPipMode.value = inPip
    }

    fun setCallMinimized(minimized: Boolean) {
        _isCallMinimized.value = minimized
    }

    fun setMuted(muted: Boolean) {
        _isMuted.value = muted
    }

    fun setActiveCallInfo(info: ActiveCallPiPInfo?) {
        _pipInfo.value = info
        if (info == null) {
            _isCallMinimized.value = false
            _isMuted.value = false
        }
    }
}
