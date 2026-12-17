package com.wifigamepad.controller.network

import android.util.Log
import com.wifigamepad.controller.di.ApplicationScope
import com.wifigamepad.controller.domain.model.ConnectionState
import com.wifigamepad.controller.domain.model.ControllerInput
import com.wifigamepad.controller.domain.model.DiscoveredHost
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.*
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Large/small motor strength, 0–255, matching the XInput range the PC reports. */
data class RumbleEvent(val largeMotor: Int, val smallMotor: Int)

@Singleton
class GamepadWebSocketClient @Inject constructor(
    @ApplicationScope private val appScope: CoroutineScope
) {
    companion object {
        private const val TAG = "WsClient"
        private const val HEARTBEAT_INTERVAL_MS = 3_000L
        private const val INPUT_THROTTLE_MS     = 16L    // ~60 Hz
        private const val INPUT_KEEPALIVE_MS    = 100L
    }

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    // Rumble events from the game, relayed via the PC host. Replay = 0 so a
    // late subscriber (e.g. screen rotation) doesn't replay a stale buzz.
    private val _rumbleEvents = MutableSharedFlow<RumbleEvent>(replay = 0, extraBufferCapacity = 4)
    val rumbleEvents: SharedFlow<RumbleEvent> = _rumbleEvents.asSharedFlow()

    // Every connection attempt gets its own OkHttpClient so there is no
    // stale connection-pool state carried over from the previous session.
    private var httpClient: OkHttpClient? = null
    private var webSocket: WebSocket? = null

    private var sequence     = 0L
    private var pendingHost  : DiscoveredHost? = null
    private var pendingPin   = ""
    private var deviceName   = "Android"
    private var heartbeatJob : Job? = null
    private var lastInput    : ControllerInput? = null
    private var lastInputSentMs = 0L

    // ─── Public API ───────────────────────────────────────────────────────────

    fun connect(host: DiscoveredHost, pin: String, name: String) {
        // Tear down any previous session completely before starting a new one.
        // This ensures the OkHttp dispatcher has no lingering state.
        tearDown(notifyState = false)

        pendingHost = host
        pendingPin  = pin
        deviceName  = name
        sequence    = 0L
        lastInput   = null

        doConnect(host)
    }

    fun disconnect(reason: String = "user_disconnect") {
        tearDown(notifyState = true, reason = reason)
        _connectionState.value = ConnectionState.Disconnected
    }

    fun sendInput(input: ControllerInput) {
        val ws = webSocket ?: return
        if (_connectionState.value !is ConnectionState.Connected) return

        val now     = System.currentTimeMillis()
        val elapsed = now - lastInputSentMs
        if (input == lastInput && elapsed < INPUT_KEEPALIVE_MS) return
        if (input != lastInput && elapsed < INPUT_THROTTLE_MS)  return

        lastInput        = input
        lastInputSentMs  = now
        val json = ProtocolJson.encodeToString(InputMessage.serializer(), input.toInputMessage(++sequence))
        ws.send(json)
    }

    // ─── Internal ─────────────────────────────────────────────────────────────

    /**
     * Fully tears down the current WebSocket + OkHttpClient so the next
     * [connect] call starts with a clean slate. OkHttp's connection pool and
     * dispatcher are both shut down, which prevents the "can't reconnect
     * without restarting the server" bug caused by stale pool entries.
     */
    private fun tearDown(notifyState: Boolean, reason: String = "user_disconnect") {
        heartbeatJob?.cancel()
        heartbeatJob = null

        val ws = webSocket
        webSocket = null
        try {
            ws?.send(
                ProtocolJson.encodeToString(
                    DisconnectMessage.serializer(),
                    DisconnectMessage(type = "disconnect", reason = reason)
                )
            )
            ws?.close(1000, reason)
        } catch (_: Exception) { /* ignore if already closed */ }

        // Shut down the per-session client so its connection pool is evicted.
        try {
            httpClient?.dispatcher?.cancelAll()
            httpClient?.connectionPool?.evictAll()
            httpClient?.dispatcher?.executorService?.shutdown()
        } catch (_: Exception) {}
        httpClient = null

        // Make sure we don't leave the motors buzzing after disconnect.
        _rumbleEvents.tryEmit(RumbleEvent(0, 0))

        if (notifyState) {
            _connectionState.value = ConnectionState.Disconnected
        }
    }

    private fun doConnect(host: DiscoveredHost) {
        _connectionState.value = ConnectionState.Connecting(host)

        // Fresh client for every connection — no pool carry-over
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(0,  TimeUnit.SECONDS)   // keep-alive: no read timeout
            .writeTimeout(10, TimeUnit.SECONDS)
            .pingInterval(0, TimeUnit.SECONDS)   // we drive heartbeat manually
            .retryOnConnectionFailure(false)      // don't silently retry; surface errors
            .build()
        httpClient = client

        val url     = "ws://${host.ip}:${host.port}/ws"
        Log.i(TAG, "Connecting to $url")
        val request = Request.Builder().url(url).build()
        client.newWebSocket(request, Listener())
    }

    // ─── WebSocket listener (inner class — one per connection) ────────────────
    //
    // Using an inner class (rather than `this`) means old listener callbacks
    // from a previous connection that arrive late are ignored — the new
    // connection has its own Listener instance.

    private inner class Listener : WebSocketListener() {

        override fun onOpen(webSocket: WebSocket, response: Response) {
            Log.i(TAG, "WebSocket opened")
            this@GamepadWebSocketClient.webSocket = webSocket
            val host = pendingHost ?: return
            _connectionState.value = ConnectionState.PairingPending(host)
            webSocket.send(
                ProtocolJson.encodeToString(
                    PairMessage.serializer(),
                    PairMessage(pin = pendingPin, deviceName = deviceName)
                )
            )
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            Log.d(TAG, "Received: $text")
            when (peekType(text)) {
                "pair_result" -> handlePairResult(text)
                "pong"        -> { /* heartbeat ack */ }
                "disconnect"  -> handleServerDisconnect()
                "rumble"      -> handleRumble(text)
            }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            val msg = buildString {
                append("Connection failed: ")
                append(t::class.simpleName ?: "UnknownException")
                append(": ")
                append(t.message ?: "No message")
                if (response != null) append(" | HTTP ${response.code}: ${response.message}")
            }
            Log.e(TAG, msg, t)
            heartbeatJob?.cancel()
            this@GamepadWebSocketClient.webSocket = null
            _connectionState.value = ConnectionState.Error(msg)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            Log.i(TAG, "WebSocket closed: $reason")
            heartbeatJob?.cancel()
            this@GamepadWebSocketClient.webSocket = null
            // Only emit Disconnected if we didn't already set a new state
            // (e.g. a new connect() call may have already set Connecting)
            if (_connectionState.value !is ConnectionState.Connecting) {
                _connectionState.value = ConnectionState.Disconnected
            }
        }
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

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

    private fun handleRumble(json: String) {
        val msg = runCatching {
            ProtocolJson.decodeFromString(RumbleMessage.serializer(), json)
        }.getOrNull() ?: return
        _rumbleEvents.tryEmit(RumbleEvent(msg.largeMotor, msg.smallMotor))
    }

    private fun handleServerDisconnect() {
        heartbeatJob?.cancel()
        webSocket?.close(1000, "server_disconnect")
        webSocket = null
        _connectionState.value = ConnectionState.Disconnected
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = appScope.launch {
            while (isActive) {
                delay(HEARTBEAT_INTERVAL_MS)
                val ws = webSocket ?: break
                ws.send(
                    ProtocolJson.encodeToString(
                        PingMessage.serializer(),
                        PingMessage(timestamp = System.currentTimeMillis())
                    )
                )
            }
        }
    }
}
