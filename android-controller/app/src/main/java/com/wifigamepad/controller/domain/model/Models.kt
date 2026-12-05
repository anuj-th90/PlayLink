package com.wifigamepad.controller.domain.model

// ─── Discovery ───────────────────────────────────────────────────────────────

data class DiscoveredHost(
    val name: String,
    val ip: String,
    val port: Int,
    val lastSeenMs: Long = System.currentTimeMillis()
)

// ─── Connection ───────────────────────────────────────────────────────────────

sealed class ConnectionState {
    data object Disconnected : ConnectionState()
    data class Connecting(val host: DiscoveredHost) : ConnectionState()
    data class PairingPending(val host: DiscoveredHost) : ConnectionState()
    data class Connected(val host: DiscoveredHost, val deviceName: String) : ConnectionState()
    data class Error(val message: String) : ConnectionState()
}

// ─── Controller input ─────────────────────────────────────────────────────────

data class ControllerInput(
    val buttons: ButtonState = ButtonState(),
    val triggers: TriggerState = TriggerState(),
    val leftStick: StickState = StickState(),
    val rightStick: StickState = StickState(),
    val dpad: DPadState = DPadState()
)

data class ButtonState(
    val a: Boolean = false,
    val b: Boolean = false,
    val x: Boolean = false,
    val y: Boolean = false,
    val lb: Boolean = false,
    val rb: Boolean = false,
    val start: Boolean = false,
    val select: Boolean = false,
    val ls: Boolean = false,   // left stick click
    val rs: Boolean = false,   // right stick click
    val guide: Boolean = false
)

data class TriggerState(
    val lt: Float = 0f,   // 0.0 – 1.0
    val rt: Float = 0f
)

/** Normalized joystick axes: -1.0 to +1.0 */
data class StickState(
    val x: Float = 0f,
    val y: Float = 0f
)

data class DPadState(
    val up: Boolean = false,
    val down: Boolean = false,
    val left: Boolean = false,
    val right: Boolean = false
)
