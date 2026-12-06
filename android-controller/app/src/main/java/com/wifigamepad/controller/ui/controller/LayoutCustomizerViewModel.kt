package com.wifigamepad.controller.ui.controller

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wifigamepad.controller.data.ButtonLayout
import com.wifigamepad.controller.data.ControllerLayout
import com.wifigamepad.controller.data.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LayoutCustomizerViewModel @Inject constructor(
    private val prefs: PreferencesRepository
) : ViewModel() {

    val layout: StateFlow<ControllerLayout> = prefs.controllerLayout
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ControllerLayout())

    fun updateGroupScale(group: String, scale: Float) {
        viewModelScope.launch {
            val current = layout.value.forGroup(group)
            prefs.saveButtonLayout(group, current.copy(
                scaleX = scale.coerceIn(0.5f, 2f),
                scaleY = scale.coerceIn(0.5f, 2f)
            ))
        }
    }

    fun updateGroupOffset(group: String, offsetX: Float, offsetY: Float) {
        viewModelScope.launch {
            val current = layout.value.forGroup(group)
            prefs.saveButtonLayout(group, current.copy(offsetX = offsetX, offsetY = offsetY))
        }
    }

    fun resetLayout() { viewModelScope.launch { prefs.resetLayout() } }
}

fun ControllerLayout.forGroup(key: String): ButtonLayout = when (key) {
    "lt"     -> lt
    "rt"     -> rt
    "lb"     -> lb
    "rb"     -> rb
    "select" -> select
    "guide"  -> guide
    "start"  -> start
    "face"   -> faceButtons
    "lstick" -> leftStick
    "rstick" -> rightStick
    "dpad"   -> dpad
    else     -> ButtonLayout()
}
