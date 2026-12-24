package com.example.data.supabase

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

private val POSTGREST_JSON = "application/json; charset=utf-8".toMediaType()
private val USERNAME_PATTERN = Regex("^[a-z0-9_]{3,24}$")

data class SupabaseProfile(
    val id: String,
    val fullName: String,
    val displayName: String,
    val username: String,
    val bio: String = "",
    val dateOfBirth: String? = null,
    val avatarUrl: String? = null,
    val isOnline: Boolean = false,
    val onboardingCompleted: Boolean = false
)

data class SupabaseMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String,
    val body: String,
    val isVoiceNote: Boolean = false,
    val voiceDurationSec: Int = 0,
    val isEdited: Boolean = false,
    val createdAt: String = ""
)

data class SupabaseCommunity(
    val id: String,
    val creatorId: String,
    val name: String,
    val category: String,
    val communityType: String,
    val visibility: String,
    val description: String,
    val memberCount: Int
)

/**
 * PostgREST data access layer for Supabase tables guarded by Row Level Security.
 * Every call uses only the public anon key + the signed-in user's short-lived JWT.
 */
class SupabaseRepository(
    private val authClient: SupabaseAuthClient,
    private val httpClient: OkHttpClient = SupabaseAuthClient.defaultHttpClient()
) {
    private suspend fun authorizedRequestBuilder(pathAndQuery: String): SupabaseAuthResult<Request.Builder> {
        if (!SupabaseConfig.isConfigured()) {
            return SupabaseAuthResult.Error("Supabase URL and anon key are not configured.")
        }
        val token = authClient.validAccessTokenOrNull()
            ?: return SupabaseAuthResult.Error("Please sign in to access Supabase data.", 401)
        val url = "${SupabaseConfig.projectUrl()}/rest/v1/$pathAndQuery"
        return SupabaseAuthResult.Success(
            Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.anonKey())
                .addHeader("Authorization", "Bearer $token")
                .addHeader("Accept", "application/json")
        )
    }

    suspend fun upsertOwnProfile(profile: SupabaseProfile): SupabaseAuthResult<Unit> {
        val cleanHandle = profile.username.trim().removePrefix("@").lowercase()
        if (!USERNAME_PATTERN.matches(cleanHandle)) {
            return SupabaseAuthResult.Error("Username must be 3–24 lowercase letters, numbers, or underscores.")
        }
        val builder = when (val b = authorizedRequestBuilder("profiles?on_conflict=id")) {
            is SupabaseAuthResult.Success -> b.value
            is SupabaseAuthResult.Error -> return b
        }
        val payload = JSONObject().apply {
            put("id", profile.id)
            put("full_name", profile.fullName.trim().take(100))
            put("display_name", profile.displayName.trim().take(80))
            put("username", cleanHandle)
            put("bio", profile.bio.trim().take(280))
            profile.dateOfBirth?.takeIf { it.isNotBlank() }?.let { put("date_of_birth", it.take(32)) }
            profile.avatarUrl?.takeIf { it.startsWith("https://") && it.length <= 600 }?.let { put("avatar_url", it) }
            put("is_online", profile.isOnline)
            put("onboarding_completed", profile.onboardingCompleted)
        }.toString()

        return executeUnit(
            builder
                .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(payload.toRequestBody(POSTGREST_JSON))
                .build()
        )
    }

    suspend fun fetchMessages(conversationId: String, limit: Int = 50): SupabaseAuthResult<List<SupabaseMessage>> {
        val encId = URLEncoder.encode(conversationId, Charsets.UTF_8.name())
        val safeLimit = limit.coerceIn(1, 200)
        val builder = when (val b = authorizedRequestBuilder("messages?conversation_id=eq.$encId&order=created_at.asc&limit=$safeLimit")) {
            is SupabaseAuthResult.Success -> b.value
            is SupabaseAuthResult.Error -> return b
        }
        return executeJsonArray(builder.get().build()) { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        SupabaseMessage(
                            id = o.getString("id"),
                            conversationId = o.getString("conversation_id"),
                            senderId = o.getString("sender_id"),
                            senderName = o.optString("sender_name", "Member"),
                            body = o.optString("body"),
                            isVoiceNote = o.optBoolean("is_voice_note", false),
                            voiceDurationSec = o.optInt("voice_duration_sec", 0),
                            isEdited = o.optBoolean("is_edited", false),
                            createdAt = o.optString("created_at")
                        )
                    )
                }
            }
        }
    }

    suspend fun sendMessage(
        conversationId: String,
        senderId: String,
        senderName: String,
        body: String
    ): SupabaseAuthResult<Unit> {
        val safeBody = body.trim().take(4000)
        if (safeBody.isEmpty()) return SupabaseAuthResult.Error("Message cannot be empty.")
        val builder = when (val b = authorizedRequestBuilder("messages")) {
            is SupabaseAuthResult.Success -> b.value
            is SupabaseAuthResult.Error -> return b
        }
        val payload = JSONObject().apply {
            put("conversation_id", conversationId)
            put("sender_id", senderId)
            put("sender_name", senderName.trim().take(80))
            put("body", safeBody)
        }.toString()
        return executeUnit(
            builder
                .addHeader("Prefer", "return=minimal")
                .post(payload.toRequestBody(POSTGREST_JSON))
                .build()
        )
    }

    suspend fun fetchPublicCommunities(): SupabaseAuthResult<List<SupabaseCommunity>> {
        val builder = when (val b = authorizedRequestBuilder("communities?visibility=eq.public&order=member_count.desc&limit=100")) {
            is SupabaseAuthResult.Success -> b.value
            is SupabaseAuthResult.Error -> return b
        }
        return executeJsonArray(builder.get().build()) { arr ->
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        SupabaseCommunity(
                            id = o.getString("id"),
                            creatorId = o.getString("creator_id"),
                            name = o.getString("name"),
                            category = o.optString("category", "General"),
                            communityType = o.optString("community_type", "Public Group"),
                            visibility = o.optString("visibility", "public"),
                            description = o.optString("description"),
                            memberCount = o.optInt("member_count", 0)
                        )
                    )
                }
            }
        }
    }

    private suspend fun executeUnit(request: Request): SupabaseAuthResult<Unit> = try {
        withContext(Dispatchers.IO) {
            httpClient.newCall(request).execute().use { resp ->
                if (resp.isSuccessful) SupabaseAuthResult.Success(Unit)
                else SupabaseAuthResult.Error(resp.body?.string()?.take(200) ?: "HTTP ${resp.code}", resp.code)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        SupabaseAuthResult.Error(e.localizedMessage ?: "Supabase request failed.")
    }

    private suspend fun <T> executeJsonArray(
        request: Request,
        mapper: (JSONArray) -> T
    ): SupabaseAuthResult<T> = try {
        withContext(Dispatchers.IO) {
            httpClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    SupabaseAuthResult.Error(raw.take(200).ifBlank { "HTTP ${resp.code}" }, resp.code)
                } else {
                    SupabaseAuthResult.Success(mapper(JSONArray(raw)))
                }
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        SupabaseAuthResult.Error(e.localizedMessage ?: "Supabase query failed.")
    }
}
