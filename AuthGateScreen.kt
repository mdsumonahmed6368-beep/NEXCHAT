package com.example.ui.screens.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.firebase.GoogleSignInButton
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.FuturisticBackdrop
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassOutlinedButton
import com.example.ui.theme.LocalNexVisualConfig
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.StatusPill
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Frame-0 visible entry and real Google Sign-In gate.
 * Renders immediately at full opacity (no alpha-0 splash delay).
 */
@Composable
fun AuthGateScreen(
    loading: Boolean,
    errorMessage: String?,
    title: String = "Sign in to NEXCHAT",
    onBack: (() -> Unit)? = null,
    onSkip: (() -> Unit)? = null,
    onGoogleSignIn: () -> Unit
) {
    val config = LocalNexVisualConfig.current
    val primary = config.accentPreset.primary
    val secondary = config.accentPreset.secondary

    FuturisticBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Brand Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back to welcome",
                                    tint = TextPrimary
                                )
                            }
                        }
                        Image(
                            painter = painterResource(id = R.drawable.ic_nexchat_logo_fg),
                            contentDescription = stringResource(R.string.cd_nexchat_logo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .border(1.dp, primary.copy(alpha = 0.6f), RoundedCornerShape(13.dp))
                        )
                        Column {
                            Text(
                                text = "NEXCHAT",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp
                                ),
                                color = TextPrimary
                            )
                            Text(
                                text = "Realtime Cloud Edition",
                                style = MaterialTheme.typography.labelSmall,
                                color = primary
                            )
                        }
                    }
                    StatusPill(label = "CLOUD LIVE", color = OnlineGreen, icon = Icons.Rounded.CloudDone)
                }

                Spacer(Modifier.height(12.dp))

                // Hero Visual Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(28.dp))
                        .border(
                            1.dp,
                            Brush.linearGradient(listOf(primary.copy(alpha = 0.55f), secondary.copy(alpha = 0.55f))),
                            RoundedCornerShape(28.dp)
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_welcome_hero),
                        contentDescription = stringResource(R.string.cd_welcome_hero),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color(0x660A1128), Color(0xD80A1128))
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(label = "Firestore Sync", color = OnlineGreen, icon = Icons.Rounded.CloudDone)
                        StatusPill(label = "Gemini AI", color = primary, icon = Icons.Rounded.AutoAwesome)
                        StatusPill(label = "Private Auth", color = secondary, icon = Icons.Rounded.Lock)
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Title & Description
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Connect with Google to sync real-time chats, groups, stories, call history, Theme Studio presets, and live Gemini AI conversations securely.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Error Banner if sign-in fails
                if (!errorMessage.isNullOrBlank()) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = ErrorRose.copy(alpha = 0.6f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "Sign-in error",
                                tint = ErrorRose,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRose
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                // Primary Auth Action
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GoogleSignInButton(
                        onClick = onGoogleSignIn,
                        loading = loading
                    )
                    if (onSkip != null) {
                        GlassOutlinedButton(
                            text = "Skip",
                            onClick = { if (!loading) onSkip() },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "auth_skip_button"
                        )
                    }
                    Text(
                        text = "Secured by Firebase Authentication & Cloud Firestore rules",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
