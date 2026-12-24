package com.example.ui.screens.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.model.UserProfile
import com.example.ui.theme.AvatarOrb
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.FuturisticBackdrop
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassOutlinedButton
import com.example.ui.theme.LocalNexVisualConfig
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPrimaryButton
import com.example.ui.theme.NexTextField
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.StatusPill
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
private fun StepProgressBar(step: Int, total: Int, label: String) {
    val primary = LocalNexVisualConfig.current.accentPreset.primary
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = primary)
            Text("Step $step of $total", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(total) { index ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (index < step) primary else Color.White.copy(alpha = 0.14f))
                )
            }
        }
    }
}

@Composable
fun ProfileSetupScreen(
    initialProfile: UserProfile,
    isMandatory: Boolean = true,
    isSaving: Boolean = false,
    externalError: String? = null,
    onSkip: (() -> Unit)? = null,
    onContinue: (UserProfile) -> Unit
) {
    var fullName by remember(initialProfile.userId) { mutableStateOf(initialProfile.fullName) }
    var displayName by remember(initialProfile.userId) { mutableStateOf(initialProfile.displayName) }
    var username by remember(initialProfile.userId) { mutableStateOf(initialProfile.username.removePrefix("@")) }
    var bio by remember(initialProfile.userId) { mutableStateOf(initialProfile.bio) }
    var dob by remember(initialProfile.userId) { mutableStateOf(initialProfile.dateOfBirth) }
    var photoUri by remember(initialProfile.userId) { mutableStateOf(initialProfile.photoUri) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photoUri = uri.toString()
    }

    val accent = LocalNexVisualConfig.current.accentPreset
    val displayedError = errorMsg ?: externalError
    val pickedLocalPhoto = photoUri?.startsWith("content://") == true

    FuturisticBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                StepProgressBar(1, 3, if (isMandatory) "Profile Setup (Required)" else "Edit Profile")
                Text(
                    "Design Your Identity",
                    style = MaterialTheme.typography.displayMedium,
                    color = TextPrimary,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Complete your profile to save it securely to Cloud Firestore before continuing.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.fillMaxWidth()
                )

                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .clip(CircleShape)
                        .clickable {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (photoUri != null) {
                        AsyncImage(
                            model = photoUri,
                            contentDescription = "Selected profile picture",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .border(2.dp, accent.primary, CircleShape)
                        )
                    } else {
                        AvatarOrb(
                            initials = displayName.ifBlank { "NX" },
                            size = 110.dp,
                            primaryColor = accent.primary,
                            secondaryColor = accent.secondary,
                            hasUnreadRing = true
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = accent.primary,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.AddAPhoto,
                                contentDescription = "Pick photo",
                                tint = Color(0xFF0A1128),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (pickedLocalPhoto) {
                    Text(
                        "Local photo preview only. Cloud avatar upload requires enabling Firebase Storage in your project.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFFC145),
                        textAlign = TextAlign.Center
                    )
                }

                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        NexTextField(
                            value = fullName,
                            onValueChange = { fullName = it; errorMsg = null },
                            label = "Full Name",
                            leadingIcon = Icons.Rounded.Person,
                            testTag = "profile_setup_fullname"
                        )
                        NexTextField(
                            value = displayName,
                            onValueChange = { displayName = it; errorMsg = null },
                            label = "Display Name",
                            leadingIcon = Icons.Rounded.Person,
                            testTag = "profile_setup_name"
                        )
                        NexTextField(
                            value = username,
                            onValueChange = { username = it.replace(" ", "").lowercase(); errorMsg = null },
                            label = "Unique Username (letters, numbers, _)",
                            leadingIcon = Icons.Rounded.AlternateEmail,
                            testTag = "profile_setup_username"
                        )
                        NexTextField(
                            value = bio,
                            onValueChange = { bio = it },
                            label = "Short Bio",
                            leadingIcon = Icons.Rounded.Edit,
                            singleLine = false,
                            maxLines = 3,
                            testTag = "profile_setup_bio"
                        )
                        NexTextField(
                            value = dob,
                            onValueChange = { dob = it },
                            label = "Date of Birth (Optional)",
                            placeholder = "YYYY-MM-DD",
                            leadingIcon = Icons.Rounded.Cake,
                            testTag = "profile_setup_dob"
                        )
                        if (displayedError != null) {
                            Text(
                                displayedError,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFF5C7A)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!isMandatory && onSkip != null) {
                        GlassOutlinedButton(
                            text = "Cancel",
                            onClick = onSkip,
                            enabled = !isSaving,
                            modifier = Modifier.weight(0.42f),
                            testTag = "profile_setup_skip"
                        )
                    }
                    NeonPrimaryButton(
                        text = if (isSaving) "Saving..." else if (isMandatory) "Save & Continue" else "Save Profile",
                        enabled = !isSaving,
                        onClick = {
                            val cleanDisplay = displayName.trim()
                            val cleanFull = fullName.trim().ifBlank { cleanDisplay }
                            val cleanUser = username.trim().removePrefix("@").lowercase()
                            when {
                                cleanDisplay.length < 2 -> {
                                    errorMsg = "Display name must be at least 2 characters."
                                    return@NeonPrimaryButton
                                }
                                !Regex("^[a-z0-9_]{3,24}$").matches(cleanUser) -> {
                                    errorMsg = "Username must be 3–24 characters using letters, numbers, or underscores."
                                    return@NeonPrimaryButton
                                }
                                dob.isNotBlank() && !Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(dob.trim()) -> {
                                    errorMsg = "Use YYYY-MM-DD format for Date of Birth, or leave blank."
                                    return@NeonPrimaryButton
                                }
                            }
                            errorMsg = null
                            onContinue(
                                initialProfile.copy(
                                    displayName = cleanDisplay,
                                    fullName = cleanFull,
                                    username = "@$cleanUser",
                                    bio = bio.trim(),
                                    dateOfBirth = dob.trim(),
                                    photoUri = photoUri
                                )
                            )
                        },
                        modifier = Modifier.weight(if (!isMandatory && onSkip != null) 0.58f else 1f),
                        testTag = "profile_setup_continue"
                    )
                }
            }
        }
    }
}

private val statusGradients = listOf(
    "cyber" to listOf(Color(0xFF005C7A), Color(0xFF4A25B8)),
    "violet" to listOf(Color(0xFF2B1055), Color(0xFF7C4DFF)),
    "coral" to listOf(Color(0xFF6B1839), Color(0xFFFF6E7F)),
    "emerald" to listOf(Color(0xFF053B3C), Color(0xFF00E6A8))
)

fun statusGradientColors(presetId: String): List<Color> =
    statusGradients.firstOrNull { it.first == presetId }?.second ?: statusGradients.first().second

@Composable
fun StatusSetupScreen(
    isSaving: Boolean = false,
    externalError: String? = null,
    onSkip: () -> Unit,
    onShare: (text: String, emoji: String, bgId: String, imageUri: String?, privacy: String) -> Unit
) {
    var statusText by remember { mutableStateOf("Exploring NEXCHAT Glass UI ✨") }
    var selectedEmoji by remember { mutableStateOf("✨") }
    var selectedBg by remember { mutableStateOf("cyber") }
    var selectedPrivacy by remember { mutableStateOf("Everyone") }
    var imageUri by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) imageUri = uri.toString()
    }

    val emojis = listOf("✨", "🚀", "🔥", "💜", "🌙", "🎧")
    val privacies = listOf("Everyone", "Only Me")

    FuturisticBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                StepProgressBar(2, 3, "Status & Stories")
                Text("Create Your First Status", style = MaterialTheme.typography.displayMedium, color = TextPrimary)
                Text(
                    "Preview your Stories card before stepping inside NEXCHAT.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                // Live Preview Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(statusGradientColors(selectedBg)))
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (imageUri != null) {
                        AsyncImage(
                            model = imageUri,
                            contentDescription = "Status background image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(Modifier.fillMaxSize().background(Color(0x660A1128)))
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(selectedEmoji, fontSize = 34.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = statusText.ifBlank { "Your status appears here" },
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(10.dp))
                        StatusPill(label = selectedPrivacy, color = NeonCyan)
                    }
                }

                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        NexTextField(
                            value = statusText,
                            onValueChange = { statusText = it },
                            label = "Write a text status",
                            singleLine = false,
                            maxLines = 2,
                            testTag = "status_setup_text"
                        )
                        Text("Emoji Accent", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            emojis.forEach { e ->
                                Surface(
                                    onClick = { selectedEmoji = e },
                                    shape = CircleShape,
                                    color = if (selectedEmoji == e) NeonCyan.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selectedEmoji == e) NeonCyan else Color.White.copy(alpha = 0.16f)
                                    ),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) { Text(e, fontSize = 20.sp) }
                                }
                            }
                        }
                        Text("Background Gradient", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            statusGradients.forEach { (id, colors) ->
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Brush.linearGradient(colors))
                                        .border(
                                            width = if (selectedBg == id) 2.dp else 1.dp,
                                            color = if (selectedBg == id) NeonCyan else Color.White.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable { selectedBg = id; imageUri = null }
                                )
                            }
                        }
                        GlassOutlinedButton(
                            text = if (imageUri == null) "Upload Image (Photo Picker)" else "Change Image",
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            leadingIcon = Icons.Rounded.PhotoLibrary,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Privacy Audience", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            privacies.forEach { p ->
                                FilterChip(
                                    selected = selectedPrivacy == p,
                                    onClick = { selectedPrivacy = p },
                                    label = { Text(p, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricPurple.copy(alpha = 0.3f),
                                        selectedLabelColor = TextPrimary
                                    )
                                )
                            }
                        }
                    }
                }

                if (!externalError.isNullOrBlank()) {
                    Text(externalError, style = MaterialTheme.typography.bodySmall, color = Color(0xFFFF5C7A))
                }
                if (imageUri != null) {
                    Text(
                        "Local photo preview only. Background gradient & text publish to Firestore; cloud image upload requires Firebase Storage.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFFC145)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlassOutlinedButton(
                        text = "Skip",
                        enabled = !isSaving,
                        onClick = onSkip,
                        modifier = Modifier.weight(0.4f),
                        testTag = "status_setup_skip"
                    )
                    NeonPrimaryButton(
                        text = if (isSaving) "Publishing..." else "Share Status",
                        enabled = !isSaving && statusText.trim().isNotEmpty(),
                        onClick = { onShare(statusText, selectedEmoji, selectedBg, imageUri, selectedPrivacy) },
                        modifier = Modifier.weight(0.6f),
                        testTag = "status_setup_share"
                    )
                }
            }
        }
    }
}

private data class PermissionItem(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val runtimePermission: String?
)

@Composable
fun PermissionsIntroScreen(
    isSaving: Boolean = false,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val grantedMap = remember { mutableStateMapOf<String, Boolean>() }

    fun checkGranted(perm: String?): Boolean {
        if (perm == null) return false
        return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        grantedMap["notifications"] = ok
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        grantedMap["camera"] = ok
    }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        grantedMap["mic"] = ok
    }

    val notifPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.POST_NOTIFICATIONS
    } else null

    val items = listOf(
        PermissionItem("notifications", "Notifications", "Message, reply, and incoming call alerts.", Icons.Rounded.Notifications, notifPerm),
        PermissionItem("camera", "Camera", "Only requested when taking photos or starting video calls.", Icons.Rounded.CameraAlt, Manifest.permission.CAMERA),
        PermissionItem("mic", "Microphone", "Only requested for voice notes and voice/video calls.", Icons.Rounded.Mic, Manifest.permission.RECORD_AUDIO),
        PermissionItem("photos", "Photos & Files", "Uses the zero-permission Android Photo Picker whenever you choose media.", Icons.Rounded.PhotoLibrary, null),
        PermissionItem("contacts", "Contacts", "Optional discovery for connecting with friends on NEXCHAT.", Icons.Rounded.Contacts, null)
    )

    FuturisticBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                StepProgressBar(3, 3, "Optional Permissions")
                Text("You Stay in Control", style = MaterialTheme.typography.displayMedium, color = TextPrimary)
                Text(
                    "NEXCHAT only asks for device permissions when you actively use a feature. You can skip everything now and enter immediately.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                items.forEach { item ->
                    val isGranted = grantedMap[item.id] ?: checkGranted(item.runtimePermission)
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(NeonCyan.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(item.icon, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(22.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(item.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            Spacer(Modifier.width(4.dp))
                            when {
                                item.id == "photos" -> StatusPill("NO PERM", OnlineGreen)
                                item.id == "contacts" -> StatusPill("LATER", TextSecondary)
                                isGranted -> Icon(Icons.Rounded.CheckCircle, contentDescription = "Granted", tint = OnlineGreen)
                                item.runtimePermission != null -> {
                                    Surface(
                                        onClick = {
                                            when (item.id) {
                                                "notifications" -> notifPerm?.let { notifLauncher.launch(it) }
                                                "camera" -> cameraLauncher.launch(Manifest.permission.CAMERA)
                                                "mic" -> micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = NeonCyan.copy(alpha = 0.18f),
                                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("Allow", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                                        }
                                    }
                                }
                                else -> StatusPill("READY", OnlineGreen)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                NeonPrimaryButton(
                    text = if (isSaving) "Saving..." else "Enter NEXCHAT",
                    enabled = !isSaving,
                    loading = isSaving,
                    onClick = onFinish,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "permissions_enter_button"
                )
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}
