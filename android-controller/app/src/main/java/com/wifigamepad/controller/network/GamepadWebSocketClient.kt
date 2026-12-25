package com.wifigamepad.controller.network

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.util.Log
import com.wifigamepad.controller.di.ApplicationScope
import com.wifigamepad.controller.domain.model.ConnectionState
import com.wifigamepad.controller.domain.model.ControllerInput
import com.wifigamepad.controller.domain.model.DiscoveredHost
import dagger.hilt.android.qualifiers.ApplicationContext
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
    @ApplicationScope private val appScope: CoroutineScope,
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "WsClient"
        private const val HEARTBEAT_INTERVAL_MS = 3_000L
        private const val DEFAULT_INPUT_RATE_HZ = 60
        private const val INPUT_KEEPALIVE_MS    = 100L
        // Battery rarely changes meaningfully faster than this — no point
        // reporting it on every 3s heartbeat tick.
        private const val BATTERY_REPORT_INTERVAL_MS = 30_000L
    }

    // Was a hardcoded `const val INPUT_THROTTLE_MS = 16L` (60Hz) — but
    // Settings → "Input rate" (InputRate: 30/60/90/120Hz) was already stored
    // in PreferencesRepository and never actually applied anywhere. Now
    // settable via setInputRateHz(), called from ControllerViewModel.
    @Volatile private var inputThrottleMs: Long = 1000L / DEFAULT_INPUT_RATE_HZ

    /** Changes how often sendInput() will actually transmit a changed value. */
    fun setInputRateHz(hz: Int) {
        if (hz <= 0) return
        inputThrottleMs = (1000L / hz).coerceAtLeast(1L)
    }

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    // Round-trip latency to the PC, measured from the existing ping/pong
    // heartbeat (every HEARTBEAT_INTERVAL_MS) — no extra traffic needed, we
    // were already sending pings and discarding the pong replies. null until
    // the first pong of a session arrives; reset to null on disconnect so a
    // stale number from a previous session is never shown.
    private val _latencyMs = MutableStateFlow<Long?>(null)
    val latencyMs: StateFlow<Long?> = _latencyMs.asStateFlow()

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
    private var pendingFlushJob: Job? = null
    private var lastBatterySentMs = 0L
    private var lastBatteryPercent = -1
    private var lastBatteryCharging: Boolean? = null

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
        latestRequestedInput = null
        _latencyMs.value = null

        doConnect(host)
    }

    fun disconnect(reason: String = "user_disconnect") {
        tearDown(notifyState = true, reason = reason)
        _connectionState.value = ConnectionState.Disconnected
    }

    fun sendInput(input: ControllerInput) {
        latestRequestedInput = input // see scheduleTrailingFlush for why this is tracked separately

        val ws = webSocket ?: return
        if (_connectionState.value !is ConnectionState.Connected) return

        val now     = System.currentTimeMillis()
        val elapsed = now - lastInputSentMs
        if (input == lastInput && elapsed < INPUT_KEEPALIVE_MS) return

        if (input != lastInput && elapsed < inputThrottleMs) {
            // Rate-limited to the user's configured input rate (Settings →
            // "Input rate", default 60Hz) — but this must NOT be a silent
            // drop. _input only re-emits when something actually changes
            // (button press, stick move, stick RELEASE), so if this changed
            // value happens to land inside the throttle window of the
            // previous send — which is virtually guaranteed for a release,
            // since onDragEnd fires immediately after the last onDrag — and
            // nothing else changes afterwards, there is no future emission
            // to naturally flush it. That previously left the PC holding the
            // last non-zero stick position forever (reported as "steering
            // stays turned after letting go of the stick"). Schedule a
            // trailing flush instead of dropping it, so the latest state is
            // always eventually delivered even if this was the final update.
            scheduleTrailingFlush(input, inputThrottleMs - elapsed)
            return
        }

        pendingFlushJob?.cancel()
        lastInput        = input
        lastInputSentMs  = now
        val json = ProtocolJson.encodeToString(InputMessage.serializer(), input.toInputMessage(++sequence))
        ws.send(json)
    }

    // The most recent input ControllerViewModel asked to send, regardless of
    // whether it was actually transmitted yet — tracked separately from
    // lastInput (which only reflects what was last put ON THE WIRE) so a
    // scheduled trailing flush can tell whether it's still current or a
    // newer sendInput() call has since superseded it.
    @Volatile private var latestRequestedInput: ControllerInput? = null

    private fun scheduleTrailingFlush(input: ControllerInput, delayMs: Long) {
        pendingFlushJob?.cancel()
        pendingFlushJob = appScope.launch {
            delay(delayMs.coerceAtLeast(1L))
            // Only flush if this is still the latest state requested and the
            // connection is still up — a newer sendInput() call (or a
            // disconnect) in the meantime takes priority and already
            // handled/will handle delivery itself.
            if (input != latestRequestedInput) return@launch
            val ws = webSocket ?: return@launch
            if (_connectionState.value !is ConnectionState.Connected) return@launch

            lastInput = input
            lastInputSentMs = System.currentTimeMillis()
            val json = ProtocolJson.encodeToString(InputMessage.serializer(), input.toInputMessage(++sequence))
            ws.send(json)
        }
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
        pendingFlushJob?.cancel()
        pendingFlushJob = null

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
                "pong"        -> handlePong(text)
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
            // The rumble motor now loops indefinitely at the last requested
            // amplitude (see RumbleController) instead of self-expiring after
            // a short one-shot, so any path that ends the session must
            // explicitly stop it — otherwise an unexpected drop mid-rumble
            // would leave the phone buzzing forever.
            _rumbleEvents.tryEmit(RumbleEvent(0, 0))
            _latencyMs.value = null
            _connectionState.value = ConnectionState.Error(msg)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            Log.i(TAG, "WebSocket closed: $reason")
            heartbeatJob?.cancel()
            this@GamepadWebSocketClient.webSocket = null
            _rumbleEvents.tryEmit(RumbleEvent(0, 0))
            _latencyMs.value = null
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

    private fun handlePong(json: String) {
        val msg = runCatching {
            ProtocolJson.decodeFromString(PongMessage.serializer(), json)
        }.getOrNull() ?: return
        val rtt = System.currentTimeMillis() - msg.timestamp
        if (rtt >= 0) _latencyMs.value = rtt // guard against clock adjustments mid-flight
    }

    private fun handleServerDisconnect() {
        heartbeatJob?.cancel()
        webSocket?.close(1000, "server_disconnect")
        webSocket = null
        _rumbleEvents.tryEmit(RumbleEvent(0, 0))
        _latencyMs.value = null
        _connectionState.value = ConnectionState.Disconnected
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        // Reset so a fresh session always reports its current battery level
        // once, rather than waiting out the interval from the previous session.
        lastBatterySentMs = 0L
        lastBatteryPercent = -1
        lastBatteryCharging = null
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
                maybeSendBattery(ws)
            }
        }
    }

    /**
     * Reads the sticky battery-changed broadcast (no registered receiver needed)
     * and sends it to the PC when it's changed, or periodically as a keepalive
     * so the dashboard doesn't show stale data if a single update was missed.
     */
    private fun maybeSendBattery(ws: WebSocket) {
        val now = System.currentTimeMillis()
        if (now - lastBatterySentMs < BATTERY_REPORT_INTERVAL_MS &&
            lastBatteryPercent >= 0
        ) return

        val status = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull() ?: return

        val level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return
        val percent = (level * 100) / scale

        val plugged = status.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val charging = plugged != 0

        if (percent == lastBatteryPercent && charging == lastBatteryCharging &&
            now - lastBatterySentMs < BATTERY_REPORT_INTERVAL_MS
        ) return

        lastBatteryPercent = percent
        lastBatteryCharging = charging
        lastBatterySentMs = now

        ws.send(
            ProtocolJson.encodeToString(
                BatteryMessage.serializer(),
                BatteryMessage(percent = percent, charging = charging)
            )
        )
    }
}
