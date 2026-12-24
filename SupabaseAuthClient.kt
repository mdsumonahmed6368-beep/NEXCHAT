package com.example.data.supabase

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()
private const val VAULT_PREFS = "nexchat_supabase_vault"
private const val VAULT_KEY_ALIAS = "nexchat_supabase_session_key"
private const val KEY_CIPHERTEXT = "session_ciphertext"
private const val KEY_IV = "session_iv"

data class SupabaseSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val email: String,
    val expiresAtEpochSec: Long
) {
    fun isExpired(skewSec: Long = 60L): Boolean =
        System.currentTimeMillis() / 1000L + skewSec >= expiresAtEpochSec
}

sealed interface SupabaseAuthResult<out T> {
    data class Success<T>(val value: T) : SupabaseAuthResult<T>
    data class Error(val message: String, val statusCode: Int? = null) : SupabaseAuthResult<Nothing>
}

/**
 * Hardware-backed Android Keystore AES-GCM vault for persisting Supabase session tokens.
 * Excluded from Android Auto Backup and device-transfer rules.
 */
private class KeystoreSessionVault(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = ks.getKey(VAULT_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                VAULT_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return gen.generateKey()
    }

    fun save(session: SupabaseSession) {
        runCatching {
            val json = JSONObject().apply {
                put("access_token", session.accessToken)
                put("refresh_token", session.refreshToken)
                put("user_id", session.userId)
                put("email", session.email)
                put("expires_at", session.expiresAtEpochSec)
            }.toString()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            }
            val ct = cipher.doFinal(json.toByteArray(Charsets.UTF_8))
            prefs.edit()
                .putString(KEY_CIPHERTEXT, Base64.encodeToString(ct, Base64.NO_WRAP))
                .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .apply()
        }
    }

    fun load(): SupabaseSession? = runCatching {
        val ctStr = prefs.getString(KEY_CIPHERTEXT, null) ?: return null
        val ivStr = prefs.getString(KEY_IV, null) ?: return null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            val iv = Base64.decode(ivStr, Base64.NO_WRAP)
            init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        }
        val plain = String(cipher.doFinal(Base64.decode(ctStr, Base64.NO_WRAP)), Charsets.UTF_8)
        val json = JSONObject(plain)
        SupabaseSession(
            accessToken = json.getString("access_token"),
            refreshToken = json.getString("refresh_token"),
            userId = json.getString("user_id"),
            email = json.optString("email"),
            expiresAtEpochSec = json.getLong("expires_at")
        )
    }.getOrNull()

    fun clear() {
        prefs.edit().clear().apply()
    }
}

/**
 * Secure Supabase GoTrue authentication client using only the public anon key.
 * All secrets remain server-side; user access is enforced by PostgreSQL RLS policies.
 */
class SupabaseAuthClient(
    context: Context,
    private val httpClient: OkHttpClient = defaultHttpClient()
) {
    private val vault = KeystoreSessionVault(context)
    private val _session = MutableStateFlow(vault.load())
    val session: StateFlow<SupabaseSession?> = _session.asStateFlow()

    companion object {
        internal fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private fun requireConfig(): Pair<String, String>? {
        if (!SupabaseConfig.isConfigured()) return null
        return SupabaseConfig.projectUrl() to SupabaseConfig.anonKey()
    }

    suspend fun signUpWithEmail(
        email: String,
        password: String,
        fullName: String
    ): SupabaseAuthResult<SupabaseSession?> {
        val (url, anonKey) = requireConfig()
            ?: return SupabaseAuthResult.Error("Supabase URL/anon key are not configured securely.")
        val cleanEmail = email.trim()
        if (!cleanEmail.contains("@") || password.length < 8) {
            return SupabaseAuthResult.Error("Enter a valid email and a password of at least 8 characters.")
        }
        val body = JSONObject().apply {
            put("email", cleanEmail)
            put("password", password)
            put("data", JSONObject().put("full_name", fullName.trim().take(100)))
        }
        return executeAuthPost("$url/auth/v1/signup", anonKey, body, allowNullSession = true)
    }

    suspend fun signInWithEmail(
        email: String,
        password: String
    ): SupabaseAuthResult<SupabaseSession> {
        val (url, anonKey) = requireConfig()
            ?: return SupabaseAuthResult.Error("Supabase URL/anon key are not configured securely.")
        val body = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
        }
        return when (val res = executeAuthPost("$url/auth/v1/token?grant_type=password", anonKey, body, false)) {
            is SupabaseAuthResult.Success -> res.value?.let { SupabaseAuthResult.Success(it) }
                ?: SupabaseAuthResult.Error("No session returned by Supabase Auth.")
            is SupabaseAuthResult.Error -> res
        }
    }

    suspend fun signInWithGoogleIdToken(idToken: String): SupabaseAuthResult<SupabaseSession> {
        val (url, anonKey) = requireConfig()
            ?: return SupabaseAuthResult.Error("Supabase URL/anon key are not configured securely.")
        val body = JSONObject().apply {
            put("provider", "google")
            put("id_token", idToken)
        }
        return when (val res = executeAuthPost("$url/auth/v1/token?grant_type=id_token", anonKey, body, false)) {
            is SupabaseAuthResult.Success -> res.value?.let { SupabaseAuthResult.Success(it) }
                ?: SupabaseAuthResult.Error("No session returned for Google ID token.")
            is SupabaseAuthResult.Error -> res
        }
    }

    suspend fun sendPasswordReset(email: String): SupabaseAuthResult<Unit> {
        val (url, anonKey) = requireConfig()
            ?: return SupabaseAuthResult.Error("Supabase URL/anon key are not configured securely.")
        return try {
            withContext(Dispatchers.IO) {
                val payload = JSONObject().put("email", email.trim()).toString()
                val req = Request.Builder()
                    .url("$url/auth/v1/recover")
                    .addHeader("apikey", anonKey)
                    .post(payload.toRequestBody(JSON_TYPE))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) SupabaseAuthResult.Success(Unit)
                    else SupabaseAuthResult.Error(parseError(resp.body?.string().orEmpty(), resp.code), resp.code)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SupabaseAuthResult.Error(e.localizedMessage ?: "Password reset failed.")
        }
    }

    suspend fun validAccessTokenOrNull(): String? {
        val current = _session.value ?: return null
        if (!current.isExpired()) return current.accessToken
        return when (val refreshed = refreshSession(current.refreshToken)) {
            is SupabaseAuthResult.Success -> refreshed.value.accessToken
            is SupabaseAuthResult.Error -> null
        }
    }

    suspend fun refreshSession(refreshToken: String): SupabaseAuthResult<SupabaseSession> {
        val (url, anonKey) = requireConfig()
            ?: return SupabaseAuthResult.Error("Supabase URL/anon key are not configured securely.")
        val body = JSONObject().put("refresh_token", refreshToken)
        return when (val res = executeAuthPost("$url/auth/v1/token?grant_type=refresh_token", anonKey, body, false)) {
            is SupabaseAuthResult.Success -> res.value?.let { SupabaseAuthResult.Success(it) }
                ?: SupabaseAuthResult.Error("Session refresh returned no token.")
            is SupabaseAuthResult.Error -> {
                if (res.statusCode == 400 || res.statusCode == 401) clearLocalSession()
                res
            }
        }
    }

    suspend fun signOut(): SupabaseAuthResult<Unit> {
        val current = _session.value
        val config = requireConfig()
        clearLocalSession()
        if (current == null || config == null) return SupabaseAuthResult.Success(Unit)
        val (url, anonKey) = config
        return try {
            withContext(Dispatchers.IO) {
                val req = Request.Builder()
                    .url("$url/auth/v1/logout")
                    .addHeader("apikey", anonKey)
                    .addHeader("Authorization", "Bearer ${current.accessToken}")
                    .post("".toRequestBody(JSON_TYPE))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful || resp.code == 401) SupabaseAuthResult.Success(Unit)
                    else SupabaseAuthResult.Error("Remote logout returned HTTP ${resp.code}.", resp.code)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SupabaseAuthResult.Error(e.localizedMessage ?: "Signed out locally.")
        }
    }

    private fun clearLocalSession() {
        vault.clear()
        _session.value = null
    }

    private suspend fun executeAuthPost(
        endpoint: String,
        anonKey: String,
        body: JSONObject,
        allowNullSession: Boolean
    ): SupabaseAuthResult<SupabaseSession?> = try {
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url(endpoint)
                .addHeader("apikey", anonKey)
                .addHeader("Accept", "application/json")
                .post(body.toString().toRequestBody(JSON_TYPE))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext SupabaseAuthResult.Error(parseError(raw, resp.code), resp.code)
                }
                val json = JSONObject(raw)
                val accessToken = json.optString("access_token")
                if (accessToken.isBlank()) {
                    if (allowNullSession) return@withContext SupabaseAuthResult.Success(null)
                    return@withContext SupabaseAuthResult.Error("Authentication response missing access token.")
                }
                val userObj = json.optJSONObject("user")
                val expiresIn = json.optLong("expires_in", 3600L)
                val parsed = SupabaseSession(
                    accessToken = accessToken,
                    refreshToken = json.optString("refresh_token"),
                    userId = userObj?.optString("id").orEmpty(),
                    email = userObj?.optString("email").orEmpty(),
                    expiresAtEpochSec = System.currentTimeMillis() / 1000L + expiresIn
                )
                vault.save(parsed)
                _session.value = parsed
                SupabaseAuthResult.Success(parsed)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        SupabaseAuthResult.Error(e.localizedMessage ?: "Supabase Auth request failed.")
    }

    private fun parseError(raw: String, code: Int): String {
        val parsed = runCatching {
            val json = JSONObject(raw)
            json.optString("error_description")
                .ifBlank { json.optString("msg") }
                .ifBlank { json.optString("message") }
        }.getOrNull()
        return parsed?.takeIf { it.isNotBlank() } ?: "Supabase Auth returned HTTP $code."
    }
}
