package com.example.ui.screens.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.FuturisticBackdrop
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GradientPreset
import com.example.ui.theme.NexFontOption
import com.example.ui.theme.NexVisualConfig
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ThemeStudioScreen(
    config: NexVisualConfig,
    onUpdate: ((NexVisualConfig) -> NexVisualConfig) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit
) {
    val primary = config.accentPreset.primary
    val secondary = config.accentPreset.secondary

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
                    Text("Theme Studio", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                    Text("Saved live across the entire app", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                IconButton(onClick = onReset) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reset theme", tint = primary)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Live Preview Card
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = primary.copy(alpha = 0.55f)
                    ) {
                        Text("LIVE CHAT PREVIEW", style = MaterialTheme.typography.labelSmall, color = primary)
                        Spacer(Modifier.height(10.dp))
                        val bubbleRadius = when (config.bubbleStyle) {
                            "Sharp Cyber" -> 8.dp
                            "Soft Card" -> 22.dp
                            else -> 18.dp
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(bubbleRadius))
                                .background(Color.White.copy(alpha = config.glassAlpha))
                                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(bubbleRadius))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text("Glass alpha ${(config.glassAlpha * 100).toInt()}% looks ultra crisp!", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .align(Alignment.End)
                                .clip(RoundedCornerShape(bubbleRadius))
                                .background(Brush.horizontalGradient(listOf(primary.copy(alpha = 0.32f), secondary.copy(alpha = 0.36f))))
                                .border(1.dp, primary.copy(alpha = 0.5f), RoundedCornerShape(bubbleRadius))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text("Neon glow ${(config.neonGlowIntensity * 100).toInt()}% ✨", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                    }
                }

                // Accent Colors
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Accent Color Palette", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AccentPreset.entries.forEach { preset ->
                                val selected = preset == config.accentPreset
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onUpdate { it.copy(accentPreset = preset) } }
                                        .padding(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(preset.primary, preset.secondary)))
                                            .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else Color.White.copy(alpha = 0.25f), CircleShape)
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(preset.label, style = MaterialTheme.typography.labelSmall, color = if (selected) primary else TextSecondary)
                                }
                            }
                        }
                    }
                }

                // Background Gradients
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Background Atmosphere", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GradientPreset.entries.forEach { preset ->
                                val selected = preset == config.gradientPreset
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onUpdate { it.copy(gradientPreset = preset) } }
                                        .padding(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(74.dp)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Brush.verticalGradient(listOf(preset.top, preset.middle, preset.bottom)))
                                            .border(if (selected) 2.dp else 1.dp, if (selected) primary else Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(preset.label, style = MaterialTheme.typography.labelSmall, color = if (selected) primary else TextSecondary)
                                }
                            }
                        }
                    }
                }

                // Typography
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Font Family & Scale", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NexFontOption.entries.forEach { opt ->
                                FilterChip(
                                    selected = opt == config.fontOption,
                                    onClick = { onUpdate { it.copy(fontOption = opt) } },
                                    label = { Text(opt.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = primary.copy(alpha = 0.22f),
                                        selectedLabelColor = primary
                                    )
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        StudioSlider(
                            label = "Font Size",
                            valueLabel = "${(config.fontScale * 100).toInt()}%",
                            value = config.fontScale,
                            range = 0.85f..1.20f,
                            color = primary,
                            onValueChange = { v -> onUpdate { it.copy(fontScale = v) } }
                        )
                    }
                }

                // Sliders: Glass Alpha, Neon Glow, Corner Radius
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        StudioSlider(
                            label = "Glass Surface Opacity",
                            valueLabel = "${(config.glassAlpha * 100).toInt()}%",
                            value = config.glassAlpha,
                            range = 0.06f..0.20f,
                            color = primary,
                            onValueChange = { v -> onUpdate { it.copy(glassAlpha = v) } }
                        )
                        Spacer(Modifier.height(10.dp))
                        StudioSlider(
                            label = "Neon Glow Intensity",
                            valueLabel = "${(config.neonGlowIntensity * 100).toInt()}%",
                            value = config.neonGlowIntensity,
                            range = 0f..1f,
                            color = secondary,
                            onValueChange = { v -> onUpdate { it.copy(neonGlowIntensity = v) } }
                        )
                        Spacer(Modifier.height(10.dp))
                        StudioSlider(
                            label = "Corner Radius",
                            valueLabel = "${config.cornerRadiusDp.toInt()} dp",
                            value = config.cornerRadiusDp,
                            range = 8f..28f,
                            color = primary,
                            onValueChange = { v -> onUpdate { it.copy(cornerRadiusDp = v) } }
                        )
                    }
                }

                // Bubble Style, Nav Bar, Wallpaper, Icon, Sound
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        ChoiceChipsGroup(
                            title = "Message Bubble Style",
                            options = listOf("Glass Pill", "Sharp Cyber", "Soft Card", "Outline Neon"),
                            selected = config.bubbleStyle,
                            onSelect = { v -> onUpdate { it.copy(bubbleStyle = v) } }
                        )
                        Spacer(Modifier.height(12.dp))
                        ChoiceChipsGroup(
                            title = "Navigation Bar Style",
                            options = listOf("Floating Glass", "Edge Dock"),
                            selected = config.navBarStyle,
                            onSelect = { v -> onUpdate { it.copy(navBarStyle = v) } }
                        )
                        Spacer(Modifier.height(12.dp))
                        ChoiceChipsGroup(
                            title = "Chat Wallpaper (Preview)",
                            options = listOf("Orbital Grid", "Deep Cosmos", "Aurora Mist", "Minimal Dark"),
                            selected = config.wallpaperStyle,
                            onSelect = { v -> onUpdate { it.copy(wallpaperStyle = v) } }
                        )
                        Spacer(Modifier.height(12.dp))
                        ChoiceChipsGroup(
                            title = "Notification Sound (Preview)",
                            options = listOf("Pulse Chime", "Cyan Drop", "Subtle Glass", "Silent"),
                            selected = config.notificationSound,
                            onSelect = { v -> onUpdate { it.copy(notificationSound = v) } }
                        )
                        Spacer(Modifier.height(12.dp))
                        ChoiceChipsGroup(
                            title = "App Icon Style (Preview)",
                            options = listOf("Prism Cyan", "Midnight Violet", "Stealth Carbon", "Aurora Mint"),
                            selected = config.appIconStyle,
                            onSelect = { v -> onUpdate { it.copy(appIconStyle = v) } }
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Smooth UI Animations", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text("Orbital pulses, glass transitions & motion cues", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            Switch(
                                checked = config.animationsEnabled,
                                onCheckedChange = { v -> onUpdate { it.copy(animationsEnabled = v) } },
                                colors = SwitchDefaults.colors(checkedTrackColor = primary)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    color: Color,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(valueLabel, style = MaterialTheme.typography.labelSmall, color = color)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color)
        )
    }
}

@Composable
private fun ChoiceChipsGroup(
    title: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    val primary = com.example.ui.theme.LocalNexVisualConfig.current.accentPreset.primary
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { option ->
                FilterChip(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    label = { Text(option) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = primary.copy(alpha = 0.22f),
                        selectedLabelColor = primary
                    )
                )
            }
        }
    }
}
