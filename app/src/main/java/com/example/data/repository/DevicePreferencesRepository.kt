package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ble.BleDeviceSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.espMonitorDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "esp_monitor_prefs"
)

class DevicePreferencesRepository(
    private val context: Context
) {
    private object Keys {
        val LAST_DEVICE_ADDRESS = stringPreferencesKey("last_device_address")
        val LAST_DEVICE_NAME = stringPreferencesKey("last_device_name")
    }

    val lastDevice: Flow<BleDeviceSummary?> = context.espMonitorDataStore.data.map { prefs ->
        val address = prefs[Keys.LAST_DEVICE_ADDRESS]
        val name = prefs[Keys.LAST_DEVICE_NAME]
        if (!address.isNullOrBlank()) {
            BleDeviceSummary(
                name = name?.takeIf { it.isNotBlank() } ?: "ESP32-MONITOR",
                address = address
            )
        } else {
            null
        }
    }

    suspend fun getLastDeviceOnce(): BleDeviceSummary? = lastDevice.first()

    suspend fun saveLastDevice(summary: BleDeviceSummary) {
        context.espMonitorDataStore.edit { prefs ->
            prefs[Keys.LAST_DEVICE_ADDRESS] = summary.address
            prefs[Keys.LAST_DEVICE_NAME] = summary.name
        }
    }

    suspend fun clearLastDevice() {
        context.espMonitorDataStore.edit { prefs ->
            prefs.remove(Keys.LAST_DEVICE_ADDRESS)
            prefs.remove(Keys.LAST_DEVICE_NAME)
        }
    }
}
