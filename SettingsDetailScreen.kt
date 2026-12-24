package com.example.ui.screens.settings

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.SettingValueStatus
import com.example.data.repository.PersistedAppState
import com.example.data.repository.defaultChoices
import com.example.data.repository.defaultSliders
import com.example.data.repository.defaultToggles
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.DeepNavyElevated
import com.example.ui.theme.FuturisticBackdrop
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LocalNexVisualConfig
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.StatusPill
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsDetailScreen(
    section: SettingsSectionSpec,
    prefsState: PersistedAppState,
    onBack: () -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onChoice: (String, String) -> Unit,
    onSlider: (String, Float) -> Unit,
    onAction: (String) -> Unit,
    onResetSection: (toggleIds: List<String>, choiceIds: List<String>, sliderIds: List<String>) -> Unit
) {
    val accent = Color(section.accentHex)
    val primary = LocalNexVisualConfig.current.accentPreset.primary
    var pendingConfirmAction by remember { mutableStateOf<SettingItemSpec.Action?>(null) }
    var showResetSectionDialog by remember { mutableStateOf(false) }

    val defToggles = remember { defaultToggles() }
    val defChoices = remember { defaultChoices() }
    val defSliders = remember { defaultSliders() }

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
                    Text(section.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                    Text(section.subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                if (section.toggleIds.isNotEmpty() || section.choiceIds.isNotEmpty() || section.sliderIds.isNotEmpty()) {
                    IconButton(onClick = { showResetSectionDialog = true }) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset section", tint = accent)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(section.items, key = { it.id }) { item ->
                    val statusColor = when (item.status) {
                        SettingValueStatus.LOCAL -> OnlineGreen
                        SettingValueStatus.PREVIEW -> primary
                        SettingValueStatus.BACKEND -> AmberWarn
                    }

                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                item.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            StatusPill(item.status.badge, statusColor)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(item.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Spacer(Modifier.height(10.dp))

                        when (item) {
                            is SettingItemSpec.Toggle -> {
                                val checked = prefsState.toggles[item.id] ?: defToggles[item.id] ?: false
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        if (checked) "Enabled" else "Disabled",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (checked) accent else TextSecondary
                                    )
                                    Switch(
                                        checked = checked,
                                        onCheckedChange = { onToggle(item.id, it) },
                                        colors = SwitchDefaults.colors(checkedTrackColor = accent)
                                    )
                                }
                            }
                            is SettingItemSpec.Choice -> {
                                var expanded by remember { mutableStateOf(false) }
                                val current = prefsState.choices[item.id] ?: defChoices[item.id] ?: item.options.first()
                                Box {
                                    Surface(
                                        onClick = { expanded = true },
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White.copy(alpha = 0.09f),
                                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(current, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Select option", tint = accent)
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = expanded,
                                        onDismissRequest = { expanded = false },
                                        containerColor = DeepNavyElevated
                                    ) {
                                        item.options.forEach { option ->
                                            DropdownMenuItem(
                                                text = { Text(option, color = TextPrimary) },
                                                onClick = {
                                                    onChoice(item.id, option)
                                                    expanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            is SettingItemSpec.Slider -> {
                                val value = prefsState.sliders[item.id] ?: defSliders[item.id] ?: item.range.start
                                val label = if (item.unitLabel == "%") {
                                    "${(value * 100).toInt()}%"
                                } else {
                                    "${value.toInt()} ${item.unitLabel}"
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Value", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = accent)
                                }
                                Slider(
                                    value = value,
                                    onValueChange = { onSlider(item.id, it) },
                                    valueRange = item.range,
                                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                                )
                            }
                            is SettingItemSpec.Action -> {
                                Surface(
                                    onClick = {
                                        if (item.requiresConfirmation) pendingConfirmAction = item
                                        else onAction(item.id)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = accent.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Box(modifier = Modifier.padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                                        Text(item.buttonLabel, style = MaterialTheme.typography.labelLarge, color = accent)
                                    }
                                }
                            }
                            is SettingItemSpec.Info -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                                ) {
                                    Text(
                                        item.valueText,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingConfirmAction?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingConfirmAction = null },
            containerColor = DeepNavyElevated,
            title = { Text(action.title, color = TextPrimary) },
            text = { Text(action.description, color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    onAction(action.id)
                    pendingConfirmAction = null
                }) { Text("Confirm", color = accent) }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmAction = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (showResetSectionDialog) {
        AlertDialog(
            onDismissRequest = { showResetSectionDialog = false },
            containerColor = DeepNavyElevated,
            title = { Text("Reset ${section.title}?", color = TextPrimary) },
            text = { Text("Restore toggles, selections, and sliders in this section to defaults.", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    onResetSection(section.toggleIds, section.choiceIds, section.sliderIds)
                    showResetSectionDialog = false
                }) { Text("Reset", color = accent) }
            },
            dismissButton = {
                TextButton(onClick = { showResetSectionDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}
