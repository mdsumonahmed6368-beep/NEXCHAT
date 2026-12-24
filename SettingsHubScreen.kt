package com.example.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.NexPresets
import com.example.data.model.SettingsProfilePreset
import com.example.data.repository.PersistedAppState
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.DeepNavyElevated
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.FuturisticBackdrop
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LocalNexVisualConfig
import com.example.ui.theme.NexTextField
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.StatusPill
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsHubScreen(
    prefsState: PersistedAppState,
    onBack: () -> Unit,
    onOpenSection: (String) -> Unit,
    onOpenThemeStudio: () -> Unit,
    onOpenAiStudio: () -> Unit,
    onToggleQuickSetting: (String, Boolean) -> Unit,
    onApplyProfile: (SettingsProfilePreset) -> Unit,
    onResetAll: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var showResetDialog by remember { mutableStateOf(false) }
    var showBackendBlueprint by remember { mutableStateOf(false) }
    val primary = LocalNexVisualConfig.current.accentPreset.primary
    val dndOn = prefsState.toggles["notif_dnd"] ?: false
    val aiSmartOn = prefsState.toggles["ai_smart_replies"] ?: true

    val filteredSections = remember(search) {
        if (search.isBlank()) SettingsCatalog.sections
        else SettingsCatalog.sections.filter { section ->
            section.title.contains(search, ignoreCase = true) ||
                section.subtitle.contains(search, ignoreCase = true) ||
                section.items.any {
                    it.title.contains(search, ignoreCase = true) ||
                        it.description.contains(search, ignoreCase = true)
                }
        }
    }

    FuturisticBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Control Center", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                    Text("14 modular settings sections", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                IconButton(onClick = { showResetDialog = true }) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset all settings", tint = ErrorRose)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Search all settings
                item {
                    NexTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = "Search all 14 settings sections",
                        leadingIcon = Icons.Rounded.Search,
                        testTag = "settings_search_input"
                    )
                }

                // Quick Settings Dashboard
                if (search.isBlank()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = primary.copy(alpha = 0.4f)) {
                            Text("QUICK SETTINGS DASHBOARD", style = MaterialTheme.typography.labelSmall, color = primary)
                            Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QuickTile(
                                    title = "Focus DND",
                                    subtitle = if (dndOn) "ON" else "OFF",
                                    icon = Icons.Rounded.DoNotDisturbOn,
                                    active = dndOn,
                                    onClick = { onToggleQuickSetting("notif_dnd", !dndOn) },
                                    modifier = Modifier.weight(1f)
                                )
                                QuickTile(
                                    title = "Smart AI",
                                    subtitle = if (aiSmartOn) "ON" else "OFF",
                                    icon = Icons.Rounded.AutoAwesome,
                                    active = aiSmartOn,
                                    onClick = { onToggleQuickSetting("ai_smart_replies", !aiSmartOn) },
                                    modifier = Modifier.weight(1f)
                                )
                                QuickTile(
                                    title = "Theme",
                                    subtitle = "Studio",
                                    icon = Icons.Rounded.Palette,
                                    active = true,
                                    onClick = onOpenThemeStudio,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Settings Profiles
                    item {
                        Text("Settings Profiles", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NexPresets.settingsProfiles.forEach { preset ->
                                val active = preset.id == prefsState.activeSettingsProfileId
                                GlassCard(
                                    modifier = Modifier.width(156.dp),
                                    borderColor = if (active) primary else Color.White.copy(alpha = 0.18f),
                                    contentPadding = PaddingValues(12.dp),
                                    onClick = { onApplyProfile(preset) }
                                ) {
                                    Text(preset.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = if (active) primary else TextPrimary)
                                    Text(preset.subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                        }
                    }

                    // Live Cloud Sync Banner
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = OnlineGreen.copy(alpha = 0.45f),
                            onClick = { showBackendBlueprint = true }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = OnlineGreen)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Cloud Sync Active · Firebase Firestore", style = MaterialTheme.typography.titleSmall, color = OnlineGreen)
                                    Text("${prefsState.lastSyncedLabel}. Settings, chats & AI threads stay synced.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("All Sections (${filteredSections.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusPill("CLOUD", OnlineGreen)
                            StatusPill("LIVE AI", primary)
                        }
                    }
                }

                items(filteredSections, key = { it.id }) { section ->
                    val accent = Color(section.accentHex)
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_section_${section.id}"),
                        onClick = { onOpenSection(section.id) },
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(accent.copy(alpha = 0.16f))
                                    .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(section.icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(section.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                                Text(section.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = TextSecondary)
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = DeepNavyElevated,
            title = { Text("Reset All Local Settings?", color = TextPrimary) },
            text = {
                Text("This restores all 14 settings sections and Theme Studio visual values back to defaults.", color = TextSecondary)
            },
            confirmButton = {
                TextButton(onClick = {
                    onResetAll()
                    showResetDialog = false
                }) { Text("Reset All", color = ErrorRose) }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (showBackendBlueprint) {
        AlertDialog(
            onDismissRequest = { showBackendBlueprint = false },
            containerColor = DeepNavyElevated,
            title = { Text("NEXCHAT Cloud Architecture", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Authenticated via Google Sign-In (Credential Manager) and synced in real time via Cloud Firestore with zero-trust security rules.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    listOf(
                        "users/{uid} — private profile, theme & 14 settings sections",
                        "directory/{uid} — non-PII user search directory",
                        "conversations/{cid}/messages — real-time 1:1 & group chats",
                        "users/{uid}/calls — synced call history logs",
                        "communities/{id} — public groups, channels & vaults",
                        "stories/{id} — live status posts & reactions",
                        "users/{uid}/ai_threads — synced Gemini AI conversations"
                    ).forEach { line ->
                        Text("• $line", style = MaterialTheme.typography.labelSmall, color = primary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackendBlueprint = false }) { Text("Close", color = primary) }
            }
        )
    }
}

@Composable
private fun QuickTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = LocalNexVisualConfig.current.accentPreset.primary
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (active) primary.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, if (active) primary.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.16f)),
        modifier = modifier.height(74.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start
        ) {
            Icon(icon, contentDescription = title, tint = if (active) primary else TextSecondary, modifier = Modifier.size(20.dp))
            Column {
                Text(title, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = if (active) primary else TextSecondary)
            }
        }
    }
}
