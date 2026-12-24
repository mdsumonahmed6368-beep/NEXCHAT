package com.example.ui.screens.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.model.SettingValueStatus

@Immutable
sealed interface SettingItemSpec {
    val id: String
    val title: String
    val description: String
    val status: SettingValueStatus

    data class Toggle(
        override val id: String,
        override val title: String,
        override val description: String,
        override val status: SettingValueStatus = SettingValueStatus.LOCAL
    ) : SettingItemSpec

    data class Choice(
        override val id: String,
        override val title: String,
        override val description: String,
        val options: List<String>,
        override val status: SettingValueStatus = SettingValueStatus.LOCAL
    ) : SettingItemSpec

    data class Slider(
        override val id: String,
        override val title: String,
        override val description: String,
        val range: ClosedFloatingPointRange<Float>,
        val unitLabel: String,
        override val status: SettingValueStatus = SettingValueStatus.LOCAL
    ) : SettingItemSpec

    data class Action(
        override val id: String,
        override val title: String,
        override val description: String,
        val buttonLabel: String,
        val requiresConfirmation: Boolean = false,
        override val status: SettingValueStatus = SettingValueStatus.PREVIEW
    ) : SettingItemSpec

    data class Info(
        override val id: String,
        override val title: String,
        override val description: String,
        val valueText: String,
        override val status: SettingValueStatus = SettingValueStatus.BACKEND
    ) : SettingItemSpec
}

@Immutable
data class SettingsSectionSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accentHex: Long,
    val items: List<SettingItemSpec>
) {
    val toggleIds: List<String> get() = items.filterIsInstance<SettingItemSpec.Toggle>().map { it.id }
    val choiceIds: List<String> get() = items.filterIsInstance<SettingItemSpec.Choice>().map { it.id }
    val sliderIds: List<String> get() = items.filterIsInstance<SettingItemSpec.Slider>().map { it.id }
}

object SettingsCatalog {
    val sections: List<SettingsSectionSpec> = listOf(
        SettingsSectionSpec(
            id = "account",
            title = "Account Settings",
            subtitle = "Profile identity, security & sessions",
            icon = Icons.Rounded.Person,
            accentHex = 0xFF00E5FF,
            items = listOf(
                SettingItemSpec.Action("open_profile_edit", "Edit Cloud Profile", "Update full name, display name, username, and bio in Firestore.", "Edit", false, SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("account_2fa", "Two-Factor Authentication", "Managed on your linked Google account via Google Security settings.", SettingValueStatus.BACKEND),
                SettingItemSpec.Toggle("account_session_alerts", "New Session Alerts", "Receive sign-in notices from your Google account.", SettingValueStatus.PREVIEW),
                SettingItemSpec.Info("account_backend_status", "Firebase Auth Status", "Authenticated via Google Credential Manager and Firebase Auth.", "Connected", SettingValueStatus.LOCAL),
                SettingItemSpec.Action("account_export", "Cloud Data Sync Info", "Inspect your synced Firestore account summary status.", "Check", false, SettingValueStatus.LOCAL),
                SettingItemSpec.Action("account_delete", "Delete Account", "Permanently remove your profile, directory entry, and Firebase login.", "Delete", true, SettingValueStatus.LOCAL)
            )
        ),
        SettingsSectionSpec(
            id = "privacy",
            title = "Privacy & Security",
            subtitle = "Visibility, receipts & transport security",
            icon = Icons.Rounded.Lock,
            accentHex = 0xFF7C4DFF,
            items = listOf(
                SettingItemSpec.Info("privacy_encryption_note", "Encryption Status", "Messages use TLS in transit and Firebase Auth + Firestore rules. End-to-end encryption (E2EE) is not implemented in this build.", "TLS + Rules", SettingValueStatus.BACKEND),
                SettingItemSpec.Choice("privacy_last_seen", "Last Seen Visibility", "Choose who can view your recent activity status.", listOf("Everyone", "Contacts", "Nobody"), SettingValueStatus.LOCAL),
                SettingItemSpec.Choice("privacy_profile_photo", "Profile Photo Visibility", "Control who can view your profile avatar.", listOf("Everyone", "Contacts", "Nobody"), SettingValueStatus.LOCAL),
                SettingItemSpec.Choice("privacy_calls", "Who Can Call Me", "Filter incoming voice and video call invites.", listOf("Everyone", "Contacts", "Nobody"), SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("privacy_read_receipts", "Read Receipts", "Show and receive cyan check marks when messages are read.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("privacy_online_status", "Online Status Indicator", "Display live green aura dot when active.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("privacy_typing_indicator", "Typing Indicators", "Broadcast typing pulse inside conversations.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("privacy_screenshot_guard", "Screenshot Shield", "Warn before capturing private chat views.", SettingValueStatus.PREVIEW)
            )
        ),
        SettingsSectionSpec(
            id = "appearance",
            title = "Appearance & Theme Studio",
            subtitle = "Glass alpha, glow, typography & accents",
            icon = Icons.Rounded.Palette,
            accentHex = 0xFFB388FF,
            items = listOf(
                SettingItemSpec.Action("open_theme_studio", "Launch Theme Studio", "Customize colors, gradients, glow, blur, fonts, and corner radius live.", "Open", false, SettingValueStatus.LOCAL),
                SettingItemSpec.Choice("appearance_icon", "App Icon Style", "Select your preferred launcher emblem theme preview.", listOf("Prism Cyan", "Midnight Violet", "Stealth Carbon", "Aurora Mint"), SettingValueStatus.PREVIEW),
                SettingItemSpec.Choice("appearance_nav", "Navigation Bar Style", "Switch dock treatment between glass and compact styles.", listOf("Floating Glass", "Edge Dock", "Minimal Rail"), SettingValueStatus.LOCAL)
            )
        ),
        SettingsSectionSpec(
            id = "chat",
            title = "Chat Settings",
            subtitle = "Wallpapers, bubbles, voice notes & gestures",
            icon = Icons.Rounded.ChatBubbleOutline,
            accentHex = 0xFF00E5FF,
            items = listOf(
                SettingItemSpec.Choice("chat_wallpaper", "Chat Wallpaper", "Apply backdrop pattern inside message threads.", listOf("Orbital Grid", "Deep Cosmos", "Aurora Mist", "Minimal Dark"), SettingValueStatus.LOCAL),
                SettingItemSpec.Choice("chat_bubble_style", "Message Bubble Style", "Change shape and border emphasis of sent messages.", listOf("Glass Pill", "Sharp Cyber", "Soft Card", "Outline Neon"), SettingValueStatus.LOCAL),
                SettingItemSpec.Choice("chat_swipe_action", "Swipe Gesture Action", "Choose default gesture on message rows.", listOf("Reply", "Pin", "Archive", "React"), SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("chat_enter_to_send", "Enter Key Sends Message", "Send immediately from hardware/soft keyboard.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("chat_auto_play_voice", "Auto-Play Voice Notes", "Sequentially play consecutive voice messages.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("chat_link_previews", "Rich Link Previews", "Display preview cards for shared URLs.", SettingValueStatus.PREVIEW),
                SettingItemSpec.Toggle("chat_smart_grouping", "Smart Message Grouping", "Cluster consecutive replies from the same sender.", SettingValueStatus.LOCAL)
            )
        ),
        SettingsSectionSpec(
            id = "notifications",
            title = "Notification Settings",
            subtitle = "Alerts, DND focus, sound & haptics",
            icon = Icons.Rounded.Notifications,
            accentHex = 0xFFFFC145,
            items = listOf(
                SettingItemSpec.Toggle("notif_messages", "Direct Message Alerts", "Banner notifications for new 1:1 and group chats.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("notif_calls", "Incoming Call Alerts", "Full-screen alert for voice and video invites.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("notif_mentions", "Mention & Reply Priority", "Always highlight @mentions inside communities.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("notif_dnd", "Do Not Disturb Focus", "Silence non-urgent pings during focus blocks.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("notif_vibrate", "Haptic Pulse", "Subtle vibration feedback for urgent alerts.", SettingValueStatus.LOCAL),
                SettingItemSpec.Choice("notif_sound", "Notification Chime", "Preview futuristic alert sound signature.", listOf("Pulse Chime", "Cyan Drop", "Subtle Glass", "Silent"), SettingValueStatus.PREVIEW),
                SettingItemSpec.Slider("notif_volume", "Alert Volume Level", "Relative chime level for message alerts.", 0f..1f, "%", SettingValueStatus.PREVIEW)
            )
        ),
        SettingsSectionSpec(
            id = "calls",
            title = "Call Settings",
            subtitle = "HD video, audio codec & noise suppression",
            icon = Icons.Rounded.Call,
            accentHex = 0xFF00E6A8,
            items = listOf(
                SettingItemSpec.Toggle("call_hd_video", "HD Video Calling", "Prefer 1080p adaptive video streams on Wi-Fi.", SettingValueStatus.PREVIEW),
                SettingItemSpec.Toggle("call_noise_suppression", "AI Noise Suppression", "Suppress background keyboard and wind sounds.", SettingValueStatus.PREVIEW),
                SettingItemSpec.Toggle("call_low_data", "Low Data Call Mode", "Reduce bitrate on metered cellular connections.", SettingValueStatus.LOCAL),
                SettingItemSpec.Choice("call_ringtone", "Call Ringtone", "Select incoming audio signature.", listOf("Cyan Orbit", "Violet Pulse", "Horizon Bell", "Classic"), SettingValueStatus.PREVIEW),
                SettingItemSpec.Choice("call_codec", "Voice Codec Profile", "Preferred audio pipeline when RTC backend attaches.", listOf("Adaptive Opus", "High Fidelity", "Ultra Saver"), SettingValueStatus.BACKEND),
                SettingItemSpec.Slider("call_mic_gain", "Microphone Input Gain", "Adjust preferred voice sensitivity.", 0.1f..1f, "%", SettingValueStatus.PREVIEW)
            )
        ),
        SettingsSectionSpec(
            id = "stories",
            title = "Stories & Status Settings",
            subtitle = "Default audience, quality & playback",
            icon = Icons.Rounded.AutoStories,
            accentHex = 0xFFFF6E7F,
            items = listOf(
                SettingItemSpec.Choice("story_default_privacy", "Default Story Privacy", "Audience pre-selected in the status composer.", listOf("Everyone", "Only Me"), SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("story_auto_advance", "Auto-Advance Stories", "Move to the next story automatically after playback.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("story_allow_replies", "Allow Story Replies", "Permit direct chat responses from story viewer.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("story_hd_upload", "High-Res Status Media", "Preserve crisp gradients and image uploads.", SettingValueStatus.LOCAL)
            )
        ),
        SettingsSectionSpec(
            id = "storage",
            title = "Storage & Data",
            subtitle = "Cache limits, auto-download & cleanup",
            icon = Icons.Rounded.Storage,
            accentHex = 0xFF448AFF,
            items = listOf(
                SettingItemSpec.Toggle("storage_wifi_auto_media", "Auto-Download on Wi-Fi", "Automatically prefetch photos and voice clips.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("storage_cache_compress", "Smart Media Compression", "Reduce stored image footprint on device.", SettingValueStatus.LOCAL),
                SettingItemSpec.Choice("storage_auto_clear", "Auto-Clear Cache", "Schedule periodic cleanup of temporary previews.", listOf("7 Days", "30 Days", "90 Days", "Never"), SettingValueStatus.LOCAL),
                SettingItemSpec.Slider("storage_cache_limit_mb", "Cache Limit", "Maximum local cache allocation.", 128f..2048f, "MB", SettingValueStatus.LOCAL),
                SettingItemSpec.Action("clear_cache", "Clear Preview Cache", "Safely clear temporary UI media buffers (0.8 MB used).", "Clear", true, SettingValueStatus.LOCAL)
            )
        ),
        SettingsSectionSpec(
            id = "ai",
            title = "AI Assistant Settings",
            subtitle = "Live Gemini via Firebase AI Logic",
            icon = Icons.Rounded.AutoAwesome,
            accentHex = 0xFF00E5FF,
            items = listOf(
                SettingItemSpec.Info("ai_live_status", "Gemini Engine Status", "Securely routed through Firebase AI Logic + App Check. Zero API key exposed.", "Active · Live", SettingValueStatus.LOCAL),
                SettingItemSpec.Choice("ai_model_mode", "Preferred AI Mode", "Default latency/depth preference for assistant prompts.", listOf("Balanced (Hydrogen)", "Ultra Fast (Flash-Lite)", "Deep Draft"), SettingValueStatus.LOCAL),
                SettingItemSpec.Choice("ai_default_tone", "Writing Assistant Tone", "Default tone preset for message rewriting.", listOf("Friendly & Clear", "Executive Crisp", "Playful", "Concise"), SettingValueStatus.LOCAL),
                SettingItemSpec.Choice("ai_translate_lang", "Default Translation Language", "Target language for one-tap chat message translation.", listOf("Spanish", "French", "Japanese", "Bengali", "German", "Arabic"), SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("ai_smart_replies", "Smart Reply Chips", "Enable Gemini suggested replies inside chats.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("ai_stream_responses", "Real-Time Streaming", "Stream assistant tokens progressively as they generate.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("ai_summary_badges", "Chat Summary Actions", "Show summarize button inside multi-message threads.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("ai_auto_translate", "Auto-Suggest Translation", "Highlight messages that appear in a different language.", SettingValueStatus.PREVIEW),
                SettingItemSpec.Slider("ai_creativity", "Draft Creativity", "Hint for creative vs direct writing outputs.", 0f..1f, "%", SettingValueStatus.PREVIEW),
                SettingItemSpec.Action("open_ai_studio", "Open AI Assistant Studio", "Chat with specialized Gemini bots and run translation/rewrite tools.", "Launch", false, SettingValueStatus.LOCAL)
            )
        ),
        SettingsSectionSpec(
            id = "communities",
            title = "Groups & Communities Settings",
            subtitle = "Discovery, moderation & channels",
            icon = Icons.Rounded.Groups,
            accentHex = 0xFF7C4DFF,
            items = listOf(
                SettingItemSpec.Toggle("community_discovery", "Show Public Discovery", "Surface trending public groups and channels.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("community_auto_mute_large", "Auto-Mute Large Groups", "Keep notification calm for communities over 500 members.", SettingValueStatus.LOCAL),
                SettingItemSpec.Info("community_mod_sync", "Moderation & Roles Sync", "Creator ownership and membership rules enforced by Cloud Firestore.", "Active", SettingValueStatus.LOCAL)
            )
        ),
        SettingsSectionSpec(
            id = "accessibility",
            title = "Language & Accessibility",
            subtitle = "Language, motion, contrast & haptics",
            icon = Icons.Rounded.AccessibilityNew,
            accentHex = 0xFF00E6A8,
            items = listOf(
                SettingItemSpec.Choice("lang_app", "Display Language", "Select preferred UI language pack.", listOf("English (US)", "বাংলা (Preview)", "Español (Preview)", "Français (Preview)"), SettingValueStatus.PREVIEW),
                SettingItemSpec.Toggle("a11y_high_contrast", "High Contrast Borders", "Boost glass edge visibility for easier scanning.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("a11y_reduce_motion", "Reduce Motion", "Minimize orbital pulses and transitions.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("a11y_screen_reader_hints", "TalkBack Semantics Hints", "Provide descriptive hints across icons and controls.", SettingValueStatus.LOCAL),
                SettingItemSpec.Slider("a11y_haptic_strength", "Touch Haptic Strength", "Adjust tactile click feedback intensity.", 0f..1f, "%", SettingValueStatus.PREVIEW)
            )
        ),
        SettingsSectionSpec(
            id = "devices",
            title = "Connected Apps & Devices",
            subtitle = "Active Google session & cloud sync",
            icon = Icons.Rounded.Devices,
            accentHex = 0xFFB388FF,
            items = listOf(
                SettingItemSpec.Info("device_this", "This Android Device", "Signed in via Google Credential Manager + Firebase Auth", "Active Now", SettingValueStatus.LOCAL),
                SettingItemSpec.Info("device_web_sync", "Cross-Device Cloud Sync", "Chats, stories, Theme Studio & settings sync across signed-in devices.", "Synced", SettingValueStatus.LOCAL),
                SettingItemSpec.Info("device_oauth", "Google Identity", "OAuth2 secured via Jetpack Credential Manager.", "Connected", SettingValueStatus.LOCAL)
            )
        ),
        SettingsSectionSpec(
            id = "backup",
            title = "Backup & Synchronization",
            subtitle = "Real-time Firestore sync & preferences",
            icon = Icons.Rounded.Backup,
            accentHex = 0xFF448AFF,
            items = listOf(
                SettingItemSpec.Toggle("sync_cloud_settings", "Cloud Settings Sync", "Automatically sync preferences in real time via Firestore.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("backup_wifi_only", "Sync on Wi-Fi Only", "Prefer Wi-Fi for background sync tasks.", SettingValueStatus.LOCAL),
                SettingItemSpec.Toggle("backup_include_media", "Include Story & Chat Media", "Save story & chat attachment metadata to cloud.", SettingValueStatus.PREVIEW),
                SettingItemSpec.Choice("backup_frequency", "Backup Schedule", "Automatic cloud snapshot cadence.", listOf("Real-time", "Daily", "Weekly"), SettingValueStatus.LOCAL),
                SettingItemSpec.Action("trigger_sync_preview", "Check Cloud Sync Status", "Verify live Firestore connection status.", "Check", false, SettingValueStatus.LOCAL)
            )
        ),
        SettingsSectionSpec(
            id = "help",
            title = "Help & Support",
            subtitle = "Architecture notes, version & diagnostics",
            icon = Icons.AutoMirrored.Rounded.HelpOutline,
            accentHex = 0xFF00E5FF,
            items = listOf(
                SettingItemSpec.Info("help_version", "NEXCHAT Build", "Native Kotlin + Jetpack Compose Futuristic Glass UI", "v1.0.0 Live", SettingValueStatus.LOCAL),
                SettingItemSpec.Info("help_ai_engine", "AI Backend", "Firebase AI Logic · gemini-4-hydrogen + flash-lite failover", "Connected", SettingValueStatus.BACKEND),
                SettingItemSpec.Info("help_storage_engine", "Data Persistence", "Cloud Firestore with zero-trust per-UID security rules", "Live Cloud", SettingValueStatus.LOCAL),
                SettingItemSpec.Action("reset_onboarding", "Open Profile Setup Wizard", "Review or update your display name, username & bio.", "Open", false, SettingValueStatus.LOCAL)
            )
        )
    )

    fun findSection(id: String): SettingsSectionSpec? = sections.firstOrNull { it.id == id }
}
