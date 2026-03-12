package com.mdm.agent.utils

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.mdm.agent.models.DeviceStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mdm_agent_prefs")

/**
 * Gerencia as preferências persistentes do agente MDM.
 * Armazena estado de enrollment, token, configurações.
 */
class PreferencesManager(private val context: Context) {

    companion object {
        val IS_ENROLLED = booleanPreferencesKey("is_enrolled")
        val DEVICE_UID = stringPreferencesKey("device_uid")
        val DEVICE_ID = intPreferencesKey("device_id")
        val AUTH_TOKEN = stringPreferencesKey("auth_token")
        val SERVER_URL = stringPreferencesKey("server_url")
        val IS_DEVICE_ADMIN = booleanPreferencesKey("is_device_admin")
        val IS_LOCATION_ENABLED = booleanPreferencesKey("is_location_enabled")
        val LAST_CHECK_IN = longPreferencesKey("last_check_in")
        val ENROLLED_AT = longPreferencesKey("enrolled_at")
        val CHECK_IN_INTERVAL = intPreferencesKey("check_in_interval_minutes")
    }

    val deviceStatus: Flow<DeviceStatus> = context.dataStore.data.map { prefs ->
        DeviceStatus(
            isEnrolled = prefs[IS_ENROLLED] ?: false,
            deviceUid = prefs[DEVICE_UID] ?: "",
            deviceId = prefs[DEVICE_ID] ?: 0,
            token = prefs[AUTH_TOKEN] ?: "",
            serverUrl = prefs[SERVER_URL] ?: "",
            isDeviceAdmin = prefs[IS_DEVICE_ADMIN] ?: false,
            isLocationEnabled = prefs[IS_LOCATION_ENABLED] ?: false,
            lastCheckIn = prefs[LAST_CHECK_IN] ?: 0,
            enrolledAt = prefs[ENROLLED_AT] ?: 0,
        )
    }

    suspend fun saveEnrollment(
        deviceUid: String,
        deviceId: Int,
        token: String,
        serverUrl: String,
    ) {
        context.dataStore.edit { prefs ->
            prefs[IS_ENROLLED] = true
            prefs[DEVICE_UID] = deviceUid
            prefs[DEVICE_ID] = deviceId
            prefs[AUTH_TOKEN] = token
            prefs[SERVER_URL] = serverUrl
            prefs[ENROLLED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun updateLastCheckIn() {
        context.dataStore.edit { prefs ->
            prefs[LAST_CHECK_IN] = System.currentTimeMillis()
        }
    }

    suspend fun setDeviceAdmin(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[IS_DEVICE_ADMIN] = enabled
        }
    }

    suspend fun setLocationEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[IS_LOCATION_ENABLED] = enabled
        }
    }

    suspend fun getToken(): String {
        var token = ""
        context.dataStore.data.collect { prefs ->
            token = prefs[AUTH_TOKEN] ?: ""
        }
        return token
    }

    suspend fun clearAll() {
        context.dataStore.edit { it.clear() }
    }
}
