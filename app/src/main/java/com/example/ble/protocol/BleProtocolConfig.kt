package com.example.ble.protocol

import java.util.UUID

/**
 * Exact Bluetooth Low Energy protocol constants for ESP32-MONITOR firmware.
 * Do not alter UUIDs, command strings, or payload size limits.
 */
object BleProtocolConfig {
    const val TARGET_DEVICE_NAME: String = "ESP32-MONITOR"

    val SERVICE_UUID: UUID = UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e")
    val RX_CHARACTERISTIC_UUID: UUID = UUID.fromString("6e400002-b5a3-f393-e0a9-e50e24dcca9e")
    val TX_CHARACTERISTIC_UUID: UUID = UUID.fromString("6e400003-b5a3-f393-e0a9-e50e24dcca9e")
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    const val CMD_START: String = "START"
    const val CMD_STATUS: String = "STATUS"

    const val MAX_MESSAGE_BYTES: Int = 20

    // Operation & reconnection timeouts
    const val SCAN_TIMEOUT_MS: Long = 15_000L
    const val CONNECT_TIMEOUT_MS: Long = 12_000L
    const val GATT_OPERATION_TIMEOUT_MS: Long = 6_000L
    const val MAX_AUTO_RECONNECT_ATTEMPTS: Int = 3
}
