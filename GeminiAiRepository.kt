package com.example.data.repository

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "NexGeminiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class GeminiAiRepository {

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String? = null,
        jsonSchema: Schema? = null
    ): GenerativeModel {
        val sysContent = systemInstructionText?.let { text ->
            content { text(text) }
        }
        val config = generationConfig {
            if (jsonSchema != null) {
                responseMimeType = "application/json"
                responseSchema = jsonSchema
                maxOutputTokens = 4096
            }
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = config,
            systemInstruction = sysContent
        )
    }

    private val smartReplySchema = Schema.obj(
        properties = mapOf(
            "replies" to Schema.array(
                items = Schema.string(description = "A concise, natural suggested chat reply"),
                description = "Exactly 3 short reply suggestions"
            )
        )
    )

    private val primaryChatModel by lazy {
        buildModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemInstructionText = "You are NEXCHAT AI, a sleek, helpful communication assistant. Keep replies clear, warm, and concise."
        )
    }

    private val fallbackChatModel by lazy {
        buildModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemInstructionText = "You are NEXCHAT AI, a sleek, helpful communication assistant. Keep replies clear, warm, and concise."
        )
    }

    private val primarySmartReplyModel by lazy {
        buildModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            jsonSchema = smartReplySchema
        )
    }

    private val fallbackSmartReplyModel by lazy {
        buildModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            jsonSchema = smartReplySchema
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun friendlyErrorMessage(e: Throwable): String {
        val raw = e.message.orEmpty().lowercase()
        return when {
            e is QuotaExceededException || "429" in raw || "quota" in raw || "rate limit" in raw ->
                "AI rate limit reached. Wait a moment and try again."
            "app check" in raw || "403" in raw || "401" in raw ->
                "Firebase AI Logic authorization failed. Verify App Check setup."
            "network" in raw || "unable to resolve host" in raw || "unknownhost" in raw ->
                "No internet connection. AI features require network access."
            e is RequestTimeoutException ->
                "Gemini request timed out. Please retry."
            else -> e.localizedMessage ?: "Gemini request failed. Check connection or App Check setup."
        }
    }

    suspend fun streamAssistantReply(
        prompt: String,
        history: List<Content>,
        systemInstruction: String? = null,
        preferFastModel: Boolean = false,
        onChunk: (String) -> Unit
    ): String {
        val hydrogen = if (systemInstruction != null) {
            buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemInstruction)
        } else primaryChatModel
        val flashLite = if (systemInstruction != null) {
            buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstruction)
        } else fallbackChatModel
        val primary = if (preferFastModel) flashLite else hydrogen
        val fallback = if (preferFastModel) hydrogen else flashLite

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun streamToolPrompt(
        prompt: String,
        onChunk: (String) -> Unit
    ): String = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                onChunk(buffer.toString())
            }
        }
        buffer.toString()
    }

    suspend fun generateSmartReplies(recentConversation: String): List<String> {
        val prompt = "Suggest 3 short, natural chat replies (max 10 words each) to this conversation:\n$recentConversation"
        val jsonText = runWithFallback(primarySmartReplyModel, fallbackSmartReplyModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) throw IllegalStateException("Empty smart reply response.")
        val json = JSONObject(jsonText)
        val arr = json.getJSONArray("replies")
        return (0 until arr.length()).map { arr.getString(it) }
    }
}
