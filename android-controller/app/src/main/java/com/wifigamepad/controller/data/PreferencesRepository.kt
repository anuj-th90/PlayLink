package com.wifigamepad.controller.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "playlink_prefs")

data class ButtonLayout(
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f
)

data class ControllerLayout(
    // Individual triggers
    val lt: ButtonLayout = ButtonLayout(),
    val rt: ButtonLayout = ButtonLayout(),
    // Individual bumpers
    val lb: ButtonLayout = ButtonLayout(),
    val rb: ButtonLayout = ButtonLayout(),
    // Individual center buttons
    val select: ButtonLayout = ButtonLayout(),
    val guide:  ButtonLayout = ButtonLayout(),
    val start:  ButtonLayout = ButtonLayout(),
    // Groups (unchanged)
    val faceButtons: ButtonLayout = ButtonLayout(),
    val leftStick:   ButtonLayout = ButtonLayout(),
    val rightStick:  ButtonLayout = ButtonLayout(),
    val dpad:        ButtonLayout = ButtonLayout()
)

@Singleton
class PreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        val KEY_DEVICE_NAME = stringPreferencesKey("device_name")
        val KEY_LAST_IP     = stringPreferencesKey("last_ip")
        val KEY_LAST_PORT   = stringPreferencesKey("last_port")
        val KEY_DEAD_ZONE   = floatPreferencesKey("dead_zone")
        val KEY_SENSITIVITY = floatPreferencesKey("sensitivity")

        fun scaleXKey(g: String)  = floatPreferencesKey("layout_${g}_sx")
        fun scaleYKey(g: String)  = floatPreferencesKey("layout_${g}_sy")
        fun offsetXKey(g: String) = floatPreferencesKey("layout_${g}_ox")
        fun offsetYKey(g: String) = floatPreferencesKey("layout_${g}_oy")

        // All persisted group keys
        val GROUPS = listOf(
            "lt", "rt", "lb", "rb",
            "select", "guide", "start",
            "face", "lstick", "rstick", "dpad"
        )
    }

    val deviceName: Flow<String> = context.dataStore.data.map { it[KEY_DEVICE_NAME] ?: android.os.Build.MODEL }
    val lastIp:     Flow<String> = context.dataStore.data.map { it[KEY_LAST_IP]     ?: "" }
    val lastPort:   Flow<String> = context.dataStore.data.map { it[KEY_LAST_PORT]   ?: "55556" }
    val deadZone:   Flow<Float>  = context.dataStore.data.map { it[KEY_DEAD_ZONE]   ?: 0.08f }
    val sensitivity:Flow<Float>  = context.dataStore.data.map { it[KEY_SENSITIVITY] ?: 1.0f }

    val controllerLayout: Flow<ControllerLayout> = context.dataStore.data.map { prefs ->
        fun g(key: String) = ButtonLayout(
            scaleX  = prefs[scaleXKey(key)]  ?: 1f,
            scaleY  = prefs[scaleYKey(key)]  ?: 1f,
            offsetX = prefs[offsetXKey(key)] ?: 0f,
            offsetY = prefs[offsetYKey(key)] ?: 0f
        )
        ControllerLayout(
            lt = g("lt"), rt = g("rt"),
            lb = g("lb"), rb = g("rb"),
            select = g("select"), guide = g("guide"), start = g("start"),
            faceButtons = g("face"),
            leftStick   = g("lstick"),
            rightStick  = g("rstick"),
            dpad        = g("dpad")
        )
    }

    suspend fun saveLastHost(ip: String, port: Int) {
        context.dataStore.edit { it[KEY_LAST_IP] = ip; it[KEY_LAST_PORT] = port.toString() }
    }
    suspend fun saveDeadZone(value: Float)    { context.dataStore.edit { it[KEY_DEAD_ZONE]   = value } }
    suspend fun saveSensitivity(value: Float) { context.dataStore.edit { it[KEY_SENSITIVITY] = value } }
    suspend fun saveDeviceName(name: String)  { context.dataStore.edit { it[KEY_DEVICE_NAME] = name } }

    suspend fun saveButtonLayout(group: String, layout: ButtonLayout) {
        context.dataStore.edit { prefs ->
            prefs[scaleXKey(group)]  = layout.scaleX
            prefs[scaleYKey(group)]  = layout.scaleY
            prefs[offsetXKey(group)] = layout.offsetX
            prefs[offsetYKey(group)] = layout.offsetY
        }
    }

    suspend fun resetLayout() {
        context.dataStore.edit { prefs ->
            GROUPS.forEach { g ->
                prefs[scaleXKey(g)]  = 1f
                prefs[scaleYKey(g)]  = 1f
                prefs[offsetXKey(g)] = 0f
                prefs[offsetYKey(g)] = 0f
            }
        }
    }
}
