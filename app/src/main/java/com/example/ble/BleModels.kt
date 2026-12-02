package com.example.ble

import com.example.ble.protocol.EspMessage

data class DiscoveredBleDevice(
    val name: String?,
    val address: String,
    val rssi: Int,
    val isTargetEsp32Monitor: Boolean,
    val advertisesTargetService: Boolean,
    val lastSeenMillis: Long
) {
    val displayName: String
        get() = name?.takeIf { it.isNotBlank() } ?: "Unknown BLE Device"
}

enum class BleConnectionState {
    DISCONNECTED,
    CONNECTING,
    DISCOVERING_SERVICES,
    ENABLING_NOTIFICATIONS,
    SYNCHRONIZING,
    CONNECTED,
    RECONNECTING
}

val BleConnectionState.isBusyTransition: Boolean
    get() = this == BleConnectionState.CONNECTING ||
        this == BleConnectionState.DISCOVERING_SERVICES ||
        this == BleConnectionState.ENABLING_NOTIFICATIONS ||
        this == BleConnectionState.SYNCHRONIZING ||
        this == BleConnectionState.RECONNECTING

data class BleDeviceSummary(
    val name: String,
    val address: String,
    val rssi: Int? = null
)

data class BleManagerState(
    val isBleSupported: Boolean = true,
    val isBluetoothEnabled: Boolean = false,
    val hasPermissions: Boolean = false,
    val isScanning: Boolean = false,
    val connectionState: BleConnectionState = BleConnectionState.DISCONNECTED,
    val connectedDevice: BleDeviceSummary? = null,
    val lastKnownDevice: BleDeviceSummary? = null,
    val discoveredDevices: List<DiscoveredBleDevice> = emptyList(),
    val reconnectAttempt: Int = 0,
    val maxReconnectAttempts: Int = 3,
    val lastErrorMessage: String? = null
)

sealed interface BleEvent {
    data class IncomingProtocolMessage(
        val message: EspMessage,
        val deviceName: String,
        val deviceAddress: String,
        val receivedAtMillis: Long
    ) : BleEvent

    data class UnexpectedDisconnect(
        val deviceName: String,
        val deviceAddress: String
    ) : BleEvent

    data class CommandWriteFailed(
        val command: String,
        val reason: String
    ) : BleEvent
}
