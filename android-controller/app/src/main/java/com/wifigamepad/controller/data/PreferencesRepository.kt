package com.wifigamepad.controller.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "playlink_prefs")

/** A host the user has successfully connected to before. */
@Serializable
data class RecentHost(
    val name: String,
    val ip: String,
    val port: Int,
    val lastConnectedAt: Long
)

data class ButtonLayout(
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f
)

data class ControllerLayout(
    val lt: ButtonLayout = ButtonLayout(),
    val rt: ButtonLayout = ButtonLayout(),
    val lb: ButtonLayout = ButtonLayout(),
    val rb: ButtonLayout = ButtonLayout(),
    val select: ButtonLayout = ButtonLayout(),
    val guide:  ButtonLayout = ButtonLayout(),
    val start:  ButtonLayout = ButtonLayout(),
    val faceButtons: ButtonLayout = ButtonLayout(),
    val leftStick:   ButtonLayout = ButtonLayout(),
    val rightStick:  ButtonLayout = ButtonLayout(),
    val dpad:        ButtonLayout = ButtonLayout()
)

/** Input rate options in Hz. */
enum class InputRate(val hz: Int, val label: String) {
    HZ_30(30, "30 Hz"),
    HZ_60(60, "60 Hz"),
    HZ_90(90, "90 Hz"),
    HZ_120(120, "120 Hz");
    companion object { fun fromHz(hz: Int) = entries.firstOrNull { it.hz == hz } ?: HZ_60 }
}

/** How triggers behave. */
enum class TriggerMode(val label: String, val description: String) {
    ANALOG("Analog", "Full pressure range (0–100%)"),
    DIGITAL("Digital", "Acts as a binary button (0 or 100%)")
}

@Singleton
class PreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        val KEY_DEVICE_NAME      = stringPreferencesKey("device_name")
        val KEY_LAST_IP          = stringPreferencesKey("last_ip")
        val KEY_LAST_PORT        = stringPreferencesKey("last_port")
        val KEY_RECENT_HOSTS     = stringPreferencesKey("recent_hosts_json")
        const val MAX_RECENT_HOSTS = 5
        val KEY_DEAD_ZONE        = floatPreferencesKey("dead_zone")
        val KEY_SENSITIVITY      = floatPreferencesKey("sensitivity")
        val KEY_VIBRATION        = booleanPreferencesKey("vibration_enabled")
        val KEY_INPUT_RATE_HZ    = intPreferencesKey("input_rate_hz")
        val KEY_TRIGGER_MODE     = stringPreferencesKey("trigger_mode")
        val KEY_KEEP_SCREEN_ON   = booleanPreferencesKey("keep_screen_on")
        val KEY_SHOW_LATENCY     = booleanPreferencesKey("show_latency_hud")
        val KEY_SWAP_STICKS      = booleanPreferencesKey("swap_sticks")       // LS/RS swap (southpaw)
        val KEY_INVERT_LEFT_Y    = booleanPreferencesKey("invert_left_y")
        val KEY_INVERT_RIGHT_Y   = booleanPreferencesKey("invert_right_y")

        fun scaleXKey(g: String)  = floatPreferencesKey("layout_${g}_sx")
        fun scaleYKey(g: String)  = floatPreferencesKey("layout_${g}_sy")
        fun offsetXKey(g: String) = floatPreferencesKey("layout_${g}_ox")
        fun offsetYKey(g: String) = floatPreferencesKey("layout_${g}_oy")

        val GROUPS = listOf(
            "lt", "rt", "lb", "rb",
            "select", "guide", "start",
            "face", "lstick", "rstick", "dpad"
        )
    }

    val deviceName:    Flow<String>  = context.dataStore.data.map { it[KEY_DEVICE_NAME]   ?: android.os.Build.MODEL }
    val lastIp:        Flow<String>  = context.dataStore.data.map { it[KEY_LAST_IP]       ?: "" }
    val lastPort:      Flow<String>  = context.dataStore.data.map { it[KEY_LAST_PORT]     ?: "55556" }

    /** Previously connected hosts, most recently connected first. */
    val recentHosts: Flow<List<RecentHost>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_RECENT_HOSTS] ?: return@map emptyList()
        runCatching { Json.decodeFromString<List<RecentHost>>(raw) }.getOrDefault(emptyList())
    }
    val deadZone:      Flow<Float>   = context.dataStore.data.map { it[KEY_DEAD_ZONE]     ?: 0.08f }
    val sensitivity:   Flow<Float>   = context.dataStore.data.map { it[KEY_SENSITIVITY]   ?: 1.0f }
    val vibration:     Flow<Boolean> = context.dataStore.data.map { it[KEY_VIBRATION]     ?: true }
    val inputRateHz:   Flow<Int>     = context.dataStore.data.map { it[KEY_INPUT_RATE_HZ] ?: 60 }
    val triggerMode:   Flow<String>  = context.dataStore.data.map { it[KEY_TRIGGER_MODE]  ?: TriggerMode.ANALOG.name }
    val keepScreenOn:  Flow<Boolean> = context.dataStore.data.map { it[KEY_KEEP_SCREEN_ON]?: true }
    val showLatency:   Flow<Boolean> = context.dataStore.data.map { it[KEY_SHOW_LATENCY]  ?: false }
    val swapSticks:    Flow<Boolean> = context.dataStore.data.map { it[KEY_SWAP_STICKS]   ?: false }
    val invertLeftY:   Flow<Boolean> = context.dataStore.data.map { it[KEY_INVERT_LEFT_Y] ?: false }
    val invertRightY:  Flow<Boolean> = context.dataStore.data.map { it[KEY_INVERT_RIGHT_Y]?: false }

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

    /** Records a host as successfully connected — call this on pairing success, not on every attempt. */
    suspend fun rememberHost(name: String, ip: String, port: Int) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_RECENT_HOSTS]
                ?.let { runCatching { Json.decodeFromString<List<RecentHost>>(it) }.getOrDefault(emptyList()) }
                ?: emptyList()

            val updated = listOf(RecentHost(name, ip, port, System.currentTimeMillis())) +
                current.filterNot { it.ip == ip && it.port == port }

            prefs[KEY_RECENT_HOSTS] = Json.encodeToString(
                ListSerializer(RecentHost.serializer()), updated.take(MAX_RECENT_HOSTS))
        }
    }

    suspend fun forgetHost(ip: String, port: Int) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_RECENT_HOSTS]
                ?.let { runCatching { Json.decodeFromString<List<RecentHost>>(it) }.getOrDefault(emptyList()) }
                ?: emptyList()
            prefs[KEY_RECENT_HOSTS] = Json.encodeToString(
                ListSerializer(RecentHost.serializer()), current.filterNot { it.ip == ip && it.port == port })
        }
    }
    suspend fun saveDeadZone(v: Float)       { context.dataStore.edit { it[KEY_DEAD_ZONE]     = v } }
    suspend fun saveSensitivity(v: Float)    { context.dataStore.edit { it[KEY_SENSITIVITY]   = v } }
    suspend fun saveDeviceName(n: String)    { context.dataStore.edit { it[KEY_DEVICE_NAME]   = n } }
    suspend fun saveVibration(v: Boolean)    { context.dataStore.edit { it[KEY_VIBRATION]     = v } }
    suspend fun saveInputRateHz(v: Int)      { context.dataStore.edit { it[KEY_INPUT_RATE_HZ] = v } }
    suspend fun saveTriggerMode(v: String)   { context.dataStore.edit { it[KEY_TRIGGER_MODE]  = v } }
    suspend fun saveKeepScreenOn(v: Boolean) { context.dataStore.edit { it[KEY_KEEP_SCREEN_ON]= v } }
    suspend fun saveShowLatency(v: Boolean)  { context.dataStore.edit { it[KEY_SHOW_LATENCY]  = v } }
    suspend fun saveSwapSticks(v: Boolean)   { context.dataStore.edit { it[KEY_SWAP_STICKS]   = v } }
    suspend fun saveInvertLeftY(v: Boolean)  { context.dataStore.edit { it[KEY_INVERT_LEFT_Y] = v } }
    suspend fun saveInvertRightY(v: Boolean) { context.dataStore.edit { it[KEY_INVERT_RIGHT_Y]= v } }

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