package com.example.ble

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

data class BlePermissionInfo(
    val permission: String,
    val title: String,
    val rationale: String,
    val isGranted: Boolean
)

object BlePermissionHelper {

    fun requiredPermissions(): List<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            listOf(
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }
    }

    fun hasAllPermissions(context: Context): Boolean {
        return requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun getPermissionDetails(context: Context): List<BlePermissionInfo> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(
                BlePermissionInfo(
                    permission = Manifest.permission.BLUETOOTH_SCAN,
                    title = "Nearby Devices Scan (BLUETOOTH_SCAN)",
                    rationale = "Required on Android 12+ to discover ESP32-MONITOR BLE advertisements (configured with neverForLocation).",
                    isGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.BLUETOOTH_SCAN
                    ) == PackageManager.PERMISSION_GRANTED
                ),
                BlePermissionInfo(
                    permission = Manifest.permission.BLUETOOTH_CONNECT,
                    title = "Bluetooth Connect (BLUETOOTH_CONNECT)",
                    rationale = "Required on Android 12+ to establish a GATT connection and exchange measurement commands.",
                    isGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.BLUETOOTH_CONNECT
                    ) == PackageManager.PERMISSION_GRANTED
                )
            )
        } else {
            listOf(
                BlePermissionInfo(
                    permission = Manifest.permission.ACCESS_FINE_LOCATION,
                    title = "Location Access for BLE Scan (ACCESS_FINE_LOCATION)",
                    rationale = "Required by Android 8.0–11 to receive Bluetooth Low Energy scan results.",
                    isGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                )
            )
        }
    }
}
