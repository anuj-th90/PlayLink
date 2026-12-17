package com.wifigamepad.controller.ui.controller

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wifigamepad.controller.data.ControllerLayout
import com.wifigamepad.controller.data.PreferencesRepository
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

    // ─── Layout ───────────────────────────────────────────────────────────────
    val layout: StateFlow<ControllerLayout> = prefs.controllerLayout
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ControllerLayout())

    // ─── Mutable input state ───────────────────────────────────────────────────
    private val _input = MutableStateFlow(ControllerInput())
    val input: StateFlow<ControllerInput> = _input.asStateFlow()

    val connectionState = wsClient.connectionState

    init {
        viewModelScope.launch { prefs.deadZone.collect { _deadZone.value = it } }
        viewModelScope.launch { prefs.sensitivity.collect { _sensitivity.value = it } }
        viewModelScope.launch { _input.collect { wsClient.sendInput(it) } }
        viewModelScope.launch { prefs.vibration.collect { rumbleController.setEnabled(it) } }
        viewModelScope.launch { wsClient.rumbleEvents.collect { rumbleController.onRumble(it) } }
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

    fun onLeftTrigger(value: Float)  { _input.update { it.copy(triggers = it.triggers.copy(lt = value.coerceIn(0f, 1f))) } }
    fun onRightTrigger(value: Float) { _input.update { it.copy(triggers = it.triggers.copy(rt = value.coerceIn(0f, 1f))) } }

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
