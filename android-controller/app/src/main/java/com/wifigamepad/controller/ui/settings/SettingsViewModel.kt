package com.wifigamepad.controller.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wifigamepad.controller.data.InputRate
import com.wifigamepad.controller.data.PreferencesRepository
import com.wifigamepad.controller.data.TriggerMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val deviceName:   String      = "",
    val deadZone:     Float       = 0.08f,
    val sensitivity:  Float       = 1.0f,
    val vibration:    Boolean     = true,
    val inputRate:    InputRate   = InputRate.HZ_60,
    val triggerMode:  TriggerMode = TriggerMode.ANALOG,
    val keepScreenOn: Boolean     = true,
    val showLatency:  Boolean     = false,
    val swapSticks:   Boolean     = false,
    val invertLeftY:  Boolean     = false,
    val invertRightY: Boolean     = false,
    val saved:        Boolean     = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: PreferencesRepository
) : ViewModel() {

    private val _ui = MutableStateFlow(SettingsUiState())
    val ui: StateFlow<SettingsUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                prefs.deviceName, prefs.deadZone, prefs.sensitivity,
                prefs.vibration, prefs.inputRateHz, prefs.triggerMode,
                prefs.keepScreenOn, prefs.showLatency, prefs.swapSticks,
                prefs.invertLeftY, prefs.invertRightY
            ) { arr ->
                SettingsUiState(
                    deviceName   = arr[0]  as String,
                    deadZone     = arr[1]  as Float,
                    sensitivity  = arr[2]  as Float,
                    vibration    = arr[3]  as Boolean,
                    inputRate    = InputRate.fromHz(arr[4] as Int),
                    triggerMode  = TriggerMode.valueOf(arr[5] as String),
                    keepScreenOn = arr[6]  as Boolean,
                    showLatency  = arr[7]  as Boolean,
                    swapSticks   = arr[8]  as Boolean,
                    invertLeftY  = arr[9]  as Boolean,
                    invertRightY = arr[10] as Boolean,
                )
            }.collect { _ui.value = it }
        }
    }

    fun onDeviceNameChanged(v: String)    = dirty { it.copy(deviceName   = v) }
    fun onDeadZoneChanged(v: Float)       = dirty { it.copy(deadZone     = v) }
    fun onSensitivityChanged(v: Float)    = dirty { it.copy(sensitivity  = v) }
    fun onVibrationChanged(v: Boolean)    = dirty { it.copy(vibration    = v) }
    fun onInputRateChanged(v: InputRate)  = dirty { it.copy(inputRate    = v) }
    fun onTriggerModeChanged(v: TriggerMode) = dirty { it.copy(triggerMode = v) }
    fun onKeepScreenOnChanged(v: Boolean) = dirty { it.copy(keepScreenOn = v) }
    fun onShowLatencyChanged(v: Boolean)  = dirty { it.copy(showLatency  = v) }
    fun onSwapSticksChanged(v: Boolean)   = dirty { it.copy(swapSticks   = v) }
    fun onInvertLeftYChanged(v: Boolean)  = dirty { it.copy(invertLeftY  = v) }
    fun onInvertRightYChanged(v: Boolean) = dirty { it.copy(invertRightY = v) }

    private fun dirty(block: (SettingsUiState) -> SettingsUiState) =
        _ui.update { block(it).copy(saved = false) }

    fun save() {
        viewModelScope.launch {
            val s = _ui.value
            prefs.saveDeviceName(s.deviceName)
            prefs.saveDeadZone(s.deadZone)
            prefs.saveSensitivity(s.sensitivity)
            prefs.saveVibration(s.vibration)
            prefs.saveInputRateHz(s.inputRate.hz)
            prefs.saveTriggerMode(s.triggerMode.name)
            prefs.saveKeepScreenOn(s.keepScreenOn)
            prefs.saveShowLatency(s.showLatency)
            prefs.saveSwapSticks(s.swapSticks)
            prefs.saveInvertLeftY(s.invertLeftY)
            prefs.saveInvertRightY(s.invertRightY)
            _ui.update { it.copy(saved = true) }
        }
    }
}