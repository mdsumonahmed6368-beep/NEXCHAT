package com.example.ui.screens.home

import android.Manifest
import android.content.pm.PackageManager
import android.view.SurfaceView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ActiveCallState
import com.example.data.rtc.AgoraCallManager
import com.example.ui.theme.AvatarOrb
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.FuturisticBackdrop
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LocalNexVisualConfig
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.StatusPill
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

@Composable
fun ActiveCallOverlay(
    call: ActiveCallState,
    onAccept: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onEnd: () -> Unit
) {
    val context = LocalContext.current
    val primary = LocalNexVisualConfig.current.accentPreset.primary
    val secondary = LocalNexVisualConfig.current.accentPreset.secondary

    val scope = rememberCoroutineScope()
    val agoraManager = remember(call.channelName) { AgoraCallManager(context) }
    val rtcStatus by agoraManager.status.collectAsStateWithLifecycle()

    val requiredPermissions = remember(call.isVideo) {
        if (call.isVideo) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        else arrayOf(Manifest.permission.RECORD_AUDIO)
    }

    var permissionsGranted by remember {
        mutableStateOf(
            requiredPermissions.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    var permissionDeniedMsg by remember { mutableStateOf<String?>(null) }
    var pendingAcceptAfterPerm by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val allGranted = requiredPermissions.all { grants[it] == true }
        permissionsGranted = allGranted
        if (!allGranted) {
            pendingAcceptAfterPerm = false
            permissionDeniedMsg = if (call.isVideo) {
                "Microphone and Camera permissions are required for live video calls."
            } else {
                "Microphone permission is required for live audio calls."
            }
        } else {
            permissionDeniedMsg = null
            if (pendingAcceptAfterPerm) {
                pendingAcceptAfterPerm = false
                onAccept()
            }
        }
    }

    LaunchedEffect(call.isConnected, permissionsGranted) {
        if (call.isConnected && !permissionsGranted) {
            permLauncher.launch(requiredPermissions)
        }
    }

    LaunchedEffect(call.isConnected, permissionsGranted, call.channelName) {
        if (call.isConnected && permissionsGranted && !rtcStatus.isJoined) {
            agoraManager.joinChannel(channelName = call.channelName, isVideo = call.isVideo)
        }
    }

    LaunchedEffect(call.isMuted) { agoraManager.setMuted(call.isMuted) }
    LaunchedEffect(call.isSpeaker) { agoraManager.setSpeaker(call.isSpeaker) }
    LaunchedEffect(call.isCameraOff) {
        if (call.isVideo) agoraManager.setCameraEnabled(!call.isCameraOff)
    }

    DisposableEffect(agoraManager) {
        onDispose { agoraManager.leaveAndDestroy() }
    }

    val minutes = call.elapsedSeconds / 60
    val seconds = call.elapsedSeconds % 60
    val timer = "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"

    val remoteUid = rtcStatus.remoteUid
    val showRemoteVideo = call.isVideo && call.isConnected && remoteUid != null && rtcStatus.remoteVideoEnabled

    Box(modifier = Modifier.fillMaxSize()) {
        // Background: either live remote video or futuristic glass backdrop
        if (call.isVideo && call.isConnected && rtcStatus.remoteVideoEnabled && remoteUid != null) {
            AndroidView(
                factory = { ctx ->
                    SurfaceView(ctx).also { view ->
                        agoraManager.attachRemoteVideo(view, remoteUid)
                    }
                },
                update = { view -> agoraManager.attachRemoteVideo(view, remoteUid) },
                modifier = Modifier.fillMaxSize()
            )
            // Subtle dark scrim for readable controls
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x880A1128), Color.Transparent, Color(0xBB0A1128))
                        )
                    )
            )
        } else {
            FuturisticBackdrop {}
        }

        // Local PiP Camera Preview (Video Calls)
        if (call.isVideo && call.isConnected && permissionsGranted && !call.isCameraOff && rtcStatus.isConfigured) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 72.dp, end = 16.dp)
                    .width(108.dp)
                    .height(154.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.5.dp, primary.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
            ) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceView(ctx).apply {
                            setZOrderMediaOverlay(true)
                            agoraManager.attachLocalVideo(this)
                        }
                    },
                    update = { view ->
                        if (rtcStatus.isJoined) {
                            agoraManager.attachLocalVideo(view)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Status Header
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val modeTag = if (rtcStatus.usingTokenServer) "TOKEN" else "TEST"
                val badgeText = when {
                    call.isIncoming -> "INCOMING ${if (call.isVideo) "VIDEO" else "VOICE"} CALL"
                    !rtcStatus.isConfigured -> "AGORA SETUP REQUIRED"
                    rtcStatus.remoteUid != null -> "LIVE · $modeTag · ${if (call.isVideo) "VIDEO" else "AUDIO"}"
                    else -> "${rtcStatus.connectionState.uppercase()} · $modeTag"
                }
                val badgeColor = when {
                    !rtcStatus.isConfigured || rtcStatus.errorMessage != null -> ErrorRose
                    rtcStatus.remoteUid != null -> OnlineGreen
                    !rtcStatus.usingTokenServer -> Color(0xFFFFC145)
                    else -> primary
                }
                StatusPill(label = badgeText, color = badgeColor)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Channel: ${call.channelName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            // Center Avatar (hidden when remote video fills screen)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!showRemoteVideo) {
                    Box(
                        modifier = Modifier
                            .size(152.dp)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(primary.copy(alpha = 0.25f), secondary.copy(alpha = 0.12f), Color.Transparent)))
                            .border(2.dp, primary.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        AvatarOrb(initials = call.initials, size = 108.dp, primaryColor = primary, secondaryColor = secondary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(call.name, style = MaterialTheme.typography.displayMedium, color = TextPrimary, textAlign = TextAlign.Center)
                }
                val liveConnected = call.peerAnswered || rtcStatus.remoteUid != null
                Text(
                    text = when {
                        call.isIncoming -> "Ringing..."
                        !liveConnected && rtcStatus.errorMessage != null -> "Call Issue"
                        !liveConnected -> call.statusLabel.ifBlank { "Ringing..." }
                        else -> timer
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (showRemoteVideo) Color.White else primary
                )

                val activeError = permissionDeniedMsg ?: rtcStatus.errorMessage
                if (!activeError.isNullOrBlank()) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = ErrorRose.copy(alpha = 0.6f)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = ErrorRose, modifier = Modifier.size(18.dp))
                                Text(activeError, style = MaterialTheme.typography.bodySmall, color = ErrorRose)
                            }
                            if (permissionDeniedMsg != null) {
                                Surface(
                                    onClick = { permLauncher.launch(requiredPermissions) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = primary.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, primary.copy(alpha = 0.5f)),
                                    modifier = Modifier.height(48.dp).testTag("call_retry_permissions_button")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Grant Permissions", style = MaterialTheme.typography.labelLarge, color = primary)
                                    }
                                }
                            } else if (rtcStatus.isConfigured && !rtcStatus.isJoined) {
                                Surface(
                                    onClick = {
                                        scope.launch {
                                            agoraManager.joinChannel(channelName = call.channelName, isVideo = call.isVideo)
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = primary.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, primary.copy(alpha = 0.5f)),
                                    modifier = Modifier.height(48.dp).testTag("call_retry_connect_button")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Retry Call", style = MaterialTheme.typography.labelLarge, color = primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Controls Bar
            if (call.isIncoming) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onEnd,
                        shape = CircleShape,
                        color = ErrorRose,
                        modifier = Modifier.size(68.dp).testTag("call_decline_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.CallEnd, contentDescription = "Decline call", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                    Surface(
                        onClick = {
                            if (permissionsGranted) {
                                onAccept()
                            } else {
                                pendingAcceptAfterPerm = true
                                permLauncher.launch(requiredPermissions)
                            }
                        },
                        shape = CircleShape,
                        color = OnlineGreen,
                        modifier = Modifier.size(68.dp).testTag("call_accept_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Call, contentDescription = "Accept call", tint = DeepNavy, modifier = Modifier.size(28.dp))
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CallControlCircle(
                        icon = if (call.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        desc = "Toggle mute",
                        active = call.isMuted,
                        primary = primary,
                        testTag = "call_toggle_mute_button",
                        onClick = onToggleMute
                    )
                    if (call.isVideo) {
                        CallControlCircle(
                            icon = if (call.isCameraOff) Icons.Rounded.VideocamOff else Icons.Rounded.Videocam,
                            desc = "Toggle camera",
                            active = call.isCameraOff,
                            primary = primary,
                            testTag = "call_toggle_camera_button",
                            onClick = onToggleCamera
                        )
                    }
                    Surface(
                        onClick = onEnd,
                        shape = CircleShape,
                        color = ErrorRose,
                        modifier = Modifier.size(66.dp).testTag("call_end_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.CallEnd, contentDescription = "End call", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                    if (call.isVideo) {
                        CallControlCircle(
                            icon = Icons.Rounded.Cameraswitch,
                            desc = "Flip camera",
                            active = false,
                            primary = primary,
                            testTag = "call_flip_camera_button",
                            onClick = { agoraManager.switchCamera() }
                        )
                    }
                    CallControlCircle(
                        icon = if (call.isSpeaker) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        desc = "Toggle speaker",
                        active = call.isSpeaker,
                        primary = primary,
                        testTag = "call_toggle_speaker_button",
                        onClick = onToggleSpeaker
                    )
                }
            }
        }
    }
}

@Composable
private fun CallControlCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    active: Boolean,
    primary: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) primary.copy(alpha = 0.36f) else Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, if (active) primary.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.24f)),
        modifier = Modifier.size(54.dp).testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = desc, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}
