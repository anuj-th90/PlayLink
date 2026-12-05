package com.wifigamepad.controller.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wifigamepad.controller.data.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val deviceName: String = "",
    val deadZone: Float = 0.08f,
    val sensitivity: Float = 1.0f,
    val saved: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: PreferencesRepository
) : ViewModel() {

    private val _ui = MutableStateFlow(SettingsUiState())
    val ui: StateFlow<SettingsUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            combine(prefs.deviceName, prefs.deadZone, prefs.sensitivity) { name, dz, sens ->
                SettingsUiState(deviceName = name, deadZone = dz, sensitivity = sens)
            }.collect { _ui.value = it }
        }
    }

    fun onDeviceNameChanged(v: String) = _ui.update { it.copy(deviceName = v, saved = false) }
    fun onDeadZoneChanged(v: Float)    = _ui.update { it.copy(deadZone = v,    saved = false) }
    fun onSensitivityChanged(v: Float) = _ui.update { it.copy(sensitivity = v, saved = false) }

    fun save() {
        viewModelScope.launch {
            prefs.saveDeviceName(_ui.value.deviceName)
            prefs.saveDeadZone(_ui.value.deadZone)
            prefs.saveSensitivity(_ui.value.sensitivity)
            _ui.update { it.copy(saved = true) }
        }
    }
}
