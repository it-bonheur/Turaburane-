package com.example.calls

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import com.example.data.CallSession
import com.example.data.IceCandidateDoc
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule

enum class WebRtcConnectionState {
    IDLE,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    FAILED
}

/**
 * Real-time peer-to-peer WebRTC media engine backed by Firestore SDP/ICE signaling.
 * Supports full-duplex audio (with AEC/NS/AGC), live front/rear camera video, dynamic
 * post-permission camera attach with SDP renegotiation, and automatic ICE restart recovery.
 */
class WebRtcCallEngine(
    private val context: Context,
    private val callId: String,
    private val isCaller: Boolean,
    private val isVideo: Boolean,
    private val onLocalOffer: (sdp: String, type: String) -> Unit,
    private val onLocalAnswer: (sdp: String, type: String) -> Unit,
    private val onLocalIceCandidate: (candidate: String, sdpMid: String, sdpMLineIndex: Int) -> Unit
) {
    private val appContext = context.applicationContext

    private val eglLock = Any()
    @Volatile
    private var eglBaseInternal: EglBase? = null
    private val activeRenderers = mutableListOf<org.webrtc.SurfaceViewRenderer>()

    /**
     * Lazily creates the shared EGL context only for video calls (with CONFIG_PLAIN for
     * broad hardware & emulator compatibility) and never after release().
     */
    val eglBase: EglBase?
        get() {
            if (!isVideo || released) return null
            eglBaseInternal?.let { return it }
            return synchronized(eglLock) {
                if (released) return@synchronized null
                eglBaseInternal ?: try {
                    EglBase.create(null, EglBase.CONFIG_PLAIN).also { eglBaseInternal = it }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to create EglBase", e)
                    null
                }
            }
        }

    fun registerRenderer(renderer: org.webrtc.SurfaceViewRenderer) {
        synchronized(eglLock) {
            if (!released && !activeRenderers.contains(renderer)) {
                activeRenderers.add(renderer)
            }
        }
    }

    fun unregisterRenderer(renderer: org.webrtc.SurfaceViewRenderer) {
        synchronized(eglLock) {
            activeRenderers.remove(renderer)
        }
    }

    private val _connectionState = MutableStateFlow(WebRtcConnectionState.IDLE)
    val connectionState: StateFlow<WebRtcConnectionState> = _connectionState.asStateFlow()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private val _isRemoteAudioActive = MutableStateFlow(false)
    val isRemoteAudioActive: StateFlow<Boolean> = _isRemoteAudioActive.asStateFlow()

    private val _hasLocalAudio = MutableStateFlow(false)
    val hasLocalAudio: StateFlow<Boolean> = _hasLocalAudio.asStateFlow()

    private val _audioError = MutableStateFlow<String?>(null)
    val audioError: StateFlow<String?> = _audioError.asStateFlow()

    private val _isFrontCamera = MutableStateFlow(true)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    @Volatile
    private var factory: PeerConnectionFactory? = null
    @Volatile
    private var audioDeviceModule: JavaAudioDeviceModule? = null
    @Volatile
    private var peerConnection: PeerConnection? = null
    @Volatile
    private var audioSource: AudioSource? = null
    @Volatile
    private var localAudioTrack: AudioTrack? = null
    @Volatile
    private var remoteAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrackInternal: VideoTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    @Volatile
    private var started = false
    @Volatile
    private var released = false
    @Volatile
    private var audioTrackAdded = false
    @Volatile
    private var cameraStarted = false
    @Volatile
    private var remoteDescriptionSet = false
    @Volatile
    private var lastLocalOfferSdp: String = ""
    @Volatile
    private var lastLocalAnswerSdp: String = ""
    @Volatile
    private var lastRemoteOfferSdp: String = ""
    @Volatile
    private var lastRemoteAnswerSdp: String = ""
    @Volatile
    private var pendingRenegotiation = false
    @Volatile
    private var iceRestartAttempted = false

    private val seenRemoteCandidateKeys = mutableSetOf<String>()
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()
    private val stateLock = Any()

    private var desiredMuted = false
    private var desiredCameraOn = isVideo

    fun start(hasAudioPermission: Boolean = true, hasCameraPermission: Boolean = isVideo) {
        val firstStart = synchronized(stateLock) {
            if (released) return
            if (started) {
                false
            } else {
                started = true
                true
            }
        }

        if (!firstStart) {
            if (hasAudioPermission) ensureAudioStarted(renegotiate = true)
            if (isVideo && hasCameraPermission) ensureCameraStarted(renegotiate = true)
            return
        }

        _connectionState.value = WebRtcConnectionState.CONNECTING
        _audioError.value = null

        try {
            ensureFactoryInitialized(appContext)

            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()

            val isEmulator = isRunningOnEmulator()
            val useHwAec = !isEmulator && try {
                JavaAudioDeviceModule.isBuiltInAcousticEchoCancelerSupported()
            } catch (_: Throwable) {
                false
            }
            val useHwNs = !isEmulator && try {
                JavaAudioDeviceModule.isBuiltInNoiseSuppressorSupported()
            } catch (_: Throwable) {
                false
            }

            val audioModule = JavaAudioDeviceModule.builder(appContext)
                .setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                .setAudioAttributes(audioAttributes)
                .setUseHardwareAcousticEchoCanceler(useHwAec)
                .setUseHardwareNoiseSuppressor(useHwNs)
                .setAudioRecordErrorCallback(object : JavaAudioDeviceModule.AudioRecordErrorCallback {
                    override fun onWebRtcAudioRecordInitError(errorMessage: String?) {
                        Log.e(TAG, "AudioRecord init error: $errorMessage")
                        _audioError.value = errorMessage
                    }

                    override fun onWebRtcAudioRecordStartError(
                        errorCode: JavaAudioDeviceModule.AudioRecordStartErrorCode?,
                        errorMessage: String?
                    ) {
                        Log.e(TAG, "AudioRecord start error ($errorCode): $errorMessage")
                        _audioError.value = errorMessage
                    }

                    override fun onWebRtcAudioRecordError(errorMessage: String?) {
                        Log.e(TAG, "AudioRecord runtime error: $errorMessage")
                        _audioError.value = errorMessage
                    }
                })
                .setAudioTrackErrorCallback(object : JavaAudioDeviceModule.AudioTrackErrorCallback {
                    override fun onWebRtcAudioTrackInitError(errorMessage: String?) {
                        Log.e(TAG, "AudioTrack init error: $errorMessage")
                        _audioError.value = errorMessage
                    }

                    override fun onWebRtcAudioTrackStartError(
                        errorCode: JavaAudioDeviceModule.AudioTrackStartErrorCode?,
                        errorMessage: String?
                    ) {
                        Log.e(TAG, "AudioTrack start error ($errorCode): $errorMessage")
                        _audioError.value = errorMessage
                    }

                    override fun onWebRtcAudioTrackError(errorMessage: String?) {
                        Log.e(TAG, "AudioTrack runtime error: $errorMessage")
                        _audioError.value = errorMessage
                    }
                })
                .setAudioRecordStateCallback(object : JavaAudioDeviceModule.AudioRecordStateCallback {
                    override fun onWebRtcAudioRecordStart() {
                        Log.d(TAG, "AudioRecord started for call=$callId (hwAec=$useHwAec, hwNs=$useHwNs)")
                        _audioError.value = null
                    }

                    override fun onWebRtcAudioRecordStop() {
                        Log.d(TAG, "AudioRecord stopped for call=$callId")
                    }
                })
                .setAudioTrackStateCallback(object : JavaAudioDeviceModule.AudioTrackStateCallback {
                    override fun onWebRtcAudioTrackStart() {
                        Log.d(TAG, "AudioTrack started for call=$callId")
                    }

                    override fun onWebRtcAudioTrackStop() {
                        Log.d(TAG, "AudioTrack stopped for call=$callId")
                    }
                })
                .createAudioDeviceModule()
            audioModule.setSpeakerMute(false)
            audioModule.setMicrophoneMute(desiredMuted)
            audioDeviceModule = audioModule

            val sharedEglContext = if (isVideo) eglBase?.eglBaseContext else null
            val encoderFactory = DefaultVideoEncoderFactory(sharedEglContext, true, true)
            val decoderFactory = DefaultVideoDecoderFactory(sharedEglContext)

            val pcFactory = PeerConnectionFactory.builder()
                .setAudioDeviceModule(audioModule)
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()
            factory = pcFactory

            val iceServers = listOf(
                PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun.services.mozilla.com:3478").createIceServer()
            )
            val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
                iceCandidatePoolSize = 6
            }

            val pc = pcFactory.createPeerConnection(rtcConfig, peerObserver)
            if (pc == null) {
                Log.e(TAG, "Failed to create PeerConnection for call=$callId")
                _connectionState.value = WebRtcConnectionState.FAILED
                return
            }
            peerConnection = pc

            if (hasAudioPermission) {
                ensureAudioStarted(renegotiate = false)
            } else {
                // Keep receiving remote audio even before mic permission is granted
                pc.addTransceiver(
                    org.webrtc.MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO,
                    RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.RECV_ONLY)
                )
            }

            if (isVideo && hasCameraPermission) {
                ensureCameraStarted(renegotiate = false)
            } else if (isVideo) {
                // Reserve video transceiver so remote video plays even before local camera is granted
                pc.addTransceiver(
                    org.webrtc.MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO,
                    RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.RECV_ONLY)
                )
            }

            if (isCaller) {
                createAndSendOffer(pc, iceRestart = false)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error starting WebRTC engine for call=$callId", e)
            _connectionState.value = WebRtcConnectionState.FAILED
        }
    }

    private fun ensureAudioStarted(renegotiate: Boolean = true) {
        val pcFactory = factory ?: return
        val pc = peerConnection ?: return
        synchronized(stateLock) {
            if (released || audioTrackAdded) return
            audioTrackAdded = true
        }
        try {
            val audioConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            }
            val aSource = pcFactory.createAudioSource(audioConstraints)
            audioSource = aSource
            val aTrack = pcFactory.createAudioTrack("turaburane_audio_$callId", aSource)
            aTrack.setEnabled(!desiredMuted)
            aTrack.setVolume(1.0)
            localAudioTrack = aTrack
            audioDeviceModule?.setMicrophoneMute(desiredMuted)
            audioDeviceModule?.setSpeakerMute(false)
            _hasLocalAudio.value = true

            // Replace transceiver sender track if a RECV_ONLY placeholder exists, otherwise addTrack
            val existingAudioTransceiver = pc.transceivers.firstOrNull {
                it.mediaType == org.webrtc.MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO
            }
            if (existingAudioTransceiver != null && existingAudioTransceiver.sender.track() == null) {
                existingAudioTransceiver.sender.setTrack(aTrack, false)
                existingAudioTransceiver.direction = RtpTransceiver.RtpTransceiverDirection.SEND_RECV
            } else {
                pc.addTrack(aTrack, listOf("turaburane_stream_$callId"))
            }

            if (renegotiate) {
                requestRenegotiation(pc)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start audio capture", e)
            _audioError.value = e.message
            _hasLocalAudio.value = false
            synchronized(stateLock) { audioTrackAdded = false }
        }
    }

    private fun requestRenegotiation(pc: PeerConnection) {
        if (released) return
        if (pc.signalingState() == PeerConnection.SignalingState.STABLE) {
            pendingRenegotiation = false
            createAndSendOffer(pc, iceRestart = false)
        } else {
            pendingRenegotiation = true
        }
    }

    fun ensureAudioOutputActive() {
        if (released) return
        try {
            audioDeviceModule?.setSpeakerMute(false)
            audioDeviceModule?.setMicrophoneMute(desiredMuted)
            localAudioTrack?.setEnabled(!desiredMuted)
            remoteAudioTrack?.let {
                it.setEnabled(true)
                it.setVolume(1.0)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to re-assert audio active state", e)
        }
    }

    fun ensureCameraStarted(renegotiate: Boolean = true) {
        if (!isVideo) return
        val pcFactory = factory ?: return
        val pc = peerConnection ?: return
        synchronized(stateLock) {
            if (released || cameraStarted) return
            cameraStarted = true
        }
        try {
            val enumerator = Camera2Enumerator(appContext)
            val deviceNames = enumerator.deviceNames
            val frontName = deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
            val backName = deviceNames.firstOrNull { enumerator.isBackFacing(it) }
            val selectedName = frontName ?: backName ?: deviceNames.firstOrNull()
            if (selectedName == null) {
                Log.w(TAG, "No camera device found")
                synchronized(stateLock) { cameraStarted = false }
                return
            }
            _isFrontCamera.value = (selectedName == frontName)
            val capturer = enumerator.createCapturer(selectedName, null)
            if (capturer == null) {
                Log.w(TAG, "Could not create CameraVideoCapturer for $selectedName")
                synchronized(stateLock) { cameraStarted = false }
                return
            }
            videoCapturer = capturer
            val vSource = pcFactory.createVideoSource(capturer.isScreencast)
            videoSource = vSource
            val eglContext = eglBase?.eglBaseContext
            if (eglContext == null) {
                Log.w(TAG, "EGL context unavailable for camera capture")
                synchronized(stateLock) { cameraStarted = false }
                return
            }
            val helper = SurfaceTextureHelper.create("WebRtcCaptureThread_$callId", eglContext)
            surfaceTextureHelper = helper
            capturer.initialize(helper, appContext, vSource.capturerObserver)
            capturer.startCapture(VIDEO_WIDTH, VIDEO_HEIGHT, VIDEO_FPS)

            val vTrack = pcFactory.createVideoTrack("turaburane_video_$callId", vSource)
            vTrack.setEnabled(desiredCameraOn)
            localVideoTrackInternal = vTrack
            _localVideoTrack.value = vTrack

            val existingVideoTransceiver = pc.transceivers.firstOrNull {
                it.mediaType == org.webrtc.MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO
            }
            if (existingVideoTransceiver != null && existingVideoTransceiver.sender.track() == null) {
                existingVideoTransceiver.sender.setTrack(vTrack, false)
                existingVideoTransceiver.direction = RtpTransceiver.RtpTransceiverDirection.SEND_RECV
            } else {
                pc.addTrack(vTrack, listOf("turaburane_stream_$callId"))
            }

            if (renegotiate) {
                requestRenegotiation(pc)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start camera capture", e)
            synchronized(stateLock) { cameraStarted = false }
        }
    }

    private fun createAndSendOffer(pc: PeerConnection, iceRestart: Boolean) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideo) "true" else "false"))
            if (iceRestart) {
                mandatory.add(MediaConstraints.KeyValuePair("IceRestart", "true"))
            }
        }
        pc.createOffer(object : SimpleSdpObserver("createOffer") {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null || released) return
                pc.setLocalDescription(object : SimpleSdpObserver("setLocalOffer") {
                    override fun onSetSuccess() {
                        if (!released) {
                            lastLocalOfferSdp = desc.description
                            onLocalOffer(desc.description, desc.type.canonicalForm())
                        }
                    }
                }, desc)
            }
        }, constraints)
    }

    fun onCallSessionUpdated(call: CallSession) {
        if (!started || released) return
        val pc = peerConnection ?: return

        val incomingOfferIsRemote =
            call.offerSdp.isNotBlank() &&
                call.offerSdp != lastLocalOfferSdp &&
                call.offerSdp != lastRemoteOfferSdp
        val incomingAnswerIsRemote =
            call.answerSdp.isNotBlank() &&
                call.answerSdp != lastLocalAnswerSdp &&
                call.answerSdp != lastRemoteAnswerSdp

        val sigState = pc.signalingState()
        if (incomingOfferIsRemote &&
            (sigState == PeerConnection.SignalingState.STABLE ||
                (!isCaller && !remoteDescriptionSet))
        ) {
            lastRemoteOfferSdp = call.offerSdp
            val type = parseSdpType(call.offerType, SessionDescription.Type.OFFER)
            val remoteDesc = SessionDescription(type, call.offerSdp)
            pc.setRemoteDescription(object : SimpleSdpObserver("setRemoteOffer") {
                override fun onSetSuccess() {
                    if (released) return
                    markRemoteDescriptionReady(pc)
                    val aTrack = localAudioTrack
                    if (aTrack != null) {
                        val audioTransceiver = pc.transceivers.firstOrNull {
                            it.mediaType == org.webrtc.MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO && it.mid != null
                        } ?: pc.transceivers.firstOrNull {
                            it.mediaType == org.webrtc.MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO
                        }
                        audioTransceiver?.let { t ->
                            if (t.sender.track() == null) t.sender.setTrack(aTrack, false)
                            if (t.direction == RtpTransceiver.RtpTransceiverDirection.RECV_ONLY ||
                                t.direction == RtpTransceiver.RtpTransceiverDirection.INACTIVE
                            ) {
                                t.direction = RtpTransceiver.RtpTransceiverDirection.SEND_RECV
                            }
                        }
                    }
                    val vTrack = localVideoTrackInternal
                    if (isVideo && vTrack != null) {
                        val videoTransceiver = pc.transceivers.firstOrNull {
                            it.mediaType == org.webrtc.MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO && it.mid != null
                        } ?: pc.transceivers.firstOrNull {
                            it.mediaType == org.webrtc.MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO
                        }
                        videoTransceiver?.let { t ->
                            if (t.sender.track() == null) t.sender.setTrack(vTrack, false)
                            if (t.direction == RtpTransceiver.RtpTransceiverDirection.RECV_ONLY ||
                                t.direction == RtpTransceiver.RtpTransceiverDirection.INACTIVE
                            ) {
                                t.direction = RtpTransceiver.RtpTransceiverDirection.SEND_RECV
                            }
                        }
                    }
                    val answerConstraints = MediaConstraints().apply {
                        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideo) "true" else "false"))
                    }
                    pc.createAnswer(object : SimpleSdpObserver("createAnswer") {
                        override fun onCreateSuccess(answer: SessionDescription?) {
                            if (answer == null || released) return
                            pc.setLocalDescription(object : SimpleSdpObserver("setLocalAnswer") {
                                override fun onSetSuccess() {
                                    if (!released) {
                                        lastLocalAnswerSdp = answer.description
                                        onLocalAnswer(answer.description, answer.type.canonicalForm())
                                        flushPendingRenegotiation(pc)
                                    }
                                }
                            }, answer)
                        }
                    }, answerConstraints)
                }

                override fun onSetFailure(error: String?) {
                    Log.e(TAG, "setRemoteOffer failed: $error")
                    _connectionState.value = WebRtcConnectionState.FAILED
                }
            }, remoteDesc)
        } else if (incomingAnswerIsRemote && sigState == PeerConnection.SignalingState.HAVE_LOCAL_OFFER) {
            lastRemoteAnswerSdp = call.answerSdp
            val type = parseSdpType(call.answerType, SessionDescription.Type.ANSWER)
            val remoteDesc = SessionDescription(type, call.answerSdp)
            pc.setRemoteDescription(object : SimpleSdpObserver("setRemoteAnswer") {
                override fun onSetSuccess() {
                    if (!released) {
                        markRemoteDescriptionReady(pc)
                        flushPendingRenegotiation(pc)
                    }
                }

                override fun onSetFailure(error: String?) {
                    Log.e(TAG, "setRemoteAnswer failed: $error")
                    _connectionState.value = WebRtcConnectionState.FAILED
                }
            }, remoteDesc)
        }
    }

    private fun flushPendingRenegotiation(pc: PeerConnection) {
        if (released || !pendingRenegotiation) return
        if (pc.signalingState() == PeerConnection.SignalingState.STABLE) {
            pendingRenegotiation = false
            createAndSendOffer(pc, iceRestart = false)
        }
    }

    fun onRemoteIceCandidates(docs: List<IceCandidateDoc>) {
        if (released) return
        val pc = peerConnection ?: return
        synchronized(stateLock) {
            for (doc in docs) {
                if (doc.candidate.isBlank()) continue
                val key = "${doc.sdpMid}|${doc.sdpMLineIndex}|${doc.candidate}"
                if (!seenRemoteCandidateKeys.add(key)) continue
                val candidate = IceCandidate(doc.sdpMid, doc.sdpMLineIndex, doc.candidate)
                if (remoteDescriptionSet) {
                    pc.addIceCandidate(candidate)
                } else {
                    pendingRemoteCandidates.add(candidate)
                }
            }
        }
    }

    fun retryConnection() {
        val pc = peerConnection ?: return
        if (released) return
        if (pc.signalingState() == PeerConnection.SignalingState.STABLE) {
            _connectionState.value = WebRtcConnectionState.RECONNECTING
            createAndSendOffer(pc, iceRestart = true)
        } else {
            pendingRenegotiation = true
        }
    }

    private fun markRemoteDescriptionReady(pc: PeerConnection) {
        val queued = synchronized(stateLock) {
            remoteDescriptionSet = true
            val copy = pendingRemoteCandidates.toList()
            pendingRemoteCandidates.clear()
            copy
        }
        queued.forEach { pc.addIceCandidate(it) }
    }

    fun setMuted(muted: Boolean) {
        desiredMuted = muted
        localAudioTrack?.setEnabled(!muted)
        try {
            audioDeviceModule?.setMicrophoneMute(muted)
        } catch (_: Exception) {
        }
    }

    fun setCameraEnabled(enabled: Boolean) {
        desiredCameraOn = enabled
        localVideoTrackInternal?.setEnabled(enabled)
    }

    fun switchCamera() {
        val capturer = videoCapturer ?: return
        try {
            capturer.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
                override fun onCameraSwitchDone(isFront: Boolean) {
                    _isFrontCamera.value = isFront
                }

                override fun onCameraSwitchError(errorDescription: String?) {
                    Log.w(TAG, "Camera switch error: $errorDescription")
                }
            })
        } catch (e: Exception) {
            Log.w(TAG, "Failed to switch camera", e)
        }
    }

    fun release() {
        synchronized(stateLock) {
            if (released) return
            released = true
        }
        // Detach and release all SurfaceViewRenderers BEFORE destroying tracks, factory, or EglBase
        val renderersToRelease = synchronized(eglLock) {
            activeRenderers.toList().also { activeRenderers.clear() }
        }
        renderersToRelease.forEach { renderer ->
            try {
                localVideoTrackInternal?.removeSink(renderer)
            } catch (_: Exception) {
            }
            try {
                _remoteVideoTrack.value?.removeSink(renderer)
            } catch (_: Exception) {
            }
            try {
                renderer.clearImage()
            } catch (_: Exception) {
            }
            try {
                renderer.release()
            } catch (_: Exception) {
            }
        }
        _localVideoTrack.value = null
        _remoteVideoTrack.value = null
        _isRemoteAudioActive.value = false
        _hasLocalAudio.value = false
        _audioError.value = null
        try {
            videoCapturer?.stopCapture()
        } catch (_: Exception) {
        }
        try {
            videoCapturer?.dispose()
        } catch (_: Exception) {
        }
        videoCapturer = null
        try {
            localVideoTrackInternal?.dispose()
        } catch (_: Exception) {
        }
        localVideoTrackInternal = null
        try {
            videoSource?.dispose()
        } catch (_: Exception) {
        }
        videoSource = null
        try {
            surfaceTextureHelper?.dispose()
        } catch (_: Exception) {
        }
        surfaceTextureHelper = null
        try {
            localAudioTrack?.dispose()
        } catch (_: Exception) {
        }
        localAudioTrack = null
        remoteAudioTrack = null
        try {
            audioSource?.dispose()
        } catch (_: Exception) {
        }
        audioSource = null
        try {
            peerConnection?.close()
            peerConnection?.dispose()
        } catch (_: Exception) {
        }
        peerConnection = null
        try {
            audioDeviceModule?.release()
        } catch (_: Exception) {
        }
        audioDeviceModule = null
        try {
            factory?.dispose()
        } catch (_: Exception) {
        }
        factory = null
        val eglToRelease = synchronized(eglLock) {
            eglBaseInternal.also { eglBaseInternal = null }
        }
        try {
            eglToRelease?.release()
        } catch (_: Exception) {
        }
        _connectionState.value = WebRtcConnectionState.IDLE
    }

    private fun handleRemoteTrack(track: org.webrtc.MediaStreamTrack?) {
        when (track) {
            is VideoTrack -> {
                track.setEnabled(true)
                _remoteVideoTrack.value = track
            }
            is AudioTrack -> {
                track.setEnabled(true)
                track.setVolume(1.0)
                remoteAudioTrack = track
                _isRemoteAudioActive.value = true
                try {
                    audioDeviceModule?.setSpeakerMute(false)
                } catch (_: Exception) {
                }
            }
        }
    }

    private val peerObserver = object : PeerConnection.Observer {
        override fun onIceCandidate(candidate: IceCandidate?) {
            if (candidate == null || released) return
            onLocalIceCandidate(
                candidate.sdp,
                candidate.sdpMid.orEmpty(),
                candidate.sdpMLineIndex
            )
        }

        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
            if (released) return
            Log.d(TAG, "ICE state for call=$callId: $state")
            when (state) {
                PeerConnection.IceConnectionState.CONNECTED,
                PeerConnection.IceConnectionState.COMPLETED -> {
                    iceRestartAttempted = false
                    _connectionState.value = WebRtcConnectionState.CONNECTED
                    ensureAudioOutputActive()
                }
                PeerConnection.IceConnectionState.CHECKING,
                PeerConnection.IceConnectionState.NEW -> {
                    _connectionState.value = WebRtcConnectionState.CONNECTING
                }
                PeerConnection.IceConnectionState.DISCONNECTED -> {
                    _connectionState.value = WebRtcConnectionState.RECONNECTING
                }
                PeerConnection.IceConnectionState.FAILED -> {
                    if (isCaller && !iceRestartAttempted) {
                        iceRestartAttempted = true
                        _connectionState.value = WebRtcConnectionState.RECONNECTING
                        peerConnection?.let { pc ->
                            if (pc.signalingState() == PeerConnection.SignalingState.STABLE) {
                                createAndSendOffer(pc, iceRestart = true)
                            }
                        }
                    } else {
                        _connectionState.value = WebRtcConnectionState.FAILED
                    }
                }
                PeerConnection.IceConnectionState.CLOSED -> {
                    _connectionState.value = WebRtcConnectionState.IDLE
                }
                null -> Unit
            }
        }

        override fun onTrack(transceiver: RtpTransceiver?) {
            if (released) return
            handleRemoteTrack(transceiver?.receiver?.track())
        }

        override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
            if (released) return
            handleRemoteTrack(receiver?.track())
        }

        override fun onSignalingChange(state: PeerConnection.SignalingState?) = Unit
        override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) = Unit
        override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
        override fun onAddStream(stream: MediaStream?) {
            if (released) return
            stream?.audioTracks?.firstOrNull()?.let { handleRemoteTrack(it) }
            stream?.videoTracks?.firstOrNull()?.let { handleRemoteTrack(it) }
        }
        override fun onRemoveStream(stream: MediaStream?) = Unit
        override fun onDataChannel(channel: DataChannel?) = Unit
        override fun onRenegotiationNeeded() {
            if (released || !isCaller) return
            val pc = peerConnection ?: return
            if (remoteDescriptionSet && pc.signalingState() == PeerConnection.SignalingState.STABLE) {
                createAndSendOffer(pc, iceRestart = false)
            }
        }
    }

    private open class SimpleSdpObserver(private val label: String) : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String?) {
            Log.e(TAG, "$label create failure: $error")
        }
        override fun onSetFailure(error: String?) {
            Log.e(TAG, "$label set failure: $error")
        }
    }

    private fun parseSdpType(raw: String, fallback: SessionDescription.Type): SessionDescription.Type =
        when (raw.lowercase()) {
            "offer" -> SessionDescription.Type.OFFER
            "answer" -> SessionDescription.Type.ANSWER
            "pranswer" -> SessionDescription.Type.PRANSWER
            "rollback" -> SessionDescription.Type.ROLLBACK
            else -> fallback
        }

    companion object {
        private const val TAG = "WebRtcCallEngine"
        private const val VIDEO_WIDTH = 720
        private const val VIDEO_HEIGHT = 1280
        private const val VIDEO_FPS = 30

        @Volatile
        private var factoryInitialized = false

        private fun isRunningOnEmulator(): Boolean {
            val fingerprint = Build.FINGERPRINT.orEmpty().lowercase()
            val model = Build.MODEL.orEmpty().lowercase()
            val hardware = Build.HARDWARE.orEmpty().lowercase()
            val product = Build.PRODUCT.orEmpty().lowercase()
            return fingerprint.startsWith("generic") ||
                fingerprint.contains("vbox") ||
                fingerprint.contains("test-keys") ||
                model.contains("emulator") ||
                model.contains("sdk_gphone") ||
                model.contains("android sdk built for") ||
                hardware.contains("goldfish") ||
                hardware.contains("ranchu") ||
                product.contains("sdk")
        }

        private fun ensureFactoryInitialized(context: Context) {
            if (factoryInitialized) return
            synchronized(this) {
                if (factoryInitialized) return
                val initOptions = PeerConnectionFactory.InitializationOptions.builder(context)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
                PeerConnectionFactory.initialize(initOptions)
                factoryInitialized = true
            }
        }
    }
}
