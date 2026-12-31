package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.calls.CallStateBridge
import com.example.calls.WebRtcCallEngine
import com.example.calls.WebRtcConnectionState
import com.example.data.CallSession
import com.example.data.IceCandidateDoc
import com.example.ui.components.UserAvatar
import com.example.ui.theme.HeartRed
import kotlinx.coroutines.delay
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

private val CallAcceptGreen = Color(0xFF22C55E)

@Composable
fun CallScreen(
    call: CallSession,
    currentUserId: String,
    myUsername: String,
    myAvatar: String,
    remoteIceCandidates: List<IceCandidateDoc> = emptyList(),
    isInPipMode: Boolean = false,
    isMinimized: Boolean = false,
    onMinimize: () -> Unit = {},
    onExpand: () -> Unit = {},
    onLocalOffer: (sdp: String, type: String) -> Unit = { _, _ -> },
    onLocalAnswer: (sdp: String, type: String) -> Unit = { _, _ -> },
    onLocalIceCandidate: (candidate: String, sdpMid: String, sdpMLineIndex: Int) -> Unit = { _, _, _ -> },
    onPermissionsUpdated: (hasAudio: Boolean, hasCamera: Boolean) -> Unit = { _, _ -> },
    onEndCall: (durationSeconds: Long, wasMissed: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    val latestOfferCb by rememberUpdatedState(onLocalOffer)
    val latestAnswerCb by rememberUpdatedState(onLocalAnswer)
    val latestIceCb by rememberUpdatedState(onLocalIceCandidate)
    val latestPermsCb by rememberUpdatedState(onPermissionsUpdated)

    val callId = call.callId.ifBlank { call.id }
    val isVideo = call.isVideo()
    val isCaller = call.isCaller(currentUserId)
    val peerName = call.peerName(currentUserId).ifBlank { "Member" }
    val peerAvatar = call.peerAvatar(currentUserId)
    val isSignalingAccepted = call.status == "accepted"

    val isMuted by CallStateBridge.isMuted.collectAsStateWithLifecycle()
    var isSpeakerOn by remember(callId) { mutableStateOf(isVideo) }
    var isCameraOn by remember(callId) { mutableStateOf(isVideo) }
    var elapsedSeconds by remember(callId) { mutableLongStateOf(0L) }
    var swapVideoViews by remember(callId) { mutableStateOf(false) }
    var pipOffsetX by remember(callId) { mutableFloatStateOf(0f) }
    var pipOffsetY by remember(callId) { mutableFloatStateOf(0f) }

    val requiredPermissions = remember(isVideo) {
        if (isVideo) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        else arrayOf(Manifest.permission.RECORD_AUDIO)
    }

    fun checkAudioGranted(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun checkCameraGranted(): Boolean =
        !isVideo || ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    var hasAudioPermission by remember(callId) { mutableStateOf(checkAudioGranted()) }
    var hasCameraPermission by remember(callId) { mutableStateOf(checkCameraGranted()) }
    var askedOnce by remember(callId) { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasAudioPermission = grants[Manifest.permission.RECORD_AUDIO] == true || checkAudioGranted()
        hasCameraPermission = !isVideo || grants[Manifest.permission.CAMERA] == true || checkCameraGranted()
    }

    val latestIsSpeakerOn by rememberUpdatedState(isSpeakerOn)

    // Re-check permissions & re-assert active call audio when user returns from Settings/other apps
    DisposableEffect(lifecycleOwner, callId, isVideo) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAudioPermission = checkAudioGranted()
                hasCameraPermission = checkCameraGranted()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(callId) {
        val missing = requiredPermissions.any {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing && !askedOnce) {
            askedOnce = true
            permissionLauncher.launch(requiredPermissions)
        }
    }

    val permissionsMissing = !hasAudioPermission || (isVideo && !hasCameraPermission)

    // Create and manage the real-time WebRTC peer-to-peer engine for this call session
    val rtcEngine = remember(callId, isCaller, isVideo) {
        WebRtcCallEngine(
            context = context,
            callId = callId,
            isCaller = isCaller,
            isVideo = isVideo,
            onLocalOffer = { sdp, type -> latestOfferCb(sdp, type) },
            onLocalAnswer = { sdp, type -> latestAnswerCb(sdp, type) },
            onLocalIceCandidate = { cand, mid, idx -> latestIceCb(cand, mid, idx) }
        )
    }

    // Notify host Activity so CallForegroundService upgrades FGS type to MICROPHONE/CAMERA once granted
    LaunchedEffect(callId, hasAudioPermission, hasCameraPermission) {
        latestPermsCb(hasAudioPermission, hasCameraPermission)
    }

    // Reset mute state cleanly at the start of every new call so stale mute never silences mic
    LaunchedEffect(callId) {
        CallStateBridge.setMuted(false)
    }

    val rtcState by rtcEngine.connectionState.collectAsStateWithLifecycle()
    val localVideoTrack by rtcEngine.localVideoTrack.collectAsStateWithLifecycle()
    val remoteVideoTrack by rtcEngine.remoteVideoTrack.collectAsStateWithLifecycle()
    val isRemoteAudioActive by rtcEngine.isRemoteAudioActive.collectAsStateWithLifecycle()
    val hasLocalAudio by rtcEngine.hasLocalAudio.collectAsStateWithLifecycle()
    val audioError by rtcEngine.audioError.collectAsStateWithLifecycle()
    val isFrontCamera by rtcEngine.isFrontCamera.collectAsStateWithLifecycle()

    DisposableEffect(rtcEngine) {
        onDispose {
            rtcEngine.release()
        }
    }

    // Start WebRTC media capture & signaling immediately (and dynamically attach mic/camera as granted)
    LaunchedEffect(rtcEngine, hasAudioPermission, hasCameraPermission, call.status) {
        if (isCaller || call.status == "accepted") {
            rtcEngine.start(
                hasAudioPermission = hasAudioPermission,
                hasCameraPermission = hasCameraPermission
            )
            rtcEngine.onCallSessionUpdated(call)
        }
    }

    // Feed incoming remote SDP offer/answer updates into WebRTC
    LaunchedEffect(rtcEngine, call.offerSdp, call.answerSdp, call.status) {
        rtcEngine.onCallSessionUpdated(call)
    }

    // Feed incoming remote ICE candidates into WebRTC
    LaunchedEffect(rtcEngine, remoteIceCandidates) {
        if (remoteIceCandidates.isNotEmpty()) {
            rtcEngine.onRemoteIceCandidates(remoteIceCandidates)
        }
    }

    // Stop any lingering incoming ringtone immediately once call is accepted
    LaunchedEffect(callId, call.status) {
        if (call.status == "accepted") {
            com.example.calls.CallForegroundService.stopRingtoneOnly(context)
        }
    }

    // Manage AudioFocus + AudioManager communication routing + headset hot-plug callback safely
    DisposableEffect(callId) {
        val activity = context as? android.app.Activity
        val prevVolumeStream = activity?.volumeControlStream ?: AudioManager.USE_DEFAULT_STREAM_TYPE
        val prevMode = audioManager?.mode ?: AudioManager.MODE_NORMAL
        var focusRequest: AudioFocusRequest? = null
        val deviceCallback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                try {
                    audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
                    applySmartCallAudioRoute(audioManager, latestIsSpeakerOn)
                } catch (_: SecurityException) {
                }
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                try {
                    audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
                    applySmartCallAudioRoute(audioManager, latestIsSpeakerOn)
                } catch (_: SecurityException) {
                }
            }
        }
        try {
            activity?.volumeControlStream = AudioManager.STREAM_VOICE_CALL
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAcceptsDelayedFocusGain(true)
                    .setOnAudioFocusChangeListener { }
                    .build()
                audioManager?.requestAudioFocus(focusRequest)
            } else {
                @Suppress("DEPRECATION")
                audioManager?.requestAudioFocus(
                    null,
                    AudioManager.STREAM_VOICE_CALL,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                )
            }
            // Clear any stuck global mic mute before starting WebRTC AudioRecord
            audioManager?.isMicrophoneMute = false
            audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
            applySmartCallAudioRoute(audioManager, latestIsSpeakerOn)
            audioManager?.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
        } catch (_: SecurityException) {
        }
        onDispose {
            try {
                audioManager?.unregisterAudioDeviceCallback(deviceCallback)
                activity?.volumeControlStream = prevVolumeStream
                audioManager?.isMicrophoneMute = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
                    audioManager?.abandonAudioFocusRequest(focusRequest)
                } else {
                    @Suppress("DEPRECATION")
                    audioManager?.abandonAudioFocus(null)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    audioManager?.clearCommunicationDevice()
                } else {
                    @Suppress("DEPRECATION")
                    audioManager?.isSpeakerphoneOn = false
                }
                audioManager?.mode = prevMode
            } catch (_: SecurityException) {
            }
        }
    }

    // Mute/unmute strictly via WebRTC track + ADM (never mutating global OS mic mute)
    LaunchedEffect(isMuted, rtcEngine) {
        rtcEngine.setMuted(isMuted)
        try {
            audioManager?.isMicrophoneMute = false
        } catch (_: SecurityException) {
        }
    }

    LaunchedEffect(isCameraOn, rtcEngine) {
        rtcEngine.setCameraEnabled(isCameraOn)
    }

    // Re-apply communication mode & route when user toggles speaker, call is accepted, remote audio arrives, mic is granted, or ICE connects
    LaunchedEffect(isSpeakerOn, call.status, rtcState, isRemoteAudioActive, hasAudioPermission) {
        try {
            audioManager?.isMicrophoneMute = false
            if (call.status == "accepted" || rtcState == WebRtcConnectionState.CONNECTED || isRemoteAudioActive) {
                audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
            }
            applySmartCallAudioRoute(audioManager, isSpeakerOn)
            if (rtcState == WebRtcConnectionState.CONNECTED || isRemoteAudioActive) {
                rtcEngine.ensureAudioOutputActive()
            }
        } catch (_: SecurityException) {
        }
    }

    // Live MM:SS duration timer when accepted/connected, or 45s ring timeout when outgoing
    LaunchedEffect(call.status, call.answeredAtEpochMs) {
        if (call.status == "accepted") {
            val baseEpoch = call.answeredAtEpochMs.takeIf { it > 0L } ?: System.currentTimeMillis()
            while (true) {
                elapsedSeconds = ((System.currentTimeMillis() - baseEpoch) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        } else if (call.status == "ringing" && isCaller) {
            delay(45_000L)
            onEndCall(0L, true)
        }
    }

    if (!isMinimized && !isInPipMode) {
        BackHandler {
            onMinimize()
        }
    }

    val isMediaConnected = rtcState == WebRtcConnectionState.CONNECTED
    val showRemoteVideo = isVideo && remoteVideoTrack != null && isMediaConnected

    val formattedTime = remember(elapsedSeconds) {
        val m = elapsedSeconds / 60L
        val s = elapsedSeconds % 60L
        "$m:${s.toString().padStart(2, '0')}"
    }

    // Compact in-app floating pill when minimized inside Turaburane (keeps WebRTC call alive!)
    if (isMinimized && !isInPipMode) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 6.dp, start = 12.dp, end = 12.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = CallAcceptGreen,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .clickable(onClick = onExpand)
                    .testTag("call_return_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "$peerName · ${if (isSignalingAccepted) formattedTime else stringResource(R.string.call_return_banner)}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = stringResource(R.string.call_hang_up),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black.copy(alpha = 0.25f))
                            .clickable { onEndCall(elapsedSeconds, false) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
        return
    }

    // Ultra-clean edge-to-edge Picture-in-Picture layout when floating over external apps
    if (isInPipMode) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFF0A0A0D))
        ) {
            val currentRemoteTrack = remoteVideoTrack
            val currentLocalTrack = localVideoTrack
            val currentEgl = rtcEngine.eglBase
            when {
                showRemoteVideo && currentRemoteTrack != null && currentEgl != null -> {
                    WebRtcVideoView(
                        videoTrack = currentRemoteTrack,
                        eglBase = currentEgl,
                        rtcEngine = rtcEngine,
                        mirror = false,
                        overlay = false,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                isVideo && isCameraOn && currentLocalTrack != null && hasCameraPermission && currentEgl != null -> {
                    WebRtcVideoView(
                        videoTrack = currentLocalTrack,
                        eglBase = currentEgl,
                        rtcEngine = rtcEngine,
                        mirror = isFrontCamera,
                        overlay = false,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        UserAvatar(
                            avatarData = peerAvatar,
                            username = peerName,
                            size = 48.dp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = peerName,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isSignalingAccepted) formattedTime else stringResource(R.string.call_connecting),
                            color = if (isMediaConnected) CallAcceptGreen else Color.White.copy(alpha = 0.78f),
                            fontSize = 10.sp
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isMediaConnected) CallAcceptGreen else Color.Yellow)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isSignalingAccepted) formattedTime else peerName,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        return
    }

    val pulseTransition = rememberInfiniteTransition(label = "call_ring_pulse")
    val ringScale1 by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.38f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring1"
    )
    val ringAlpha1 by pulseTransition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringAlpha1"
    )
    val ringScale2 by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.62f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, delayMillis = 300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring2"
    )
    val ringAlpha2 by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, delayMillis = 300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringAlpha2"
    )

    val liveBadgeText = when {
        rtcState == WebRtcConnectionState.FAILED -> stringResource(R.string.call_failed)
        rtcState == WebRtcConnectionState.RECONNECTING -> stringResource(R.string.call_reconnecting)
        isMediaConnected && showRemoteVideo -> stringResource(R.string.call_video_live)
        isMediaConnected && isRemoteAudioActive -> stringResource(R.string.call_audio_live)
        isMediaConnected -> formattedTime
        isSignalingAccepted -> stringResource(R.string.call_connecting)
        isCaller -> stringResource(R.string.call_ringing)
        else -> stringResource(R.string.call_connecting)
    }

    val statusText = when {
        rtcState == WebRtcConnectionState.FAILED -> stringResource(R.string.call_failed)
        rtcState == WebRtcConnectionState.RECONNECTING -> stringResource(R.string.call_reconnecting)
        isSignalingAccepted && isMediaConnected -> formattedTime
        isSignalingAccepted -> "${stringResource(R.string.call_connecting)} · $formattedTime"
        isCaller -> stringResource(R.string.call_ringing)
        else -> stringResource(R.string.call_connecting)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0A0D),
                        Color(0xFF16161C),
                        Color(0xFF0A0A0D)
                    )
                )
            )
            .testTag("active_call_screen")
    ) {
        // Full-screen primary video surface (User A or User B, swappable on tap)
        val currentRemoteTrack = remoteVideoTrack
        val currentLocalTrack = localVideoTrack
        val mainEgl = rtcEngine.eglBase
        val showLocalAsMain = isVideo && swapVideoViews && isCameraOn && currentLocalTrack != null && hasCameraPermission && mainEgl != null
        val showRemoteAsMain = isVideo && !swapVideoViews && showRemoteVideo && currentRemoteTrack != null && mainEgl != null
        if (showLocalAsMain && currentLocalTrack != null && mainEgl != null) {
            WebRtcVideoView(
                videoTrack = currentLocalTrack,
                eglBase = mainEgl,
                rtcEngine = rtcEngine,
                mirror = isFrontCamera,
                overlay = false,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.45f),
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.56f)
                            )
                        )
                    )
            )
        } else if (showRemoteAsMain && currentRemoteTrack != null && mainEgl != null) {
            WebRtcVideoView(
                videoTrack = currentRemoteTrack,
                eglBase = mainEgl,
                rtcEngine = rtcEngine,
                mirror = false,
                overlay = false,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.48f),
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.58f)
                            )
                        )
                    )
            )
        }

        // Top Bar with Minimize/PiP button, real-time live status pill, and camera flip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onMinimize,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .testTag("call_minimize_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PictureInPictureAlt,
                    contentDescription = stringResource(R.string.call_minimize),
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    rtcState == WebRtcConnectionState.FAILED -> HeartRed
                                    isMediaConnected -> CallAcceptGreen
                                    else -> Color(0xFFFACC15)
                                }
                            )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = liveBadgeText,
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (showRemoteVideo) {
                    Text(
                        text = "$peerName · $formattedTime",
                        color = Color.White.copy(alpha = 0.82f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isVideo && hasCameraPermission) {
                IconButton(
                    onClick = { rtcEngine.switchCamera() },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .testTag("call_flip_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cameraswitch,
                        contentDescription = stringResource(R.string.call_flip_camera),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Secondary video card (always shows the other participant in Instagram-style dual video; draggable + tap to swap)
        if (isVideo) {
            val pipIsRemote = swapVideoViews
            val pipLabel = if (pipIsRemote) peerName else stringResource(R.string.call_you_label)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1F1F27),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 74.dp, end = 16.dp)
                    .offset { IntOffset(pipOffsetX.roundToInt(), pipOffsetY.roundToInt()) }
                    .width(114.dp)
                    .height(162.dp)
                    .border(1.5.dp, Color.White.copy(alpha = 0.34f), RoundedCornerShape(18.dp))
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            pipOffsetX = (pipOffsetX + dragAmount.x).coerceIn(-680f, 32f)
                            pipOffsetY = (pipOffsetY + dragAmount.y).coerceIn(-40f, 1100f)
                        }
                    }
                    .clickable { swapVideoViews = !swapVideoViews }
                    .testTag("call_pip_video_card")
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val pipTrack = if (pipIsRemote) remoteVideoTrack else localVideoTrack
                    val pipEgl = rtcEngine.eglBase
                    val canRenderPip = if (pipIsRemote) {
                        showRemoteVideo && pipTrack != null && pipEgl != null
                    } else {
                        isCameraOn && pipTrack != null && hasCameraPermission && pipEgl != null
                    }
                    if (canRenderPip && pipTrack != null && pipEgl != null) {
                        WebRtcVideoView(
                            videoTrack = pipTrack,
                            eglBase = pipEgl,
                            rtcEngine = rtcEngine,
                            mirror = !pipIsRemote && isFrontCamera,
                            overlay = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            UserAvatar(
                                avatarData = if (pipIsRemote) peerAvatar else myAvatar,
                                username = if (pipIsRemote) peerName else myUsername,
                                size = 48.dp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = pipLabel,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!pipIsRemote && !isCameraOn) {
                                Text(
                                    text = stringResource(R.string.call_camera_off),
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                    // Bottom participant pill badge
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.52f))
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = pipLabel,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Center Avatar, Status, Permission Recovery & ICE Retry
        if (!showRemoteAsMain && !showLocalAsMain) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (!isMediaConnected) {
                        Box(
                            modifier = Modifier
                                .size(136.dp)
                                .scale(ringScale2)
                                .clip(CircleShape)
                                .border(2.dp, Color.White.copy(alpha = ringAlpha2), CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .size(136.dp)
                                .scale(ringScale1)
                                .clip(CircleShape)
                                .border(2.dp, Color.White.copy(alpha = ringAlpha1), CircleShape)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(136.dp)
                            .clip(CircleShape)
                            .border(
                                2.5.dp,
                                if (isMediaConnected) CallAcceptGreen.copy(alpha = 0.85f)
                                else Color.White.copy(alpha = 0.35f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        UserAvatar(
                            avatarData = peerAvatar,
                            username = peerName,
                            size = 128.dp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = peerName,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = statusText,
                    color = when {
                        rtcState == WebRtcConnectionState.FAILED -> HeartRed
                        isMediaConnected -> CallAcceptGreen
                        else -> Color.White.copy(alpha = 0.78f)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )

                if (rtcState == WebRtcConnectionState.FAILED) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { rtcEngine.retryConnection() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.create_retry), fontWeight = FontWeight.Bold)
                    }
                }

                if (!audioError.isNullOrBlank() && hasAudioPermission) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = audioError.orEmpty(),
                        color = HeartRed.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (isMediaConnected && hasLocalAudio && !isMuted) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isSpeakerOn) stringResource(R.string.call_speaker) else stringResource(R.string.call_audio),
                        color = Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                if (permissionsMissing) {
                    Spacer(modifier = Modifier.height(18.dp))
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF23232C).copy(alpha = 0.94f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (isVideo) {
                                    stringResource(R.string.call_permission_required_video)
                                } else {
                                    stringResource(R.string.call_permission_required_audio)
                                },
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { permissionLauncher.launch(requiredPermissions) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = Color.Black
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = if (isVideo) stringResource(R.string.call_allow_permissions)
                                        else stringResource(R.string.call_allow_mic),
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val settingsIntent = Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.fromParts("package", context.packageName, null)
                                        )
                                        context.startActivity(settingsIntent)
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.call_open_settings),
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Controls Dock
        Surface(
            shape = RoundedCornerShape(36.dp),
            color = Color(0xFF1F1F26).copy(alpha = 0.94f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(36.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isVideo) {
                    CallControlButton(
                        icon = if (isCameraOn && hasCameraPermission) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                        label = stringResource(R.string.call_camera),
                        active = !isCameraOn || !hasCameraPermission,
                        testTag = "call_camera_toggle",
                        onClick = {
                            if (!hasCameraPermission) {
                                permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                            } else {
                                isCameraOn = !isCameraOn
                            }
                        }
                    )
                }
                CallControlButton(
                    icon = if (isMuted || !hasAudioPermission) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    label = stringResource(R.string.call_mute),
                    active = isMuted || !hasAudioPermission,
                    testTag = "call_mute_toggle",
                    onClick = {
                        if (!hasAudioPermission) {
                            permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                        } else {
                            CallStateBridge.setMuted(!isMuted)
                        }
                    }
                )
                CallControlButton(
                    icon = if (isSpeakerOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    label = stringResource(R.string.call_speaker),
                    active = isSpeakerOn,
                    testTag = "call_speaker_toggle",
                    onClick = { isSpeakerOn = !isSpeakerOn }
                )
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(HeartRed)
                        .clickable { onEndCall(elapsedSeconds, false) }
                        .testTag("call_end_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallEnd,
                        contentDescription = stringResource(R.string.call_end),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WebRtcVideoView(
    videoTrack: VideoTrack,
    eglBase: EglBase,
    rtcEngine: WebRtcCallEngine,
    mirror: Boolean,
    overlay: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember(eglBase, overlay) {
        SurfaceViewRenderer(context).apply {
            init(eglBase.eglBaseContext, null)
            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            setEnableHardwareScaler(true)
            setMirror(mirror)
            setZOrderMediaOverlay(overlay)
        }
    }
    var rendererReleased by remember(renderer) { mutableStateOf(false) }

    LaunchedEffect(renderer, mirror) {
        if (!rendererReleased) {
            try {
                renderer.setMirror(mirror)
            } catch (_: Exception) {
            }
        }
    }

    DisposableEffect(renderer, videoTrack, rtcEngine) {
        rtcEngine.registerRenderer(renderer)
        try {
            videoTrack.addSink(renderer)
        } catch (_: Exception) {
        }
        onDispose {
            try {
                videoTrack.removeSink(renderer)
            } catch (_: Exception) {
            }
        }
    }

    DisposableEffect(renderer, rtcEngine) {
        onDispose {
            if (!rendererReleased) {
                rendererReleased = true
                rtcEngine.unregisterRenderer(renderer)
                try {
                    renderer.clearImage()
                } catch (_: Exception) {
                }
                try {
                    renderer.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    AndroidView(
        factory = { renderer },
        modifier = modifier
    )
}

@Composable
private fun CallControlButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(if (active) Color.White else Color.White.copy(alpha = 0.14f))
            .clickable { onClick() }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) Color.Black else Color.White,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
fun IncomingCallBanner(
    call: CallSession?,
    onAccept: (CallSession) -> Unit,
    onDecline: (CallSession) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = call != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
    ) {
        val active = call ?: return@AnimatedVisibility
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF141418),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(22.dp))
                .testTag("incoming_call_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    avatarData = active.callerAvatar,
                    username = active.callerName,
                    size = 46.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = active.callerName.ifBlank { "Turaburane" },
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (active.isVideo()) stringResource(R.string.call_incoming_video)
                        else stringResource(R.string.call_incoming_audio),
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(HeartRed)
                        .clickable { onDecline(active) }
                        .testTag("incoming_call_decline"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallEnd,
                        contentDescription = stringResource(R.string.call_decline),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(CallAcceptGreen)
                        .clickable { onAccept(active) }
                        .testTag("incoming_call_accept"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (active.isVideo()) Icons.Rounded.Videocam else Icons.Rounded.Call,
                        contentDescription = stringResource(R.string.call_accept),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

private fun applySmartCallAudioRoute(audioManager: AudioManager?, speakerOn: Boolean) {
    if (audioManager == null) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val devices = audioManager.availableCommunicationDevices
        val chosen = if (speakerOn) {
            devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        } else {
            // Respect connected Bluetooth or wired headset before falling back to earpiece
            devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }
                ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLE_HEADSET }
                ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET }
                ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_USB_HEADSET }
                ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
        }
        val applied = if (chosen != null) {
            audioManager.setCommunicationDevice(chosen)
        } else {
            false
        }
        if (!applied) {
            audioManager.clearCommunicationDevice()
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = speakerOn
        }
    } else {
        @Suppress("DEPRECATION")
        audioManager.isSpeakerphoneOn = speakerOn
    }
}
