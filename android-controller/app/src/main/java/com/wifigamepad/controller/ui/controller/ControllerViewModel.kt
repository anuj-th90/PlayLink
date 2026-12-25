package com.wifigamepad.controller.ui.controller

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wifigamepad.controller.data.ControllerLayout
import com.wifigamepad.controller.data.PreferencesRepository
import com.wifigamepad.controller.data.TriggerMode
import com.wifigamepad.controller.domain.model.*
import com.wifigamepad.controller.haptics.RumbleController
import com.wifigamepad.controller.network.GamepadWebSocketClient
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.hypot

@HiltViewModel
class ControllerViewModel @Inject constructor(
    private val wsClient: GamepadWebSocketClient,
    private val prefs: PreferencesRepository,
    private val rumbleController: RumbleController
) : ViewModel() {

    // ─── Settings ─────────────────────────────────────────────────────────────
    private val _deadZone    = MutableStateFlow(0.08f)
    private val _sensitivity = MutableStateFlow(1.0f)
    // Both triggerMode and inputRate (below) were previously stored by
    // SettingsViewModel/PreferencesRepository but never actually read
    // anywhere — changing them in Settings had no effect.
    private val _triggerMode = MutableStateFlow(TriggerMode.ANALOG)

    // ─── Layout ───────────────────────────────────────────────────────────────
    val layout: StateFlow<ControllerLayout> = prefs.controllerLayout
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ControllerLayout())

    // ─── Mutable input state ───────────────────────────────────────────────────
    private val _input = MutableStateFlow(ControllerInput())
    val input: StateFlow<ControllerInput> = _input.asStateFlow()

    val connectionState = wsClient.connectionState
    val latencyMs: StateFlow<Long?> = wsClient.latencyMs
    val showLatency: StateFlow<Boolean> = prefs.showLatency
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        viewModelScope.launch { prefs.deadZone.collect { _deadZone.value = it } }
        viewModelScope.launch { prefs.sensitivity.collect { _sensitivity.value = it } }
        viewModelScope.launch { _input.collect { wsClient.sendInput(it) } }
        viewModelScope.launch { prefs.vibration.collect { rumbleController.setEnabled(it) } }
        viewModelScope.launch { wsClient.rumbleEvents.collect { rumbleController.onRumble(it) } }
        viewModelScope.launch {
            prefs.triggerMode.collect { name ->
                _triggerMode.value = runCatching { TriggerMode.valueOf(name) }.getOrDefault(TriggerMode.ANALOG)
            }
        }
        // inputRateHz governs GamepadWebSocketClient's send throttle directly —
        // no local copy needed, the ViewModel has nothing else to do with it.
        viewModelScope.launch { prefs.inputRateHz.collect { wsClient.setInputRateHz(it) } }
    }

    override fun onCleared() {
        super.onCleared()
        // Don't leave the motor buzzing if the screen is torn down mid-rumble.
        rumbleController.stop()
    }

    // ─── Button events ────────────────────────────────────────────────────────

    fun onButtonChanged(button: GamepadButton, pressed: Boolean) {
        _input.update { current ->
            val b = current.buttons
            current.copy(buttons = when (button) {
                GamepadButton.A      -> b.copy(a      = pressed)
                GamepadButton.B      -> b.copy(b      = pressed)
                GamepadButton.X      -> b.copy(x      = pressed)
                GamepadButton.Y      -> b.copy(y      = pressed)
                GamepadButton.LB     -> b.copy(lb     = pressed)
                GamepadButton.RB     -> b.copy(rb     = pressed)
                GamepadButton.START  -> b.copy(start  = pressed)
                GamepadButton.SELECT -> b.copy(select = pressed)
                GamepadButton.GUIDE  -> b.copy(guide  = pressed)
                GamepadButton.LS     -> b.copy(ls     = pressed)
                GamepadButton.RS     -> b.copy(rs     = pressed)
            })
        }
    }

    fun onDPadChanged(up: Boolean, down: Boolean, left: Boolean, right: Boolean) {
        _input.update { it.copy(dpad = DPadState(up, down, left, right)) }
    }

    // ─── Trigger events ───────────────────────────────────────────────────────

    fun onLeftTrigger(value: Float)  { _input.update { it.copy(triggers = it.triggers.copy(lt = applyTriggerMode(value))) } }
    fun onRightTrigger(value: Float) { _input.update { it.copy(triggers = it.triggers.copy(rt = applyTriggerMode(value))) } }

    private fun applyTriggerMode(value: Float): Float {
        val clamped = value.coerceIn(0f, 1f)
        return when (_triggerMode.value) {
            TriggerMode.ANALOG  -> clamped
            // Snap to a binary 0/1 at the halfway point, matching an Xbox
            // controller's "digital trigger" accessibility/compatibility mode
            // for games that only read trigger-as-button rather than a
            // pressure curve.
            TriggerMode.DIGITAL -> if (clamped >= 0.5f) 1f else 0f
        }
    }

    // ─── Joystick events ──────────────────────────────────────────────────────

    fun onLeftStick(rawX: Float, rawY: Float) {
        val (x, y) = applyDeadZoneAndSensitivity(rawX, rawY)
        _input.update { it.copy(leftStick = StickState(x, y)) }
    }

    fun onRightStick(rawX: Float, rawY: Float) {
        val (x, y) = applyDeadZoneAndSensitivity(rawX, rawY)
        _input.update { it.copy(rightStick = StickState(x, y)) }
    }

    fun onLeftStickReleased()  { _input.update { it.copy(leftStick  = StickState()) } }
    fun onRightStickReleased() { _input.update { it.copy(rightStick = StickState()) } }

    // ─── Dead zone + sensitivity ──────────────────────────────────────────────

    private fun applyDeadZoneAndSensitivity(rawX: Float, rawY: Float): Pair<Float, Float> {
        val deadZone    = _deadZone.value
        val sensitivity = _sensitivity.value
        val magnitude   = hypot(rawX, rawY)
        if (magnitude < deadZone) return 0f to 0f
        val scale = ((magnitude - deadZone) / (1f - deadZone)).coerceIn(0f, 1f) * sensitivity
        val nx = (rawX / magnitude) * scale
        val ny = (rawY / magnitude) * scale
        return nx.coerceIn(-1f, 1f) to ny.coerceIn(-1f, 1f)
    }

    fun disconnect() { wsClient.disconnect() }
}

enum class GamepadButton {
    A, B, X, Y, LB, RB, START, SELECT, GUIDE, LS, RS
}
