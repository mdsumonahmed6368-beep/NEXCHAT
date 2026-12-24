package com.example.ui.screens.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.WebStories
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LocalNexVisualConfig
import com.example.ui.theme.NeonPrimaryButton
import com.example.ui.theme.StatusPill
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Unauthenticated read-only shell entered when the user taps Skip on the Login screen.
 * Preserves NEXCHAT's Glassmorphism 5-tab UI without faking cloud data or bypassing Firestore rules.
 */
@Composable
fun GuestPreviewHome(
    onRequestSignIn: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(HomeTab.CHATS) }
    val primary = LocalNexVisualConfig.current.accentPreset.primary

    BackHandler(enabled = selectedTab != HomeTab.CHATS) {
        selectedTab = HomeTab.CHATS
    }

    HomeShell(
        selectedTab = selectedTab,
        onSelectTab = { selectedTab = it },
        unreadChatsCount = 0,
        missedCallsCount = 0
    ) { contentModifier ->
        Column(
            modifier = contentModifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "NEXCHAT",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                StatusPill(label = "PREVIEW MODE", color = primary, icon = Icons.Rounded.Lock)
            }

            val (icon, title, subtitle) = when (selectedTab) {
                HomeTab.CHATS -> Triple(
                    Icons.Rounded.ChatBubbleOutline,
                    "Real-Time Chats & Groups",
                    "Sign in with Google to send real-time messages, see live typing indicators, read receipts, and Gemini smart replies."
                )
                HomeTab.CALLS -> Triple(
                    Icons.Rounded.Call,
                    "1:1 Agora Audio & Video Calls",
                    "Sign in to place encrypted real-time voice and video calls and keep your call history synced."
                )
                HomeTab.COMMUNITIES -> Triple(
                    Icons.Rounded.Groups,
                    "Communities & Channels",
                    "Sign in to join public communities or create your own spaces."
                )
                HomeTab.STORIES -> Triple(
                    Icons.Rounded.WebStories,
                    "Stories & Status",
                    "Sign in to view live stories and publish your own status updates."
                )
                HomeTab.PROFILE -> Triple(
                    Icons.Rounded.PersonOutline,
                    "Guest Profile & Sync",
                    "Sign in to customize your profile, sync all 14 settings sections, and save Theme Studio presets."
                )
            }

            Spacer(Modifier.weight(0.4f))
            GuestPromptCard(
                icon = icon,
                title = title,
                subtitle = subtitle,
                onRequestSignIn = onRequestSignIn
            )
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun GuestPromptCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onRequestSignIn: () -> Unit
) {
    val primary = LocalNexVisualConfig.current.accentPreset.primary
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = primary.copy(alpha = 0.45f),
        contentPadding = PaddingValues(22.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = primary,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            NeonPrimaryButton(
                text = "Sign in with Google",
                onClick = onRequestSignIn,
                leadingIcon = Icons.AutoMirrored.Rounded.Login,
                modifier = Modifier.fillMaxWidth(),
                testTag = "guest_sign_in_button"
            )
        }
    }
}
