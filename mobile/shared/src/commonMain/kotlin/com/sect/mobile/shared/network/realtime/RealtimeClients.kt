package com.sect.mobile.shared.network.realtime

import com.sect.mobile.shared.core.AppError
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.network.client.HttpClientConfig
import io.ktor.client.*
import io.ktor.client.plugins.websocket.*
import io.ktor.client.request.*
import io.ktor.http.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.net.URL

/**
 * SECT Real-time — Clients WebSocket & SSE unifiés
 *
 * WebSocket : Surveillance (proctoring) — push temps réel alertes, événements session
 * SSE : Messagerie + Notifications — flux server-sent events natif, reconnexion auto
 *
 * Architecture :
 * - ConnectionManager : cycle de vie, reconnexion, heartbeat
 * - EventDispatcher : distribution typée vers ViewModels
 * - OfflineQueue : mise en file d'attente hors ligne
 */

// ═══════════════════════════════════════════════════════════════
// COMMON TYPES
// ═══════════════════════════════════════════════════════════════

sealed interface RealtimeEvent {
    val type: String
    val timestamp: Long
    val payload: Map<String, Any?>
}

data class SurveillanceEvent(
    override val type: String,
    override val timestamp: Long,
    override val payload: Map<String, Any?>,
    val sessionId: String,
    val epreuveId: String,
) : RealtimeEvent

data class MessagerieEvent(
    override val type: String,
    override val timestamp: Long,
    override val payload: Map<String, Any?>,
    val conversationId: String,
) : RealtimeEvent

data class NotificationEvent(
    override val type: String,
    override val timestamp: Long,
    override val payload: Map<String, Any?>,
    val userId: String,
) : RealtimeEvent

// ═══════════════════════════════════════════════════════════════
// CONNECTION STATE
// ═══════════════════════════════════════════════════════════════

sealed interface ConnectionState {
    object Disconnected : ConnectionState
    object Connecting : ConnectionState
    data class Connected(val since: Long = System.currentTimeMillis()) : ConnectionState
    data class Reconnecting(val attempt: Int, val nextRetryMs: Long) : ConnectionState
    data class Failed(val error: AppError, val willRetry: Boolean) : ConnectionState
}

// ═══════════════════════════════════════════════════════════════
// WEBSOCKET CLIENT — Surveillance (Proctoring)
// ═══════════════════════════════════════════════════════════════

class SurveillanceWebSocketClient(
    private val config: HttpClientConfig,
    private val tokenProvider: () -> String?,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    private var job: Job? = null
    private var webSocketSession: DefaultClientWebSocketSession? = null
    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val state: StateFlow<ConnectionState> = _state
    private val eventChannel = Channel<SurveillanceEvent>(Channel.UNLIMITED)
    val events: ReceiveChannel<SurveillanceEvent> = eventChannel

    private val json = Json { ignoreUnknownKeys = true }
    private var reconnectAttempt = 0
    private val maxReconnectAttempts = 10
    private val baseReconnectDelayMs = 1000L

    /** Connecte au WebSocket surveillance */
    fun connect(epreuveId: String, sessionId: String) {
        job?.cancel()
        job = CoroutineScope(dispatcher).launch {
            _state.value = ConnectionState.Connecting
            while (reconnectAttempt < maxReconnectAttempts) {
                try {
                    val client = HttpClientFactory.create(config, object : TokenProvider {
                        override suspend fun getAccessToken() = tokenProvider()
                        override suspend fun getRefreshToken() = null
                        override suspend fun refreshTokens() = Result.Failure(AppError.AuthError())
                    }, dispatcher)

                    val wsUrl = buildWsUrl(epreuveId, sessionId)
                    client.webSocket(wsUrl) { session ->
                        webSocketSession = session
                        _state.value = ConnectionState.Connected()
                        reconnectAttempt = 0

                        // Heartbeat
                        val heartbeatJob = launch {
                            while (isActive) {
                                delay(30_000)
                                if (isActive) sendPing()
                            }
                        }

                        // Receive loop
                        try {
                            incoming.consumeEach { frame ->
                                when (frame) {
                                    is Frame.Text -> handleTextFrame(frame.readText())
                                    is Frame.Binary -> handleBinaryFrame(frame.readBytes())
                                    is Frame.Close -> {
                                        heartbeatJob.cancel()
                                        break
                                    }
                                }
                            }
                        } finally {
                            heartbeatJob.cancel()
                        }
                    }
                    break // Connexion fermée normalement
                } catch (e: Exception) {
                    reconnectAttempt++
                    val delay = calculateBackoff(reconnectAttempt)
                    _state.value = ConnectionState.Reconnecting(reconnectAttempt, delay)
                    delay(delay)
                }
            }
            if (reconnectAttempt >= maxReconnectAttempts) {
                _state.value = ConnectionState.Failed(
                    AppError.NetworkError(
                        userMessage = "Impossible de se connecter à la surveillance.",
                        code = "WS_MAX_RETRIES",
                    ),
                    willRetry = false,
                )
            }
        }
    }

    /** Déconnecte proprement */
    fun disconnect() {
        job?.cancel()
        webSocketSession?.close(CloseReason.Normal, "Client disconnect")
        webSocketSession = null
        _state.value = ConnectionState.Disconnected
        reconnectAttempt = 0
    }

    private fun buildWsUrl(epreuveId: String, sessionId: String): String {
        val base = config.baseUrl.replace("https://", "wss://").replace("http://", "ws://")
        return "$base/api/surveillance/ws?epreuveId=$epreuveId&sessionId=$sessionId"
    }

    private fun sendPing() {
        webSocketSession?.send(Frame.Text("ping"))
    }

    private fun handleTextFrame(text: String) {
        try {
            val obj = json.decodeFromString<SurveillanceEvent>(text)
            eventChannel.trySend(obj)
        } catch (e: Exception) {
            // Log parsing error
        }
    }

    private fun handleBinaryFrame(bytes: ByteArray) {
        // Pour captures d'écran, photos - pas utilisé côté mobile (trop lourd)
    }

    private fun calculateBackoff(attempt: Int): Long {
        return (baseReconnectDelayMs * 2.0.pow(attempt - 1)).toLong().coerceAtMost(30_000)
    }
}

// ═══════════════════════════════════════════════════════════════
// SSE CLIENT — Messagerie + Notifications
// ═══════════════════════════════════════════════════════════════

class SSEClient(
    private val config: HttpClientConfig,
    private val tokenProvider: () -> String?,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    private var job: Job? = nil
    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val state: StateFlow<ConnectionState> = _state
    private val eventChannel = Channel<RealtimeEvent>(Channel.UNLIMITED)
    val events: ReceiveChannel<RealtimeEvent> = eventChannel

    private val json = Json { ignoreUnknownKeys = true }
    private var reconnectAttempt = 0
    private val maxReconnectAttempts = 10
    private val baseReconnectDelayMs = 1000L

    /** Connecte au flux SSE */
    fun connect(endpoint: String = "/api/messagerie/stream") {
        job?.cancel()
        job = CoroutineScope(dispatcher).launch {
            _state.value = ConnectionState.Connecting
            val client = HttpClientFactory.create(config, object : TokenProvider {
                override suspend fun getAccessToken() = tokenProvider()
                override suspend fun getRefreshToken() = null
                override suspend fun refreshTokens() = Result.Failure(AppError.AuthError())
            }, dispatcher)

            while (reconnectAttempt < maxReconnectAttempts) {
                try {
                    client.get(endpoint) {
                        header("Accept", "text/event-stream")
                        header("Cache-Control", "no-cache")
                    }.bodyAsText().let { response ->
                        _state.value = ConnectionState.Connected()
                        reconnectAttempt = 0
                        parseSSEStream(response)
                    }
                } catch (e: Exception) {
                    reconnectAttempt++
                    val delay = calculateBackoff(reconnectAttempt)
                    _state.value = ConnectionState.Reconnecting(reconnectAttempt, delay)
                    delay(delay)
                }
            }
            if (reconnectAttempt >= maxReconnectAttempts) {
                _state.value = ConnectionState.Failed(
                    AppError.NetworkError(
                        userMessage = "Connexion temps réel perdue.",
                        code = "SSE_MAX_RETRIES",
                    ),
                    willRetry = false,
                )
            }
        }
    }

    fun disconnect() {
        job?.cancel()
        job = null
        _state.value = ConnectionState.Disconnected
        reconnectAttempt = 0
    }

    private fun parseSSEStream(text: String) {
        text.lines().forEach { line ->
            if (line.startsWith("data: ")) {
                val data = line.substring(6)
                try {
                    val event = json.decodeFromString<RealtimeEvent>(data)
                    eventChannel.trySend(event)
                } catch (e: Exception) {
                    // Ignore parse errors
                }
            }
        }
    }

    private fun calculateBackoff(attempt: Int): Long {
        return (baseReconnectDelayMs * 2.0.pow(attempt - 1)).toLong().coerceAtMost(30_000)
    }
}

// ═══════════════════════════════════════════════════════════════
// UNIFIED REALTIME MANAGER — Facade pour ViewModels
// ═══════════════════════════════════════════════════════════════

class RealtimeManager(
    private val config: HttpClientConfig,
    private val tokenProvider: () -> String?,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    private val surveillanceWs = SurveillanceWebSocketClient(config, tokenProvider, dispatcher)
    private val sseClient = SSEClient(config, tokenProvider, dispatcher)

    val surveillanceState: StateFlow<ConnectionState> = surveillanceWs.state
    val sseState: StateFlow<ConnectionState> = sseClient.state

    val surveillanceEvents: ReceiveChannel<SurveillanceEvent> = surveillanceWs.events
    val sseEvents: ReceiveChannel<RealtimeEvent> = sseClient.events

    /** Connecte surveillance pour une session d'examen */
    fun connectSurveillance(epreuveId: String, sessionId: String) {
        surveillanceWs.connect(epreuveId, sessionId)
    }

    /** Connecte SSE messagerie/notifications */
    fun connectSSE(endpoint: String = "/api/messagerie/stream") {
        sseClient.connect(endpoint)
    }

    /** Déconnecte tout */
    fun disconnectAll() {
        surveillanceWs.disconnect()
        sseClient.disconnect()
    }

    /** État global (connecté si au moins un connecté) */
    val isAnyConnected: StateFlow<Boolean> = kotlinx.coroutines.flow.combine(surveillanceState, sseState) { ws, sse ->
        ws is ConnectionState.Connected || sse is ConnectionState.Connected
    }.stateIn(
        scope = kotlinx.coroutines.CoroutineScope(dispatcher),
        started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(),
        initialValue = false,
    )
}