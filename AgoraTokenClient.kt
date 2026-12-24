package com.example.data.rtc

import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val PLACEHOLDER_TOKEN_SERVER_URL = "OPTIONAL_TOKEN_SERVER_URL"
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

sealed interface AgoraTokenResult {
    data class Success(val token: String, val expiresAtMs: Long = 0L) : AgoraTokenResult
    data object NotConfigured : AgoraTokenResult
    data class Error(val message: String) : AgoraTokenResult
}

/**
 * Fetches short-lived Agora RTC tokens from a trusted backend server (e.g., Firebase Cloud Function).
 *
 * Security design:
 * - Never stores an Agora App Certificate in the Android APK.
 * - Authenticates every request using the caller's Firebase Auth ID token.
 * - Requires HTTPS endpoint configuration via AGORA_TOKEN_SERVER_URL (Secrets panel -> BuildConfig).
 */
object AgoraTokenClient {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    fun tokenServerUrl(): String {
        val raw = BuildConfig.AGORA_TOKEN_SERVER_URL.trim()
        return if (raw.isEmpty() || raw == PLACEHOLDER_TOKEN_SERVER_URL) "" else raw
    }

    fun isTokenServerConfigured(): Boolean {
        val url = tokenServerUrl()
        return url.startsWith("https://")
    }

    suspend fun fetchToken(
        channelName: String,
        numericUid: Int = 0,
        auth: FirebaseAuth = FirebaseAuth.getInstance()
    ): AgoraTokenResult {
        val url = tokenServerUrl()
        if (url.isEmpty()) return AgoraTokenResult.NotConfigured
        if (!url.startsWith("https://")) {
            return AgoraTokenResult.Error("AGORA_TOKEN_SERVER_URL must use HTTPS.")
        }

        val user = auth.currentUser
            ?: return AgoraTokenResult.Error("You must be signed in to request a call token.")

        return try {
            val idToken = user.getIdToken(false).await().token
            if (idToken.isNullOrBlank()) {
                return AgoraTokenResult.Error("Could not obtain Firebase authentication token.")
            }

            withContext(Dispatchers.IO) {
                val payload = JSONObject().apply {
                    put("channelName", channelName)
                    put("uid", numericUid)
                    put("role", "publisher")
                }.toString()

                val request = Request.Builder()
                    .url(url)
                    .addHeader("Authorization", "Bearer $idToken")
                    .addHeader("Accept", "application/json")
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val bodyStr = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val serverErr = runCatching {
                            JSONObject(bodyStr).optString("error").takeIf { it.isNotBlank() }
                        }.getOrNull()
                        return@withContext AgoraTokenResult.Error(
                            serverErr ?: "Token server returned HTTP ${response.code}."
                        )
                    }
                    val json = JSONObject(bodyStr)
                    val token = json.optString("token").trim()
                    if (token.isEmpty()) {
                        return@withContext AgoraTokenResult.Error("Token server response did not contain a token.")
                    }
                    val expiresAtMs = json.optLong("expiresAt", 0L)
                    AgoraTokenResult.Success(token = token, expiresAtMs = expiresAtMs)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AgoraTokenResult.Error(e.localizedMessage ?: "Failed to reach Agora token server.")
        }
    }
}
