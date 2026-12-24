package com.example.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.firebase.initialsFor
import com.example.data.model.UserProfile
import com.example.ui.theme.AvatarOrb
import com.example.ui.theme.DeepNavyElevated
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassOutlinedButton
import com.example.ui.theme.LocalNexVisualConfig
import com.example.ui.theme.NeonPrimaryButton
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.StatusPill
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ProfileScreen(
    profile: UserProfile,
    lastSyncedLabel: String,
    onEditProfile: () -> Unit,
    onOpenThemeStudio: () -> Unit,
    onOpenAiStudio: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPrivacySettings: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showQrDialog by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showDeleteAccountConfirm by remember { mutableStateOf(false) }
    val primary = LocalNexVisualConfig.current.accentPreset.primary
    val secondary = LocalNexVisualConfig.current.accentPreset.secondary

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Profile", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                StatusPill("CLOUD SYNC", OnlineGreen, icon = Icons.Rounded.CloudDone)
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = primary.copy(alpha = 0.45f)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!profile.photoUri.isNullOrBlank()) {
                        AsyncImage(
                            model = profile.photoUri,
                            contentDescription = "Profile avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .border(2.dp, primary, CircleShape)
                        )
                    } else {
                        AvatarOrb(
                            initials = initialsFor(profile.displayName),
                            size = 92.dp,
                            primaryColor = primary,
                            secondaryColor = secondary,
                            isOnline = true,
                            hasUnreadRing = true
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(profile.displayName.ifBlank { "NEXCHAT User" }, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                    Text(profile.username, style = MaterialTheme.typography.labelLarge, color = primary)
                    if (profile.email.isNotBlank()) {
                        Text(profile.email, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    if (profile.bio.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            profile.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(lastSyncedLabel, style = MaterialTheme.typography.labelSmall, color = OnlineGreen)
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NeonPrimaryButton(
                            text = "Edit Profile",
                            onClick = onEditProfile,
                            leadingIcon = Icons.Rounded.Edit,
                            modifier = Modifier.weight(1f)
                        )
                        GlassOutlinedButton(
                            text = "QR Card",
                            onClick = { showQrDialog = true },
                            leadingIcon = Icons.Rounded.QrCode2,
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                }
            }
        }

        item {
            ProfileMenuRow(
                title = "Settings & Control Center",
                subtitle = "All 14 modular sections synced to your account",
                icon = Icons.Rounded.Settings,
                accent = primary,
                onClick = onOpenSettings
            )
        }
        item {
            ProfileMenuRow(
                title = "Theme Studio",
                subtitle = "Customize colors, blur, glow, fonts & corner radius",
                icon = Icons.Rounded.Palette,
                accent = secondary,
                onClick = onOpenThemeStudio
            )
        }
        item {
            ProfileMenuRow(
                title = "Gemini AI Studio & Bots",
                subtitle = "Live streaming assistant with synced thread history",
                icon = Icons.Rounded.AutoAwesome,
                accent = OnlineGreen,
                onClick = onOpenAiStudio
            )
        }
        item {
            ProfileMenuRow(
                title = "Privacy & Security",
                subtitle = "Receipts, online aura, calls & screenshot guard",
                icon = Icons.Rounded.Lock,
                accent = LocalNexVisualConfig.current.accentPreset.tertiary,
                onClick = onOpenPrivacySettings
            )
        }
        item {
            ProfileMenuRow(
                title = "Sign Out",
                subtitle = "Disconnect Google account from this device",
                icon = Icons.AutoMirrored.Rounded.Logout,
                accent = ErrorRose,
                onClick = { showSignOutConfirm = true },
                testTag = "profile_sign_out_button"
            )
        }
        item {
            ProfileMenuRow(
                title = "Delete Account",
                subtitle = "Permanently remove your profile, directory entry & auth account",
                icon = Icons.Rounded.DeleteForever,
                accent = ErrorRose,
                onClick = { showDeleteAccountConfirm = true },
                testTag = "profile_delete_account_button"
            )
        }
    }

    if (showQrDialog) {
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            containerColor = DeepNavyElevated,
            title = { Text("QR Profile Card", color = TextPrimary) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(164.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White)
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.QrCode2,
                            contentDescription = "QR code badge",
                            tint = Color(0xFF0A1128),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Text(profile.username, style = MaterialTheme.typography.titleMedium, color = primary)
                    Text(
                        "Share your username (${profile.username}) so friends can find you in the NEXCHAT directory.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showQrDialog = false }) { Text("Done", color = primary) }
            }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            containerColor = DeepNavyElevated,
            title = { Text("Sign Out?", color = TextPrimary) },
            text = { Text("Your chats, stories, AI history, and settings stay safely synced in your Google-backed NEXCHAT account.", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showSignOutConfirm = false
                    onSignOut()
                }) {
                    Text("Sign Out", color = ErrorRose)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (showDeleteAccountConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountConfirm = false },
            containerColor = DeepNavyElevated,
            title = { Text("Delete Account Permanently?", color = TextPrimary) },
            text = {
                Text(
                    "This deletes your NEXCHAT account data, directory profile, call logs, AI threads, blocked list, and Firebase Authentication login. For security, you must have signed in recently.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteAccountConfirm = false
                    onDeleteAccount()
                }) {
                    Text("Delete Forever", color = ErrorRose)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountConfirm = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun ProfileMenuRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String? = null
) {
    GlassCard(
        modifier = if (testTag != null) Modifier.fillMaxWidth().testTag(testTag) else Modifier.fillMaxWidth(),
        onClick = onClick,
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
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = TextSecondary)
        }
    }
}
