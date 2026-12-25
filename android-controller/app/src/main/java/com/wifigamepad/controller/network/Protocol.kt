package com.wifigamepad.controller.network

import com.wifigamepad.controller.domain.model.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

// ─── Serializer ───────────────────────────────────────────────────────────────

val ProtocolJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    encodeDefaults = true
}

fun peekType(json: String): String? = runCatching {
    ProtocolJson.parseToJsonElement(json).jsonObject["type"]?.jsonPrimitive?.content
}.getOrNull()

// ─── Android → PC ─────────────────────────────────────────────────────────────

@Serializable
data class PairMessage(
    val type: String = "pair",
    val pin: String,
    val deviceName: String
)

@Serializable
data class InputMessage(
    val type: String = "input",
    val sequence: Long,
    val timestamp: Long,
    val buttons: ButtonsDto,
    val triggers: TriggersDto,
    val sticks: SticksDto,
    val dpad: DPadDto
)

@Serializable
data class ButtonsDto(
    val a: Boolean,
    val b: Boolean,
    val x: Boolean,
    val y: Boolean,
    val lb: Boolean,
    val rb: Boolean,
    val start: Boolean,
    val select: Boolean,
    val ls: Boolean,
    val rs: Boolean,
    val guide: Boolean
)

@Serializable
data class TriggersDto(val lt: Float, val rt: Float)

@Serializable
data class SticksDto(
    val leftX: Float, val leftY: Float,
    val rightX: Float, val rightY: Float
)

@Serializable
data class DPadDto(
    val up: Boolean,
    val down: Boolean,
    val left: Boolean,
    val right: Boolean
)

@Serializable
data class PingMessage(
    val type: String = "ping",
    val timestamp: Long
)

/** Phone battery level, sent periodically so the dashboard can warn before it dies. */
@Serializable
data class BatteryMessage(
    val type: String = "battery",
    val percent: Int,
    val charging: Boolean
)

// ─── PC → Android ─────────────────────────────────────────────────────────────

@Serializable
data class PairResultMessage(
    val type: String,
    val success: Boolean,
    val message: String
)

@Serializable
data class PongMessage(val type: String, val timestamp: Long)

@Serializable
data class DisconnectMessage(val type: String, val reason: String)

/** Force-feedback from the game, relayed from the PC's virtual gamepad. 0–255 per motor. */
@Serializable
data class RumbleMessage(
    val type: String = "rumble",
    val largeMotor: Int,
    val smallMotor: Int
)

// ─── UDP Beacon ───────────────────────────────────────────────────────────────

@Serializable
data class DiscoveryBeacon(
    val type: String,
    val name: String,
    val ip: String,
    val port: Int,
    val version: String = "1"
)

// ─── Mapping ──────────────────────────────────────────────────────────────────

fun ControllerInput.toInputMessage(sequence: Long): InputMessage = InputMessage(
    sequence = sequence,
    timestamp = System.currentTimeMillis(),
    buttons = ButtonsDto(
        a = buttons.a, b = buttons.b, x = buttons.x, y = buttons.y,
        lb = buttons.lb, rb = buttons.rb,
        start = buttons.start, select = buttons.select,
        ls = buttons.ls, rs = buttons.rs, guide = buttons.guide
    ),
    triggers = TriggersDto(lt = triggers.lt, rt = triggers.rt),
    sticks = SticksDto(
        leftX = leftStick.x, leftY = leftStick.y,
        rightX = rightStick.x, rightY = rightStick.y
    ),
    dpad = DPadDto(
        up = dpad.up, down = dpad.down,
        left = dpad.left, right = dpad.right
    )
)
