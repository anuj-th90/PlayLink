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

@Singleton
class PreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        val KEY_DEVICE_NAME   = stringPreferencesKey("device_name")
        val KEY_LAST_IP       = stringPreferencesKey("last_ip")
        val KEY_LAST_PORT     = stringPreferencesKey("last_port")
        val KEY_DEAD_ZONE     = floatPreferencesKey("dead_zone")
        val KEY_SENSITIVITY   = floatPreferencesKey("sensitivity")
    }

    val deviceName: Flow<String> = context.dataStore.data
        .map { it[KEY_DEVICE_NAME] ?: android.os.Build.MODEL }

    val lastIp: Flow<String> = context.dataStore.data
        .map { it[KEY_LAST_IP] ?: "" }

    val lastPort: Flow<String> = context.dataStore.data
        .map { it[KEY_LAST_PORT] ?: "55556" }

    val deadZone: Flow<Float> = context.dataStore.data
        .map { it[KEY_DEAD_ZONE] ?: 0.08f }

    val sensitivity: Flow<Float> = context.dataStore.data
        .map { it[KEY_SENSITIVITY] ?: 1.0f }

    suspend fun saveLastHost(ip: String, port: Int) {
        context.dataStore.edit {
            it[KEY_LAST_IP] = ip
            it[KEY_LAST_PORT] = port.toString()
        }
    }

    suspend fun saveDeadZone(value: Float) {
        context.dataStore.edit { it[KEY_DEAD_ZONE] = value }
    }

    suspend fun saveSensitivity(value: Float) {
        context.dataStore.edit { it[KEY_SENSITIVITY] = value }
    }

    suspend fun saveDeviceName(name: String) {
        context.dataStore.edit { it[KEY_DEVICE_NAME] = name }
    }
}
