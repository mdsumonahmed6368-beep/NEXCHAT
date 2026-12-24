package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.UserProfile
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.GradientPreset
import com.example.ui.theme.NexFontOption
import com.example.ui.theme.NexVisualConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nexDataStore by preferencesDataStore(name = "nexchat_preferences")

data class PersistedAppState(
    val onboardingCompleted: Boolean = false,
    val profile: UserProfile = UserProfile(),
    val visualConfig: NexVisualConfig = NexVisualConfig(),
    val toggles: Map<String, Boolean> = defaultToggles(),
    val choices: Map<String, String> = defaultChoices(),
    val sliders: Map<String, Float> = defaultSliders(),
    val activeSettingsProfileId: String = "balanced",
    val lastSyncedLabel: String = "Synced to Cloud"
)

fun defaultToggles(): Map<String, Boolean> = mapOf(
    "account_2fa" to false,
    "account_session_alerts" to true,
    "privacy_read_receipts" to true,
    "privacy_online_status" to true,
    "privacy_typing_indicator" to true,
    "privacy_screenshot_guard" to false,
    "chat_enter_to_send" to false,
    "chat_auto_play_voice" to true,
    "chat_link_previews" to true,
    "chat_smart_grouping" to true,
    "notif_messages" to true,
    "notif_calls" to true,
    "notif_mentions" to true,
    "notif_dnd" to false,
    "notif_vibrate" to true,
    "call_hd_video" to true,
    "call_noise_suppression" to true,
    "call_low_data" to false,
    "story_auto_advance" to true,
    "story_allow_replies" to true,
    "story_hd_upload" to true,
    "storage_wifi_auto_media" to true,
    "storage_cache_compress" to true,
    "ai_smart_replies" to true,
    "ai_auto_translate" to false,
    "ai_stream_responses" to true,
    "ai_summary_badges" to true,
    "community_auto_mute_large" to true,
    "community_discovery" to true,
    "a11y_high_contrast" to false,
    "a11y_reduce_motion" to false,
    "a11y_screen_reader_hints" to true,
    "backup_wifi_only" to true,
    "backup_include_media" to false,
    "sync_cloud_settings" to false
)

fun defaultChoices(): Map<String, String> = mapOf(
    "privacy_last_seen" to "Contacts",
    "privacy_profile_photo" to "Everyone",
    "privacy_calls" to "Contacts",
    "story_default_privacy" to "Everyone",
    "chat_wallpaper" to "Orbital Grid",
    "chat_bubble_style" to "Glass Pill",
    "chat_swipe_action" to "Reply",
    "notif_sound" to "Pulse Chime",
    "call_ringtone" to "Cyan Orbit",
    "call_codec" to "Adaptive Opus",
    "storage_auto_clear" to "30 Days",
    "ai_model_mode" to "Balanced (Hydrogen)",
    "ai_default_tone" to "Friendly & Clear",
    "ai_translate_lang" to "Spanish",
    "lang_app" to "English (US)",
    "backup_frequency" to "Manual Only",
    "appearance_icon" to "Prism Cyan",
    "appearance_nav" to "Floating Glass"
)

fun defaultSliders(): Map<String, Float> = mapOf(
    "storage_cache_limit_mb" to 512f,
    "notif_volume" to 0.78f,
    "call_mic_gain" to 0.72f,
    "a11y_haptic_strength" to 0.60f,
    "ai_creativity" to 0.50f
)

class NexPreferencesStore(private val context: Context) {

    private object Keys {
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val fullName = stringPreferencesKey("profile_full_name")
        val displayName = stringPreferencesKey("profile_display_name")
        val username = stringPreferencesKey("profile_username")
        val email = stringPreferencesKey("profile_email")
        val bio = stringPreferencesKey("profile_bio")
        val dob = stringPreferencesKey("profile_dob")
        val photoUri = stringPreferencesKey("profile_photo_uri")

        val accentId = stringPreferencesKey("theme_accent_id")
        val gradientId = stringPreferencesKey("theme_gradient_id")
        val fontId = stringPreferencesKey("theme_font_id")
        val fontScale = floatPreferencesKey("theme_font_scale")
        val glassAlpha = floatPreferencesKey("theme_glass_alpha")
        val neonGlow = floatPreferencesKey("theme_neon_glow")
        val cornerRadius = floatPreferencesKey("theme_corner_radius")
        val bubbleStyle = stringPreferencesKey("theme_bubble_style")
        val navBarStyle = stringPreferencesKey("theme_nav_style")
        val wallpaperStyle = stringPreferencesKey("theme_wallpaper_style")
        val animationsEnabled = booleanPreferencesKey("theme_animations")
        val appIconStyle = stringPreferencesKey("theme_app_icon")
        val notificationSound = stringPreferencesKey("theme_notif_sound")
        val activeProfilePreset = stringPreferencesKey("settings_profile_preset")
    }

    private fun toggleKey(id: String): Preferences.Key<Boolean> = booleanPreferencesKey("toggle_$id")
    private fun choiceKey(id: String): Preferences.Key<String> = stringPreferencesKey("choice_$id")
    private fun sliderKey(id: String): Preferences.Key<Float> = floatPreferencesKey("slider_$id")

    val stateFlow: Flow<PersistedAppState> = context.nexDataStore.data.map { prefs ->
        val fontOption = NexFontOption.entries.firstOrNull {
            it.id == prefs[Keys.fontId]
        } ?: NexFontOption.PLUS_JAKARTA

        val toggles = defaultToggles().mapValues { (id, def) ->
            prefs[toggleKey(id)] ?: def
        }
        val choices = defaultChoices().mapValues { (id, def) ->
            prefs[choiceKey(id)] ?: def
        }
        val sliders = defaultSliders().mapValues { (id, def) ->
            prefs[sliderKey(id)] ?: def
        }

        PersistedAppState(
            onboardingCompleted = prefs[Keys.onboardingDone] ?: false,
            profile = UserProfile(
                fullName = prefs[Keys.fullName] ?: "Nova Explorer",
                displayName = prefs[Keys.displayName] ?: "Nova",
                username = prefs[Keys.username] ?: "@nova_nex",
                email = prefs[Keys.email] ?: "",
                bio = prefs[Keys.bio] ?: "Building next-gen conversations in NEXCHAT.",
                dateOfBirth = prefs[Keys.dob] ?: "",
                photoUri = prefs[Keys.photoUri]?.takeIf { it.isNotBlank() }
            ),
            visualConfig = NexVisualConfig(
                accentPreset = AccentPreset.fromId(prefs[Keys.accentId] ?: AccentPreset.CYBER_NEON.id),
                gradientPreset = GradientPreset.fromId(prefs[Keys.gradientId] ?: GradientPreset.DEEP_COSMOS.id),
                fontOption = fontOption,
                fontScale = prefs[Keys.fontScale] ?: 1.0f,
                glassAlpha = prefs[Keys.glassAlpha] ?: 0.10f,
                neonGlowIntensity = prefs[Keys.neonGlow] ?: 0.65f,
                cornerRadiusDp = prefs[Keys.cornerRadius] ?: 20f,
                bubbleStyle = prefs[Keys.bubbleStyle] ?: "Glass Pill",
                navBarStyle = prefs[Keys.navBarStyle] ?: "Floating Glass",
                wallpaperStyle = prefs[Keys.wallpaperStyle] ?: "Orbital Grid",
                animationsEnabled = prefs[Keys.animationsEnabled] ?: true,
                appIconStyle = prefs[Keys.appIconStyle] ?: "Prism Cyan",
                notificationSound = prefs[Keys.notificationSound] ?: "Pulse Chime"
            ),
            toggles = toggles,
            choices = choices,
            sliders = sliders,
            activeSettingsProfileId = prefs[Keys.activeProfilePreset] ?: "balanced"
        )
    }

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.nexDataStore.edit { it[Keys.onboardingDone] = done }
    }

    suspend fun saveProfile(profile: UserProfile) {
        context.nexDataStore.edit { prefs ->
            prefs[Keys.fullName] = profile.fullName
            prefs[Keys.displayName] = profile.displayName
            prefs[Keys.username] = profile.username
            prefs[Keys.email] = profile.email
            prefs[Keys.bio] = profile.bio
            prefs[Keys.dob] = profile.dateOfBirth
            prefs[Keys.photoUri] = profile.photoUri.orEmpty()
        }
    }

    suspend fun saveVisualConfig(config: NexVisualConfig) {
        context.nexDataStore.edit { prefs ->
            prefs[Keys.accentId] = config.accentPreset.id
            prefs[Keys.gradientId] = config.gradientPreset.id
            prefs[Keys.fontId] = config.fontOption.id
            prefs[Keys.fontScale] = config.fontScale
            prefs[Keys.glassAlpha] = config.glassAlpha
            prefs[Keys.neonGlow] = config.neonGlowIntensity
            prefs[Keys.cornerRadius] = config.cornerRadiusDp
            prefs[Keys.bubbleStyle] = config.bubbleStyle
            prefs[Keys.navBarStyle] = config.navBarStyle
            prefs[Keys.wallpaperStyle] = config.wallpaperStyle
            prefs[Keys.animationsEnabled] = config.animationsEnabled
            prefs[Keys.appIconStyle] = config.appIconStyle
            prefs[Keys.notificationSound] = config.notificationSound
        }
    }

    suspend fun setToggle(id: String, value: Boolean) {
        context.nexDataStore.edit { it[toggleKey(id)] = value }
    }

    suspend fun setChoice(id: String, value: String) {
        context.nexDataStore.edit { it[choiceKey(id)] = value }
    }

    suspend fun setSlider(id: String, value: Float) {
        context.nexDataStore.edit { it[sliderKey(id)] = value }
    }

    suspend fun setActiveSettingsProfile(profileId: String) {
        context.nexDataStore.edit { it[Keys.activeProfilePreset] = profileId }
    }

    suspend fun resetSettingsSection(toggleIds: List<String>, choiceIds: List<String>, sliderIds: List<String>) {
        val defT = defaultToggles()
        val defC = defaultChoices()
        val defS = defaultSliders()
        context.nexDataStore.edit { prefs ->
            toggleIds.forEach { id -> defT[id]?.let { prefs[toggleKey(id)] = it } }
            choiceIds.forEach { id -> defC[id]?.let { prefs[choiceKey(id)] = it } }
            sliderIds.forEach { id -> defS[id]?.let { prefs[sliderKey(id)] = it } }
        }
    }

    suspend fun resetAllSettingsAndTheme() {
        context.nexDataStore.edit { prefs ->
            defaultToggles().forEach { (id, v) -> prefs[toggleKey(id)] = v }
            defaultChoices().forEach { (id, v) -> prefs[choiceKey(id)] = v }
            defaultSliders().forEach { (id, v) -> prefs[sliderKey(id)] = v }
            prefs[Keys.accentId] = AccentPreset.CYBER_NEON.id
            prefs[Keys.gradientId] = GradientPreset.DEEP_COSMOS.id
            prefs[Keys.fontId] = NexFontOption.PLUS_JAKARTA.id
            prefs[Keys.fontScale] = 1.0f
            prefs[Keys.glassAlpha] = 0.10f
            prefs[Keys.neonGlow] = 0.65f
            prefs[Keys.cornerRadius] = 20f
            prefs[Keys.bubbleStyle] = "Glass Pill"
            prefs[Keys.navBarStyle] = "Floating Glass"
            prefs[Keys.wallpaperStyle] = "Orbital Grid"
            prefs[Keys.animationsEnabled] = true
            prefs[Keys.appIconStyle] = "Prism Cyan"
            prefs[Keys.notificationSound] = "Pulse Chime"
            prefs[Keys.activeProfilePreset] = "balanced"
        }
    }
}
