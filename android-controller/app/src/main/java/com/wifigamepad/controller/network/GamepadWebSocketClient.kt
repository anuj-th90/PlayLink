package com.wifigamepad.controller.network

import android.util.Log
import com.wifigamepad.controller.di.ApplicationScope
import com.wifigamepad.controller.domain.model.ConnectionState
import com.wifigamepad.controller.domain.model.ControllerInput
import com.wifigamepad.controller.domain.model.DiscoveredHost
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GamepadWebSocketClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    @ApplicationScope private val appScope: CoroutineScope   // survives all ViewModel lifecycles
) : WebSocketListener() {

    companion object {
        private const val TAG = "WsClient"
        private const val HEARTBEAT_INTERVAL_MS = 3_000L
        private const val INPUT_THROTTLE_MS = 16L        // ~60 Hz max send rate
        private const val INPUT_KEEPALIVE_MS = 100L      // send at least every 100ms even if unchanged
    }

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private var webSocket: WebSocket? = null
    private var sequence = 0L
    private var pendingHost: DiscoveredHost? = null
    private var pendingPin: String = ""
    private var deviceName: String = "Android"

    private var heartbeatJob: Job? = null

    // Last sent input state for change detection
    private var lastInput: ControllerInput? = null
    private var lastInputSentMs = 0L

    // ─── Public API ───────────────────────────────────────────────────────────

    fun connect(host: DiscoveredHost, pin: String, name: String) {
        pendingHost = host
        pendingPin = pin
        deviceName = name
        doConnect(host)
    }

    fun disconnect(reason: String = "user_disconnect") {
        heartbeatJob?.cancel()
        val ws = webSocket
        if (ws != null) {
            val msg = ProtocolJson.encodeToString(
                DisconnectMessage.serializer(),
                DisconnectMessage(type = "disconnect", reason = reason)
            )
            ws.send(msg)
            ws.close(1000, reason)
            webSocket = null
        }
        _connectionState.value = ConnectionState.Disconnected
    }

    /**
     * Sends the current controller input state.
     * Throttles to ~60 Hz; always sends after INPUT_KEEPALIVE_MS even if state unchanged.
     */
    fun sendInput(input: ControllerInput) {
        val ws = webSocket ?: return
        if (_connectionState.value !is ConnectionState.Connected) return

        val now = System.currentTimeMillis()
        val elapsed = now - lastInputSentMs

        // Skip only when: state unchanged AND within the keepalive window
        if (input == lastInput && elapsed < INPUT_KEEPALIVE_MS) return
        // Also skip when: state changed but we're within the throttle window
        if (input != lastInput && elapsed < INPUT_THROTTLE_MS) return

        lastInput = input
        lastInputSentMs = now

        val msg = input.toInputMessage(++sequence)
        val json = ProtocolJson.encodeToString(InputMessage.serializer(), msg)
        ws.send(json)
    }

    // ─── WebSocketListener ────────────────────────────────────────────────────

    override fun onOpen(webSocket: WebSocket, response: Response) {
        Log.i(TAG, "WebSocket opened")
        this.webSocket = webSocket
        val host = pendingHost ?: return

        _connectionState.value = ConnectionState.PairingPending(host)

        // Send pairing request
        val pairMsg = PairMessage(pin = pendingPin, deviceName = deviceName)
        webSocket.send(ProtocolJson.encodeToString(PairMessage.serializer(), pairMsg))
    }

    override fun onMessage(webSocket: WebSocket, text: String) {
        Log.d(TAG, "Received: $text")
        when (peekType(text)) {
            "pair_result" -> handlePairResult(text)
            "pong" -> { /* heartbeat acknowledged */ }
            "disconnect" -> {
                Log.i(TAG, "Server requested disconnect")
                handleServerDisconnect()
            }
        }
    }

    override fun onFailure(
        webSocket: WebSocket,
        t: Throwable,
        response: Response?
    ) {
        val error = buildString {
            append("Connection failed: ")
            append(t::class.simpleName ?: "UnknownException")
            append(": ")
            append(t.message ?: "No error message")

            if (response != null) {
                append(" | HTTP Status: ")
                append(response.code)
                append(" | HTTP Message: ")
                append(response.message)
            }
        }

        Log.e(TAG, error, t)

        heartbeatJob?.cancel()
        this.webSocket = null

        _connectionState.value = ConnectionState.Error(error)
    }

    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
        Log.i(TAG, "WebSocket closed: $reason")
        heartbeatJob?.cancel()
        this.webSocket = null
        _connectionState.value = ConnectionState.Disconnected
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    private fun doConnect(host: DiscoveredHost) {
        _connectionState.value = ConnectionState.Connecting(host)
        val url = "ws://${host.ip}:${host.port}/ws"
        Log.i(TAG, "Connecting to $url")

        val request = Request.Builder().url(url).build()
        okHttpClient.newWebSocket(request, this)
    }

    private fun handlePairResult(json: String) {
        val result = runCatching {
            ProtocolJson.decodeFromString(PairResultMessage.serializer(), json)
        }.getOrNull() ?: return

        val host = pendingHost ?: return
        if (result.success) {
            _connectionState.value = ConnectionState.Connected(host, deviceName)
            startHeartbeat()
        } else {
            _connectionState.value = ConnectionState.Error("Pairing failed: ${result.message}")
            webSocket?.close(1000, "pair_failed")
            webSocket = null
        }
    }

    private fun handleServerDisconnect() {
        heartbeatJob?.cancel()
        webSocket?.close(1000, "server_disconnect")
        webSocket = null
        _connectionState.value = ConnectionState.Disconnected
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        // Uses appScope — outlives any ViewModel, stays alive for the whole session
        heartbeatJob = appScope.launch {
            while (isActive) {
                delay(HEARTBEAT_INTERVAL_MS)
                val ws = webSocket ?: break
                val ping = PingMessage(timestamp = System.currentTimeMillis())
                ws.send(ProtocolJson.encodeToString(PingMessage.serializer(), ping))
            }
        }
    }
}