package com.example.data.rtc

import android.content.Context
import android.util.Log
import android.view.SurfaceView
import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig
import io.agora.rtc2.video.VideoCanvas
import io.agora.rtc2.video.VideoEncoderConfiguration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "AgoraCallManager"
private const val PLACEHOLDER_APP_ID = "MY_AGORA_APP_ID"
private const val PLACEHOLDER_TEMP_TOKEN = "OPTIONAL_AGORA_TOKEN"

data class AgoraCallStatus(
    val isConfigured: Boolean = AgoraCallManager.isAgoraConfigured(),
    val usingTokenServer: Boolean = AgoraTokenClient.isTokenServerConfigured(),
    val isJoined: Boolean = false,
    val remoteUid: Int? = null,
    val remoteVideoEnabled: Boolean = false,
    val connectionState: String = "Idle",
    val errorMessage: String? = null
)

/**
 * Manages a real Agora RTC Engine session for 1:1 audio/video calling.
 *
 * Security model:
 * - No Agora App Certificate is ever bundled in the APK.
 * - Prefers short-lived tokens fetched from AGORA_TOKEN_SERVER_URL with Firebase ID token auth.
 * - Automatically renews expiring tokens via IRtcEngineEventHandler.onTokenPrivilegeWillExpire.
 * - Falls back to optional dev-only AGORA_TEMP_TOKEN / App ID Testing Mode when token server URL is unset.
 */
class AgoraCallManager(
    private val context: Context,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private var engine: RtcEngine? = null
    private var currentChannel: String? = null
    private var currentNumericUid: Int = 0
    private var isJoining: Boolean = false
    private var currentIsVideo: Boolean = false
    private var pendingLocalSurface: SurfaceView? = null
    private var pendingRemoteSurface: Pair<SurfaceView, Int>? = null
    private var managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _status = MutableStateFlow(AgoraCallStatus())
    val status: StateFlow<AgoraCallStatus> = _status.asStateFlow()

    companion object {
        fun isAgoraConfigured(): Boolean {
            val appId = BuildConfig.AGORA_APP_ID.trim()
            return appId.isNotEmpty() && appId != PLACEHOLDER_APP_ID
        }

        private fun devTempTokenOrEmpty(): String {
            val token = BuildConfig.AGORA_TEMP_TOKEN.trim()
            return if (token == PLACEHOLDER_TEMP_TOKEN) "" else token
        }
    }

    private val rtcEventHandler = object : IRtcEngineEventHandler() {
        override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
            Log.i(TAG, "Joined Agora channel=$channel uid=$uid elapsed=${elapsed}ms")
            currentNumericUid = uid
            try {
                engine?.setEnableSpeakerphone(currentIsVideo)
            } catch (t: Throwable) {
                Log.w(TAG, "post-join speaker route error: ${t.message}")
            }
            _status.value = _status.value.copy(
                isJoined = true,
                connectionState = "Waiting for peer...",
                errorMessage = null
            )
        }

        override fun onUserJoined(uid: Int, elapsed: Int) {
            Log.i(TAG, "Remote user joined uid=$uid")
            _status.value = _status.value.copy(
                remoteUid = uid,
                connectionState = "Connected · Live"
            )
            pendingRemoteSurface?.let { (view, targetUid) ->
                if (targetUid == uid) {
                    attachRemoteVideo(view, uid)
                }
            }
        }

        override fun onUserOffline(uid: Int, reason: Int) {
            Log.i(TAG, "Remote user offline uid=$uid reason=$reason")
            if (_status.value.remoteUid == uid) {
                _status.value = _status.value.copy(
                    remoteUid = null,
                    remoteVideoEnabled = false,
                    connectionState = "Peer left call"
                )
            }
        }

        override fun onRemoteVideoStateChanged(uid: Int, state: Int, reason: Int, elapsed: Int) {
            Log.i(TAG, "Remote video state uid=$uid state=$state reason=$reason")
            when (state) {
                Constants.REMOTE_VIDEO_STATE_STARTING,
                Constants.REMOTE_VIDEO_STATE_DECODING -> {
                    _status.value = _status.value.copy(
                        remoteUid = uid,
                        remoteVideoEnabled = true,
                        connectionState = "Connected · HD Video"
                    )
                }
                Constants.REMOTE_VIDEO_STATE_STOPPED,
                Constants.REMOTE_VIDEO_STATE_FAILED -> {
                    if (_status.value.remoteUid == uid) {
                        _status.value = _status.value.copy(remoteVideoEnabled = false)
                    }
                }
            }
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun onFirstRemoteVideoDecoded(uid: Int, width: Int, height: Int, elapsed: Int) {
            Log.i(TAG, "First remote video decoded uid=$uid ${width}x${height}")
            _status.value = _status.value.copy(
                remoteUid = uid,
                remoteVideoEnabled = true,
                connectionState = "Connected · HD Video"
            )
        }

        override fun onUserMuteVideo(uid: Int, muted: Boolean) {
            if (_status.value.remoteUid == uid) {
                _status.value = _status.value.copy(remoteVideoEnabled = !muted)
            }
        }

        override fun onTokenPrivilegeWillExpire(token: String?) {
            val channel = currentChannel ?: return
            Log.i(TAG, "Agora token will expire soon; requesting renewal for channel=$channel")
            managerScope.launch {
                when (val renewed = AgoraTokenClient.fetchToken(channel, currentNumericUid, auth)) {
                    is AgoraTokenResult.Success -> {
                        val rc = engine?.renewToken(renewed.token) ?: -1
                        if (rc != 0) {
                            _status.value = _status.value.copy(
                                errorMessage = "Unable to renew Agora token ($rc)."
                            )
                        }
                    }
                    is AgoraTokenResult.NotConfigured -> {
                        _status.value = _status.value.copy(
                            errorMessage = "Call token expiring soon. Configure AGORA_TOKEN_SERVER_URL for renewal."
                        )
                    }
                    is AgoraTokenResult.Error -> {
                        _status.value = _status.value.copy(errorMessage = renewed.message)
                    }
                }
            }
        }

        override fun onError(err: Int) {
            Log.e(TAG, "Agora RTC error code=$err")
            val msg = when (err) {
                101 -> "Invalid AGORA_APP_ID. Check Secrets panel in AI Studio."
                109, 110 -> "Agora token expired or invalid. Configure AGORA_TOKEN_SERVER_URL or refresh AGORA_TEMP_TOKEN."
                119 -> "Agora token required for this project. Configure AGORA_TOKEN_SERVER_URL or enable Testing Mode."
                else -> "Agora call error ($err)."
            }
            _status.value = _status.value.copy(errorMessage = msg, connectionState = "Error")
        }

        override fun onConnectionStateChanged(state: Int, reason: Int) {
            val label = when (state) {
                Constants.CONNECTION_STATE_CONNECTING -> "Connecting..."
                Constants.CONNECTION_STATE_CONNECTED -> {
                    if (_status.value.remoteUid != null) "Connected · Live" else "Live · Waiting for peer"
                }
                Constants.CONNECTION_STATE_RECONNECTING -> "Reconnecting..."
                Constants.CONNECTION_STATE_FAILED -> "Connection failed ($reason)"
                else -> "Disconnected"
            }
            _status.value = _status.value.copy(connectionState = label)
        }
    }

    suspend fun joinChannel(channelName: String, isVideo: Boolean, numericUid: Int = 0): Boolean {
        if (isJoining || (_status.value.isJoined && currentChannel == channelName)) return true
        if (!isAgoraConfigured()) {
            _status.value = AgoraCallStatus(
                isConfigured = false,
                usingTokenServer = AgoraTokenClient.isTokenServerConfigured(),
                connectionState = "Setup required",
                errorMessage = "Add AGORA_APP_ID in AI Studio Secrets to enable live audio/video calling."
            )
            return false
        }

        isJoining = true
        currentIsVideo = isVideo
        _status.value = _status.value.copy(
            isConfigured = true,
            usingTokenServer = AgoraTokenClient.isTokenServerConfigured(),
            connectionState = if (AgoraTokenClient.isTokenServerConfigured()) "Authorizing..." else "Connecting...",
            errorMessage = null
        )

        // Resolve token securely from backend server when configured
        val resolvedToken: String? = when (val tokenResult = AgoraTokenClient.fetchToken(channelName, numericUid, auth)) {
            is AgoraTokenResult.Success -> tokenResult.token
            is AgoraTokenResult.NotConfigured -> devTempTokenOrEmpty().takeIf { it.isNotEmpty() }
            is AgoraTokenResult.Error -> {
                isJoining = false
                _status.value = _status.value.copy(
                    connectionState = "Token error",
                    errorMessage = tokenResult.message
                )
                return false
            }
        }

        return try {
            currentChannel = channelName
            currentNumericUid = numericUid
            val rtc = ensureEngine()
            rtc.setChannelProfile(Constants.CHANNEL_PROFILE_COMMUNICATION)
            rtc.enableAudio()
            rtc.setDefaultAudioRoutetoSpeakerphone(isVideo)

            if (isVideo) {
                rtc.enableVideo()
                rtc.setVideoEncoderConfiguration(
                    VideoEncoderConfiguration(
                        VideoEncoderConfiguration.VD_640x360,
                        VideoEncoderConfiguration.FRAME_RATE.FRAME_RATE_FPS_30,
                        VideoEncoderConfiguration.STANDARD_BITRATE,
                        VideoEncoderConfiguration.ORIENTATION_MODE.ORIENTATION_MODE_ADAPTIVE
                    )
                )
                pendingLocalSurface?.let { view ->
                    rtc.setupLocalVideo(VideoCanvas(view, VideoCanvas.RENDER_MODE_HIDDEN, 0))
                }
                rtc.startPreview()
            } else {
                rtc.disableVideo()
            }

            val options = ChannelMediaOptions().apply {
                clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
                publishMicrophoneTrack = true
                publishCameraTrack = isVideo
                autoSubscribeAudio = true
                autoSubscribeVideo = isVideo
            }

            val result = rtc.joinChannel(resolvedToken, channelName, numericUid, options)
            if (result != 0) {
                _status.value = _status.value.copy(
                    connectionState = "Join failed ($result)",
                    errorMessage = "Agora joinChannel returned error code $result."
                )
                false
            } else {
                _status.value = _status.value.copy(
                    isConfigured = true,
                    connectionState = "Connecting..."
                )
                true
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to initialize/join Agora RTC", t)
            _status.value = _status.value.copy(
                connectionState = "Error",
                errorMessage = t.localizedMessage ?: "Unable to start Agora RTC engine."
            )
            false
        } finally {
            isJoining = false
        }
    }

    private fun ensureEngine(): RtcEngine {
        engine?.let { return it }
        val config = RtcEngineConfig().apply {
            mContext = context.applicationContext
            mAppId = BuildConfig.AGORA_APP_ID.trim()
            mEventHandler = rtcEventHandler
        }
        return RtcEngine.create(config).also { engine = it }
    }

    fun attachLocalVideo(surfaceView: SurfaceView) {
        pendingLocalSurface = surfaceView
        val rtc = engine ?: return
        try {
            rtc.setupLocalVideo(VideoCanvas(surfaceView, VideoCanvas.RENDER_MODE_HIDDEN, 0))
            rtc.startPreview()
        } catch (t: Throwable) {
            Log.w(TAG, "attachLocalVideo error: ${t.message}")
        }
    }

    fun attachRemoteVideo(surfaceView: SurfaceView, remoteUid: Int) {
        pendingRemoteSurface = surfaceView to remoteUid
        val rtc = engine ?: return
        try {
            rtc.setupRemoteVideo(VideoCanvas(surfaceView, VideoCanvas.RENDER_MODE_HIDDEN, remoteUid))
        } catch (t: Throwable) {
            Log.w(TAG, "attachRemoteVideo error: ${t.message}")
        }
    }

    fun setMuted(muted: Boolean) {
        try {
            engine?.muteLocalAudioStream(muted)
        } catch (t: Throwable) {
            Log.w(TAG, "setMuted error: ${t.message}")
        }
    }

    fun setSpeaker(enabled: Boolean) {
        try {
            engine?.setEnableSpeakerphone(enabled)
        } catch (t: Throwable) {
            Log.w(TAG, "setSpeaker error: ${t.message}")
        }
    }

    fun setCameraEnabled(enabled: Boolean) {
        try {
            engine?.muteLocalVideoStream(!enabled)
            if (enabled) engine?.startPreview() else engine?.stopPreview()
        } catch (t: Throwable) {
            Log.w(TAG, "setCameraEnabled error: ${t.message}")
        }
    }

    fun switchCamera() {
        try {
            engine?.switchCamera()
        } catch (t: Throwable) {
            Log.w(TAG, "switchCamera error: ${t.message}")
        }
    }

    fun leaveAndDestroy() {
        managerScope.cancel()
        managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        currentChannel = null
        isJoining = false
        pendingLocalSurface = null
        pendingRemoteSurface = null
        try {
            engine?.stopPreview()
            engine?.leaveChannel()
        } catch (t: Throwable) {
            Log.w(TAG, "leaveChannel error: ${t.message}")
        }
        try {
            RtcEngine.destroy()
        } catch (t: Throwable) {
            Log.w(TAG, "RtcEngine.destroy error: ${t.message}")
        }
        engine = null
        _status.value = AgoraCallStatus(
            isConfigured = isAgoraConfigured(),
            usingTokenServer = AgoraTokenClient.isTokenServerConfigured()
        )
    }
}
