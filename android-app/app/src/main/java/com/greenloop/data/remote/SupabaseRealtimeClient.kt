package com.greenloop.data.remote

import com.greenloop.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

enum class RealtimeConnectionState {
    OFFLINE,
    CONNECTING,
    LIVE
}

data class RealtimeChangeEvent(
    val table: String,
    val changeType: String
)

@Singleton
class SupabaseRealtimeClient @Inject constructor(
    private val http: OkHttpClient
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refSeq = AtomicInteger(1)

    private val _connectionState = MutableStateFlow(RealtimeConnectionState.OFFLINE)
    val connectionState: StateFlow<RealtimeConnectionState> = _connectionState.asStateFlow()

    private val _changes = MutableSharedFlow<RealtimeChangeEvent>(extraBufferCapacity = 32)
    val changes: SharedFlow<RealtimeChangeEvent> = _changes.asSharedFlow()

    @Volatile
    private var socket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null

    @Volatile
    private var activeToken: String? = null
    @Volatile
    private var activeUserId: String? = null
    @Volatile
    private var intentionalClose = false
    private var reconnectAttempt = 0

    val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() &&
            !BuildConfig.SUPABASE_URL.contains("your-project-ref") &&
            BuildConfig.SUPABASE_ANON_KEY.isNotBlank() &&
            !BuildConfig.SUPABASE_ANON_KEY.contains("your-supabase-anon-key")

    @Synchronized
    fun connect(accessToken: String, userId: String) {
        if (!isConfigured || accessToken.isBlank() || userId.isBlank()) return
        if (activeToken == accessToken && activeUserId == userId && socket != null &&
            (_connectionState.value == RealtimeConnectionState.LIVE || _connectionState.value == RealtimeConnectionState.CONNECTING)
        ) {
            return
        }

        disconnectInternal(keepCredentials = false)
        activeToken = accessToken
        activeUserId = userId
        intentionalClose = false
        reconnectAttempt = 0
        openSocket(accessToken, userId)
    }

    @Synchronized
    fun disconnect() {
        intentionalClose = true
        activeToken = null
        activeUserId = null
        disconnectInternal(keepCredentials = false)
        _connectionState.value = RealtimeConnectionState.OFFLINE
    }

    private fun disconnectInternal(keepCredentials: Boolean) {
        heartbeatJob?.cancel()
        heartbeatJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        socket?.close(1000, "Client closing")
        socket = null
        if (!keepCredentials) {
            _connectionState.value = RealtimeConnectionState.OFFLINE
        }
    }

    private fun openSocket(token: String, userId: String) {
        _connectionState.value = RealtimeConnectionState.CONNECTING
        val wsUrl = buildWebSocketUrl(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY)
        val request = Request.Builder()
            .url(wsUrl)
            .build()

        val topic = "realtime:consumer-live-$userId"

        socket = http.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                reconnectAttempt = 0
                val joinRef = nextRef()
                val joinPayload = buildJoinFrame(topic, token, userId, joinRef)
                webSocket.send(joinPayload)
                startHeartbeat(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingMessage(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                heartbeatJob?.cancel()
                if (!intentionalClose) {
                    _connectionState.value = RealtimeConnectionState.OFFLINE
                    scheduleReconnect()
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                heartbeatJob?.cancel()
                if (!intentionalClose) {
                    _connectionState.value = RealtimeConnectionState.OFFLINE
                    scheduleReconnect()
                }
            }
        })
    }

    private fun handleIncomingMessage(text: String) {
        runCatching {
            val root = json.parseToJsonElement(text).jsonObject
            val event = root["event"]?.jsonPrimitive?.content ?: return
            val payload = root["payload"]?.jsonObject

            when (event) {
                "phx_reply" -> {
                    val status = payload?.get("status")?.jsonPrimitive?.content
                    if (status == "ok") {
                        _connectionState.value = RealtimeConnectionState.LIVE
                    }
                }
                "system" -> {
                    val status = payload?.get("status")?.jsonPrimitive?.content
                    val ext = payload?.get("extension")?.jsonPrimitive?.content
                    if (ext == "postgres_changes" && status == "ok") {
                        _connectionState.value = RealtimeConnectionState.LIVE
                    } else if (status == "error" && !intentionalClose) {
                        _connectionState.value = RealtimeConnectionState.OFFLINE
                    }
                }
                "postgres_changes" -> {
                    val dataObj = payload?.get("data")?.jsonObject
                    val table = dataObj?.get("table")?.jsonPrimitive?.content ?: ""
                    val changeType = dataObj?.get("type")?.jsonPrimitive?.content ?: "*"
                    if (table.isNotBlank()) {
                        _changes.tryEmit(RealtimeChangeEvent(table = table, changeType = changeType))
                    }
                }
                "phx_error", "phx_close" -> {
                    if (!intentionalClose) {
                        _connectionState.value = RealtimeConnectionState.OFFLINE
                        scheduleReconnect()
                    }
                }
            }
        }
    }

    private fun startHeartbeat(webSocket: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive) {
                delay(20_000L)
                val frame = buildJsonObject {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", buildJsonObject {})
                    put("ref", nextRef())
                }.toString()
                if (!webSocket.send(frame)) break
            }
        }
    }

    private fun scheduleReconnect() {
        val token = activeToken ?: return
        val uid = activeUserId ?: return
        if (intentionalClose || reconnectJob?.isActive == true) return
        val delays = longArrayOf(1000L, 2000L, 5000L, 10000L)
        val waitMs = delays[reconnectAttempt.coerceAtMost(delays.lastIndex)]
        reconnectAttempt++
        reconnectJob = scope.launch {
            delay(waitMs)
            if (!intentionalClose && activeToken == token && activeUserId == uid) {
                disconnectInternal(keepCredentials = true)
                openSocket(token, uid)
            }
        }
    }

    private fun nextRef(): String = refSeq.getAndIncrement().toString()

    companion object {
        fun buildWebSocketUrl(supabaseUrl: String, anonKey: String): String {
            val base = supabaseUrl.trim().trimEnd('/')
            val wsBase = when {
                base.startsWith("https://", ignoreCase = true) -> "wss://${base.substring(8)}"
                base.startsWith("http://", ignoreCase = true) -> "ws://${base.substring(7)}"
                else -> "wss://$base"
            }
            return "$wsBase/realtime/v1/websocket?apikey=$anonKey&vsn=1.0.0"
        }

        fun buildJoinFrame(topic: String, accessToken: String, userId: String, ref: String): String {
            return buildJsonObject {
                put("topic", topic)
                put("event", "phx_join")
                put("ref", ref)
                put("join_ref", ref)
                put("payload", buildJsonObject {
                    put("access_token", accessToken)
                    put("config", buildJsonObject {
                        put("broadcast", buildJsonObject {
                            put("ack", false)
                            put("self", false)
                        })
                        put("presence", buildJsonObject {
                            put("enabled", false)
                        })
                        put("private", false)
                        put("postgres_changes", buildJsonArray {
                            add(pgSub("*", "posts"))
                            add(pgSub("*", "post_likes"))
                            add(pgSub("INSERT", "events", "user_id=eq.$userId"))
                            add(pgSub("INSERT", "notifications", "user_id=eq.$userId"))
                            add(pgSub("INSERT", "reward_ledger", "user_id=eq.$userId"))
                            add(pgSub("*", "reward_offers"))
                            add(pgSub("*", "products"))
                            add(pgSub("*", "product_care_guides"))
                            add(pgSub("*", "follows"))
                        })
                    })
                })
            }.toString()
        }

        private fun pgSub(event: String, table: String, filter: String? = null) = buildJsonObject {
            put("event", event)
            put("schema", "public")
            put("table", table)
            if (filter != null) put("filter", filter)
        }
    }
}
