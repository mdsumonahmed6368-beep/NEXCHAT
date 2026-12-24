package com.example.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CallDirection
import com.example.data.model.CallRecord
import com.example.data.model.DirectoryUser
import com.example.data.rtc.AgoraCallManager
import com.example.data.rtc.AgoraTokenClient
import com.example.ui.theme.AvatarOrb
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassOutlinedButton
import com.example.ui.theme.LocalNexVisualConfig
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.StatusPill
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CallsScreen(
    calls: List<CallRecord>,
    directory: List<DirectoryUser>,
    onStartCall: (name: String, initials: String, isVideo: Boolean, peerUid: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableStateOf("All") }
    var showDialPicker by remember { mutableStateOf(false) }
    var dialAsVideo by remember { mutableStateOf(false) }
    val primary = LocalNexVisualConfig.current.accentPreset.primary
    val agoraReady = remember { AgoraCallManager.isAgoraConfigured() }
    val tokenServerReady = remember { AgoraTokenClient.isTokenServerConfigured() }
    val statusLabel = when {
        agoraReady && tokenServerReady -> "TOKEN SERVER"
        agoraReady -> "AGORA TEST"
        else -> "SETUP"
    }
    val statusColor = when {
        agoraReady && tokenServerReady -> OnlineGreen
        agoraReady -> Color(0xFFFFC145)
        else -> ErrorRose
    }
    val subtitleText = when {
        agoraReady && tokenServerReady -> "1:1 Agora RTC · Secure token renewal"
        agoraReady -> "1:1 Agora RTC · Dev/test mode (add token URL)"
        else -> "Add AGORA_APP_ID in Secrets for live calls"
    }

    val filtered = remember(calls, filter) {
        when (filter) {
            "Missed" -> calls.filter { it.direction == CallDirection.MISSED }
            "Video" -> calls.filter { it.isVideo }
            "Groups" -> calls.filter { it.isGroup }
            else -> calls
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Calls", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                Text(
                    subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (agoraReady) TextSecondary else ErrorRose
                )
            }
            StatusPill(statusLabel, statusColor)
        }
        Spacer(Modifier.height(12.dp))

        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = primary.copy(alpha = 0.4f)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassOutlinedButton(
                    text = "Voice Call",
                    onClick = {
                        dialAsVideo = false
                        showDialPicker = true
                    },
                    leadingIcon = Icons.Rounded.Call,
                    modifier = Modifier.weight(1f)
                )
                GlassOutlinedButton(
                    text = "Video Call",
                    onClick = {
                        dialAsVideo = true
                        showDialPicker = true
                    },
                    leadingIcon = Icons.Rounded.Videocam,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Missed", "Video", "Groups").forEach { tab ->
                FilterChip(
                    selected = filter == tab,
                    onClick = { filter = tab },
                    label = { Text(tab) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = primary.copy(alpha = 0.2f),
                        selectedLabelColor = primary
                    )
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "No call records yet. Calls you place or log sync securely to your account.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(filtered, key = { it.id }) { call ->
                    val dirIcon = when (call.direction) {
                        CallDirection.INCOMING -> Icons.AutoMirrored.Rounded.CallReceived
                        CallDirection.OUTGOING -> Icons.AutoMirrored.Rounded.CallMade
                        CallDirection.MISSED -> Icons.AutoMirrored.Rounded.CallMissed
                    }
                    val dirTint = if (call.direction == CallDirection.MISSED) ErrorRose else OnlineGreen

                    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AvatarOrb(
                                initials = call.initials,
                                size = 48.dp,
                                primaryColor = Color(call.primaryColorHex),
                                secondaryColor = Color(call.secondaryColorHex)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    call.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (call.direction == CallDirection.MISSED) ErrorRose else TextPrimary
                                )
                                Spacer(Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(dirIcon, contentDescription = null, tint = dirTint, modifier = Modifier.size(14.dp))
                                    Text("${call.timestampLabel} · ${call.durationLabel}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                            IconButton(
                                onClick = { onStartCall(call.name, call.initials, call.isVideo, call.peerUid) },
                                modifier = Modifier.testTag("call_back_${call.id}")
                            ) {
                                Icon(
                                    imageVector = if (call.isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                    contentDescription = "Call back",
                                    tint = primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialPicker) {
        NewDirectChatDialog(
            directory = directory,
            onDismiss = { showDialPicker = false },
            onSelectPeer = { peer ->
                onStartCall(peer.displayName, peer.initials, dialAsVideo, peer.userId)
            }
        )
    }
}
