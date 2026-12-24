package com.example.data.supabase

import android.util.Base64
import com.example.BuildConfig

private const val PLACEHOLDER_SUPABASE_URL = "OPTIONAL_SUPABASE_URL"
private const val PLACEHOLDER_SUPABASE_ANON_KEY = "OPTIONAL_SUPABASE_ANON_KEY"

/**
 * Validated, client-safe Supabase configuration.
 *
 * Security guarantees:
 * - Reads only SUPABASE_URL and the publishable SUPABASE_ANON_KEY from BuildConfig.
 * - Requires HTTPS for all API and Realtime endpoints.
 * - Refuses to accept a privileged `service_role` JWT on the client even if misconfigured.
 */
object SupabaseConfig {

    fun projectUrl(raw: String = BuildConfig.SUPABASE_URL): String {
        val cleaned = raw.trim().trimEnd('/')
        if (cleaned.isEmpty() || cleaned == PLACEHOLDER_SUPABASE_URL) return ""
        return cleaned
    }

    fun anonKey(raw: String = BuildConfig.SUPABASE_ANON_KEY): String {
        val cleaned = raw.trim()
        if (cleaned.isEmpty() || cleaned == PLACEHOLDER_SUPABASE_ANON_KEY) return ""
        return cleaned
    }

    private val SERVICE_ROLE_CLAIM_REGEX = Regex(""""role"\s*:\s*"service_role"""", RegexOption.IGNORE_CASE)

    /**
     * Detects if someone accidentally supplied a privileged Supabase `service_role` JWT.
     * Uses pure-JVM safe parsing so it works on both Android devices and local JVM tests.
     */
    fun isServiceRoleKey(key: String): Boolean {
        if (key.startsWith("sb_secret_")) return true
        val parts = key.split(".")
        if (parts.size != 3) return false
        return runCatching {
            val payloadBytes = try {
                Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            } catch (_: Throwable) {
                java.util.Base64.getUrlDecoder().decode(parts[1])
            }
            val payloadJson = String(payloadBytes, Charsets.UTF_8)
            SERVICE_ROLE_CLAIM_REGEX.containsMatchIn(payloadJson)
        }.getOrDefault(false)
    }

    fun isConfigured(
        rawUrl: String = BuildConfig.SUPABASE_URL,
        rawKey: String = BuildConfig.SUPABASE_ANON_KEY
    ): Boolean {
        val url = projectUrl(rawUrl)
        val key = anonKey(rawKey)
        return url.startsWith("https://") && key.isNotEmpty() && !isServiceRoleKey(key)
    }

    fun realtimeWebSocketUrl(rawUrl: String = BuildConfig.SUPABASE_URL): String {
        val url = projectUrl(rawUrl)
        if (!url.startsWith("https://")) return ""
        return url.replaceFirst("https://", "wss://") + "/realtime/v1/websocket"
    }
}
