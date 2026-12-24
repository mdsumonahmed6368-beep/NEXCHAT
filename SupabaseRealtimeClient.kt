package com.example.data.supabase

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicInteger

sealed interface SupabaseRealtimeEvent {
    data object Subscribed : SupabaseRealtimeEvent
    data class PostgresChange(
        val table: String,
        val eventType: String,
        val record: JSONObject?,
        val oldRecord: JSONObject?
    ) : SupabaseRealtimeEvent
    data class Disconnected(val reason: String) : SupabaseRealtimeEvent
}

/**
 * Lightweight Supabase Realtime WebSocket client (Phoenix v1 protocol) for live
 * `postgres_changes` streams over RLS-protected tables using the user's JWT.
 */
class SupabaseRealtimeClient(
    private val authClient: SupabaseAuthClient,
    private val httpClient: OkHttpClient = SupabaseAuthClient.defaultHttpClient()
) {
    private val refCounter = AtomicInteger(1)

    fun observeConversationMessages(conversationId: String): Flow<SupabaseRealtimeEvent> =
        subscribeToTable(
            topic = "realtime:public:messages:$conversationId",
            table = "messages",
            filter = "conversation_id=eq.$conversationId"
        )

    fun observeConversations(): Flow<SupabaseRealtimeEvent> =
        subscribeToTable(
            topic = "realtime:public:conversations",
            table = "conversations",
            filter = null
        )

    fun observeCommunities(): Flow<SupabaseRealtimeEvent> =
        subscribeToTable(
            topic = "realtime:public:communities",
            table = "communities",
            filter = null
        )

    private fun subscribeToTable(
        topic: String,
        table: String,
        filter: String?
    ): Flow<SupabaseRealtimeEvent> = callbackFlow {
        if (!SupabaseConfig.isConfigured()) {
            trySend(SupabaseRealtimeEvent.Disconnected("Supabase is not configured."))
            close()
            return@callbackFlow
        }
        val accessToken = authClient.validAccessTokenOrNull()
        if (accessToken.isNullOrBlank()) {
            trySend(SupabaseRealtimeEvent.Disconnected("Sign in to Supabase to subscribe to live updates."))
            close()
            return@callbackFlow
        }

        val anonKey = URLEncoder.encode(SupabaseConfig.anonKey(), Charsets.UTF_8.name())
        val wsUrl = "${SupabaseConfig.realtimeWebSocketUrl()}?apikey=$anonKey&vsn=1.0.0"
        val heartbeatScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        val request = Request.Builder().url(wsUrl).build()
        val socket = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val changeConfig = JSONObject().apply {
                    put("event", "*")
                    put("schema", "public")
                    put("table", table)
                    if (!filter.isNullOrBlank()) put("filter", filter)
                }
                val joinMsg = JSONObject().apply {
                    put("topic", topic)
                    put("event", "phx_join")
                    put(
                        "payload",
                        JSONObject()
                            .put("config", JSONObject().put("postgres_changes", JSONArray().put(changeConfig)))
                            .put("access_token", accessToken)
                    )
                    put("ref", refCounter.getAndIncrement().toString())
                }
                webSocket.send(joinMsg.toString())
                trySend(SupabaseRealtimeEvent.Subscribed)

                heartbeatScope.launch {
                    while (true) {
                        delay(25_000L)
                        val hb = JSONObject()
                            .put("topic", "phoenix")
                            .put("event", "heartbeat")
                            .put("payload", JSONObject())
                            .put("ref", refCounter.getAndIncrement().toString())
                        webSocket.send(hb.toString())
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val frame = JSONObject(text)
                    val event = frame.optString("event")
                    if (event == "postgres_changes") {
                        val data = frame.optJSONObject("payload")?.optJSONObject("data") ?: return
                        trySend(
                            SupabaseRealtimeEvent.PostgresChange(
                                table = data.optString("table", table),
                                eventType = data.optString("type"),
                                record = data.optJSONObject("record"),
                                oldRecord = data.optJSONObject("old_record")
                            )
                        )
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                trySend(SupabaseRealtimeEvent.Disconnected(t.localizedMessage ?: "Realtime socket failure."))
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                trySend(SupabaseRealtimeEvent.Disconnected(reason.ifBlank { "Socket closed ($code)." }))
            }
        })

        awaitClose {
            heartbeatScope.cancel()
            socket.close(1000, "Subscriber closed")
        }
    }
}
