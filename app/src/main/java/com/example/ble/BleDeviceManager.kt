package com.example.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import android.util.Log
import com.example.ble.protocol.BleProtocolConfig
import com.example.ble.protocol.BleProtocolParser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

/**
 * Production Android Bluetooth Low Energy manager for ESP32-MONITOR.
 *
 * Responsibilities:
 * - Adapter & permission state tracking
 * - BLE scanning with ESP32-MONITOR identification (name + Service UUID)
 * - Serialized GATT operations with explicit timeouts
 * - Exact post-connection sequence: Discover -> Locate RX/TX -> Enable TX notifications ->
 *   Write CCCD -> Wait for descriptor write -> Send STATUS -> Sync
 * - Bounded auto-reconnection while app is active
 */
@SuppressLint("MissingPermission")
class BleDeviceManager(
    context: Context
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val bluetoothManager =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val hasBleFeature: Boolean =
        appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) &&
            bluetoothAdapter != null

    private val _state = MutableStateFlow(
        BleManagerState(
            isBleSupported = hasBleFeature,
            isBluetoothEnabled = bluetoothAdapter?.isEnabled == true,
            hasPermissions = BlePermissionHelper.hasAllPermissions(appContext)
        )
    )
    val state: StateFlow<BleManagerState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<BleEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<BleEvent> = _events.asSharedFlow()

    private val discoveredMap = ConcurrentHashMap<String, DiscoveredBleDevice>()

    private val gattOpMutex = Mutex()
    private var activeGatt: BluetoothGatt? = null
    private var rxCharacteristic: BluetoothGattCharacteristic? = null
    private var txCharacteristic: BluetoothGattCharacteristic? = null

    private var pendingConnectDeferred: CompletableDeferred<Int>? = null
    private var pendingServicesDeferred: CompletableDeferred<Int>? = null
    private var pendingDescriptorWriteDeferred: CompletableDeferred<Int>? = null
    private var pendingCharWriteDeferred: CompletableDeferred<Int>? = null

    private var scanTimeoutJob: Job? = null
    private var connectJob: Job? = null
    private var reconnectJob: Job? = null

    @Volatile
    private var userInitiatedDisconnect: Boolean = false

    @Volatile
    private var isAppActive: Boolean = true

    @Volatile
    private var activeScanner: BluetoothLeScanner? = null

    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                val btState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                val enabled = btState == BluetoothAdapter.STATE_ON
                _state.update { it.copy(isBluetoothEnabled = enabled) }
                if (!enabled) {
                    stopScan()
                    val wasConnected = _state.value.connectionState == BleConnectionState.CONNECTED ||
                        _state.value.connectionState.isBusyTransition
                    val lastDev = _state.value.connectedDevice ?: _state.value.lastKnownDevice
                    cleanupGattResources()
                    _state.update {
                        it.copy(
                            connectionState = BleConnectionState.DISCONNECTED,
                            connectedDevice = null,
                            lastErrorMessage = "Bluetooth was turned off."
                        )
                    }
                    if (wasConnected && lastDev != null) {
                        _events.tryEmit(BleEvent.UnexpectedDisconnect(lastDev.name, lastDev.address))
                    }
                } else {
                    _state.update { it.copy(lastErrorMessage = null) }
                    // If Bluetooth came back on and we have a previously connected device, attempt bounded reconnect
                    val lastKnown = _state.value.lastKnownDevice
                    if (isAppActive && !userInitiatedDisconnect && lastKnown != null &&
                        _state.value.connectionState == BleConnectionState.DISCONNECTED
                    ) {
                        scheduleBoundedReconnect(lastKnown)
                    }
                }
            }
        }
    }

    init {
        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(bluetoothStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            appContext.registerReceiver(bluetoothStateReceiver, filter)
        }
    }

    fun setLastKnownDevice(summary: BleDeviceSummary?) {
        _state.update { current ->
            if (current.lastKnownDevice == null && summary != null) {
                current.copy(lastKnownDevice = summary)
            } else {
                current
            }
        }
    }

    fun refreshEnvironmentState() {
        val permsGranted = BlePermissionHelper.hasAllPermissions(appContext)
        val btEnabled = bluetoothAdapter?.isEnabled == true
        _state.update {
            it.copy(
                isBleSupported = hasBleFeature,
                hasPermissions = permsGranted,
                isBluetoothEnabled = btEnabled
            )
        }
    }

    fun setAppForeground(foreground: Boolean) {
        isAppActive = foreground
        if (!foreground) {
            stopScan()
            reconnectJob?.cancel()
        }
    }

    fun clearError() {
        _state.update { it.copy(lastErrorMessage = null) }
    }

    fun startScan() {
        refreshEnvironmentState()
        val current = _state.value
        if (!current.isBleSupported) {
            _state.update { it.copy(lastErrorMessage = "Bluetooth Low Energy is not supported on this device.") }
            return
        }
        if (!current.hasPermissions) {
            _state.update { it.copy(lastErrorMessage = "Bluetooth permissions are required before scanning.") }
            return
        }
        if (!current.isBluetoothEnabled) {
            _state.update { it.copy(lastErrorMessage = "Bluetooth is disabled. Enable Bluetooth to scan.") }
            return
        }
        if (current.isScanning) return

        val scanner = bluetoothAdapter?.bluetoothLeScanner
        if (scanner == null) {
            _state.update { it.copy(lastErrorMessage = "BLE scanner is unavailable.") }
            return
        }

        discoveredMap.clear()
        _state.update {
            it.copy(
                isScanning = true,
                discoveredDevices = emptyList(),
                lastErrorMessage = null
            )
        }

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        try {
            activeScanner = scanner
            scanner.startScan(null, settings, scanCallback)
            scanTimeoutJob?.cancel()
            scanTimeoutJob = scope.launch {
                delay(BleProtocolConfig.SCAN_TIMEOUT_MS)
                stopScan()
            }
        } catch (se: SecurityException) {
            Log.e(TAG, "SecurityException starting BLE scan", se)
            _state.update {
                it.copy(
                    isScanning = false,
                    hasPermissions = false,
                    lastErrorMessage = "Bluetooth scan permission denied."
                )
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to start BLE scan", t)
            _state.update {
                it.copy(
                    isScanning = false,
                    lastErrorMessage = "Failed to start BLE scan: ${t.message ?: "Unknown error"}"
                )
            }
        }
    }

    fun stopScan() {
        scanTimeoutJob?.cancel()
        scanTimeoutJob = null
        if (!_state.value.isScanning) return
        try {
            if (BlePermissionHelper.hasAllPermissions(appContext)) {
                activeScanner?.stopScan(scanCallback)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Error stopping BLE scan", t)
        } finally {
            _state.update { it.copy(isScanning = false) }
        }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            handleScanResult(result)
        }

        override fun onBatchScanResults(results: MutableList<ScanResult>) {
            results.forEach(::handleScanResult)
        }

        override fun onScanFailed(errorCode: Int) {
            _state.update {
                it.copy(
                    isScanning = false,
                    lastErrorMessage = "BLE scan failed (code $errorCode)."
                )
            }
        }
    }

    private fun handleScanResult(result: ScanResult) {
        val device = result.device ?: return
        val address = device.address ?: return
        val recordName = result.scanRecord?.deviceName
        val deviceName = try {
            recordName ?: device.name
        } catch (_: SecurityException) {
            recordName
        }

        val serviceUuids = result.scanRecord?.serviceUuids.orEmpty()
        val hasTargetUuid = serviceUuids.any { it == ParcelUuid(BleProtocolConfig.SERVICE_UUID) }
        val matchesTargetName = deviceName?.equals(BleProtocolConfig.TARGET_DEVICE_NAME, ignoreCase = true) == true
        val isTarget = matchesTargetName || hasTargetUuid

        val entry = DiscoveredBleDevice(
            name = deviceName,
            address = address,
            rssi = result.rssi,
            isTargetEsp32Monitor = isTarget,
            advertisesTargetService = hasTargetUuid,
            lastSeenMillis = System.currentTimeMillis()
        )
        discoveredMap[address] = entry

        val sorted = discoveredMap.values.sortedWith(
            compareByDescending<DiscoveredBleDevice> { it.isTargetEsp32Monitor }
                .thenByDescending { it.name != null }
                .thenByDescending { it.rssi }
        )
        _state.update { it.copy(discoveredDevices = sorted) }
    }

    fun connect(address: String, displayName: String? = null) {
        refreshEnvironmentState()
        val current = _state.value
        if (!current.isBleSupported) {
            _state.update { it.copy(lastErrorMessage = "Bluetooth Low Energy is not supported on this device.") }
            return
        }
        if (!current.hasPermissions) {
            _state.update { it.copy(lastErrorMessage = "Bluetooth permissions are required to connect.") }
            return
        }
        if (!current.isBluetoothEnabled) {
            _state.update { it.copy(lastErrorMessage = "Enable Bluetooth before connecting.") }
            return
        }

        val adapter = bluetoothAdapter ?: return
        val remoteDevice = try {
            adapter.getRemoteDevice(address)
        } catch (iae: IllegalArgumentException) {
            _state.update { it.copy(lastErrorMessage = "Invalid Bluetooth address: $address") }
            return
        }

        userInitiatedDisconnect = false
        reconnectJob?.cancel()
        connectJob?.cancel()
        stopScan()

        val resolvedName = displayName?.takeIf { it.isNotBlank() }
            ?: try {
                remoteDevice.name
            } catch (_: SecurityException) {
                null
            }
            ?: BleProtocolConfig.TARGET_DEVICE_NAME

        val summary = BleDeviceSummary(name = resolvedName, address = address)
        connectJob = scope.launch {
            performConnectSequence(remoteDevice, summary, isReconnectAttempt = false)
        }
    }

    fun reconnectLastDevice() {
        val target = _state.value.connectedDevice ?: _state.value.lastKnownDevice
        if (target == null) {
            _state.update { it.copy(lastErrorMessage = "No previously connected device to reconnect.") }
            return
        }
        connect(target.address, target.name)
    }

    fun disconnect() {
        userInitiatedDisconnect = true
        reconnectJob?.cancel()
        connectJob?.cancel()
        cleanupGattResources()
        _state.update {
            it.copy(
                connectionState = BleConnectionState.DISCONNECTED,
                connectedDevice = null,
                reconnectAttempt = 0,
                lastErrorMessage = null
            )
        }
    }

    private suspend fun performConnectSequence(
        device: BluetoothDevice,
        summary: BleDeviceSummary,
        isReconnectAttempt: Boolean
    ) {
        cleanupGattResources()

        _state.update {
            it.copy(
                connectionState = if (isReconnectAttempt) BleConnectionState.RECONNECTING else BleConnectionState.CONNECTING,
                connectedDevice = summary,
                lastKnownDevice = summary,
                lastErrorMessage = null
            )
        }

        try {
            val connectDeferred = CompletableDeferred<Int>()
            pendingConnectDeferred = connectDeferred

            val gatt = device.connectGatt(
                appContext,
                false,
                gattCallback,
                BluetoothDevice.TRANSPORT_LE
            )
            if (gatt == null) {
                failConnection("Could not initialize GATT client.")
                return
            }
            activeGatt = gatt

            val connectStatus = withTimeout(BleProtocolConfig.CONNECT_TIMEOUT_MS) {
                connectDeferred.await()
            }
            if (connectStatus != BluetoothGatt.GATT_SUCCESS) {
                failConnection("GATT connection failed (status $connectStatus).")
                return
            }

            // Strictly serialized post-connection protocol sequence
            gattOpMutex.withLock {
                // Step 1: Discover GATT services
                _state.update { it.copy(connectionState = BleConnectionState.DISCOVERING_SERVICES) }
                val servicesDeferred = CompletableDeferred<Int>()
                pendingServicesDeferred = servicesDeferred
                if (!gatt.discoverServices()) {
                    failConnection("Failed to start GATT service discovery.")
                    return@withLock
                }
                val discStatus = withTimeout(BleProtocolConfig.GATT_OPERATION_TIMEOUT_MS) {
                    servicesDeferred.await()
                }
                if (discStatus != BluetoothGatt.GATT_SUCCESS) {
                    failConnection("GATT service discovery failed (status $discStatus).")
                    return@withLock
                }

                // Step 2: Locate Service, RX, and TX characteristics
                val service = gatt.getService(BleProtocolConfig.SERVICE_UUID)
                if (service == null) {
                    failConnection("Required ESP32-MONITOR service (${BleProtocolConfig.SERVICE_UUID}) not found.")
                    return@withLock
                }
                val rxChar = service.getCharacteristic(BleProtocolConfig.RX_CHARACTERISTIC_UUID)
                val txChar = service.getCharacteristic(BleProtocolConfig.TX_CHARACTERISTIC_UUID)
                if (rxChar == null || txChar == null) {
                    failConnection("Required RX/TX characteristics not found on device.")
                    return@withLock
                }
                rxCharacteristic = rxChar
                txCharacteristic = txChar

                // Step 3 & 4: Enable TX notifications & locate CCCD
                _state.update { it.copy(connectionState = BleConnectionState.ENABLING_NOTIFICATIONS) }
                if (!gatt.setCharacteristicNotification(txChar, true)) {
                    failConnection("Failed to enable local TX notifications.")
                    return@withLock
                }
                val cccd = txChar.getDescriptor(BleProtocolConfig.CCCD_UUID)
                if (cccd == null) {
                    failConnection("TX notification CCCD descriptor (${BleProtocolConfig.CCCD_UUID}) not found.")
                    return@withLock
                }

                // Step 5: Write CCCD and wait for onDescriptorWrite success
                val descDeferred = CompletableDeferred<Int>()
                pendingDescriptorWriteDeferred = descDeferred
                val descStarted = writeDescriptorCompat(
                    gatt = gatt,
                    descriptor = cccd,
                    value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                )
                if (!descStarted) {
                    failConnection("Failed to initiate CCCD notification subscription.")
                    return@withLock
                }
                val descStatus = withTimeout(BleProtocolConfig.GATT_OPERATION_TIMEOUT_MS) {
                    descDeferred.await()
                }
                if (descStatus != BluetoothGatt.GATT_SUCCESS) {
                    failConnection("CCCD descriptor write failed (status $descStatus).")
                    return@withLock
                }

                // Step 6: Send STATUS to synchronize state (never send START automatically)
                _state.update { it.copy(connectionState = BleConnectionState.SYNCHRONIZING) }
                val statusOk = writeCommandLocked(gatt, rxChar, BleProtocolConfig.CMD_STATUS)
                if (!statusOk) {
                    failConnection("Failed to transmit initial STATUS synchronization command.")
                    return@withLock
                }

                // Step 7: Mark connected and synchronized; incoming TX notifications populate measurement state
                _state.update {
                    it.copy(
                        connectionState = BleConnectionState.CONNECTED,
                        connectedDevice = summary,
                        lastKnownDevice = summary,
                        reconnectAttempt = 0,
                        lastErrorMessage = null
                    )
                }
            }
        } catch (se: SecurityException) {
            Log.e(TAG, "Missing BLE permission during connect", se)
            failConnection("Bluetooth permission denied during connection.")
        } catch (t: Throwable) {
            Log.e(TAG, "Connection sequence error", t)
            failConnection("Connection timed out or failed: ${t.message ?: "Unknown error"}")
        }
    }

    suspend fun sendStartCommand(): Boolean = sendCommand(BleProtocolConfig.CMD_START)

    suspend fun sendStatusCommand(): Boolean = sendCommand(BleProtocolConfig.CMD_STATUS)

    private suspend fun sendCommand(command: String): Boolean {
        if (_state.value.connectionState != BleConnectionState.CONNECTED) {
            _events.tryEmit(BleEvent.CommandWriteFailed(command, "Device is not connected."))
            return false
        }
        val gatt = activeGatt
        val rx = rxCharacteristic
        if (gatt == null || rx == null) {
            _events.tryEmit(BleEvent.CommandWriteFailed(command, "GATT RX characteristic unavailable."))
            return false
        }

        return try {
            gattOpMutex.withLock {
                if (_state.value.connectionState != BleConnectionState.CONNECTED) {
                    _events.tryEmit(BleEvent.CommandWriteFailed(command, "Connection lost before write."))
                    return@withLock false
                }
                val ok = writeCommandLocked(gatt, rx, command)
                if (!ok) {
                    _events.tryEmit(BleEvent.CommandWriteFailed(command, "GATT write failed or timed out."))
                }
                ok
            }
        } catch (t: Throwable) {
            _events.tryEmit(
                BleEvent.CommandWriteFailed(
                    command = command,
                    reason = t.message ?: "Command write failed."
                )
            )
            false
        }
    }

    private suspend fun writeCommandLocked(
        gatt: BluetoothGatt,
        rxChar: BluetoothGattCharacteristic,
        command: String
    ): Boolean {
        val payload = command.toByteArray(StandardCharsets.UTF_8)
        val deferred = CompletableDeferred<Int>()
        pendingCharWriteDeferred = deferred

        val initiated = writeCharacteristicWithResponseCompat(gatt, rxChar, payload)
        if (!initiated) {
            pendingCharWriteDeferred = null
            return false
        }
        val status = withTimeout(BleProtocolConfig.GATT_OPERATION_TIMEOUT_MS) {
            deferred.await()
        }
        return status == BluetoothGatt.GATT_SUCCESS
    }

    @Suppress("DEPRECATION")
    private fun writeCharacteristicWithResponseCompat(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray
    ): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeCharacteristic(
                characteristic,
                value,
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            ) == BluetoothGatt.GATT_SUCCESS
        } else {
            characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            characteristic.value = value
            gatt.writeCharacteristic(characteristic)
        }
    }

    @Suppress("DEPRECATION")
    private fun writeDescriptorCompat(
        gatt: BluetoothGatt,
        descriptor: BluetoothGattDescriptor,
        value: ByteArray
    ): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(descriptor, value) == BluetoothGatt.GATT_SUCCESS
        } else {
            descriptor.value = value
            gatt.writeDescriptor(descriptor)
        }
    }

    private fun failConnection(reason: String) {
        cleanupGattResources()
        _state.update {
            it.copy(
                connectionState = BleConnectionState.DISCONNECTED,
                connectedDevice = null,
                lastErrorMessage = reason
            )
        }
    }

    private fun scheduleBoundedReconnect(target: BleDeviceSummary) {
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            for (attempt in 1..BleProtocolConfig.MAX_AUTO_RECONNECT_ATTEMPTS) {
                if (userInitiatedDisconnect || !isAppActive) return@launch
                if (!_state.value.isBluetoothEnabled || !_state.value.hasPermissions) return@launch

                _state.update {
                    it.copy(
                        connectionState = BleConnectionState.RECONNECTING,
                        reconnectAttempt = attempt,
                        lastErrorMessage = null
                    )
                }

                val backoffMs = 2_000L * (1L shl (attempt - 1))
                delay(backoffMs)

                if (userInitiatedDisconnect || !isAppActive) return@launch
                if (!_state.value.isBluetoothEnabled || !_state.value.hasPermissions) return@launch

                val device = try {
                    bluetoothAdapter?.getRemoteDevice(target.address)
                } catch (_: Throwable) {
                    null
                } ?: break

                performConnectSequence(device, target, isReconnectAttempt = true)
                if (_state.value.connectionState == BleConnectionState.CONNECTED) {
                    return@launch
                }
            }

            if (_state.value.connectionState != BleConnectionState.CONNECTED) {
                _state.update {
                    it.copy(
                        connectionState = BleConnectionState.DISCONNECTED,
                        connectedDevice = null,
                        reconnectAttempt = 0,
                        lastErrorMessage = "Unable to reconnect to ${target.name} after ${BleProtocolConfig.MAX_AUTO_RECONNECT_ATTEMPTS} attempts."
                    )
                }
            }
        }
    }

    private fun cleanupGattResources() {
        pendingConnectDeferred?.cancel()
        pendingServicesDeferred?.cancel()
        pendingDescriptorWriteDeferred?.cancel()
        pendingCharWriteDeferred?.cancel()
        pendingConnectDeferred = null
        pendingServicesDeferred = null
        pendingDescriptorWriteDeferred = null
        pendingCharWriteDeferred = null

        val gatt = activeGatt
        activeGatt = null
        rxCharacteristic = null
        txCharacteristic = null
        if (gatt != null) {
            try {
                gatt.disconnect()
            } catch (_: Throwable) {
            }
            try {
                gatt.close()
            } catch (_: Throwable) {
            }
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (gatt !== activeGatt) {
                try {
                    gatt.close()
                } catch (_: Throwable) {
                }
                return
            }

            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                pendingConnectDeferred?.complete(BluetoothGatt.GATT_SUCCESS)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                val pendingConn = pendingConnectDeferred
                if (pendingConn != null && !pendingConn.isCompleted) {
                    pendingConn.complete(if (status == BluetoothGatt.GATT_SUCCESS) -1 else status)
                    return
                }

                // Unexpected disconnection after or during setup
                val dev = _state.value.connectedDevice ?: _state.value.lastKnownDevice
                cleanupGattResources()

                if (userInitiatedDisconnect) {
                    _state.update {
                        it.copy(
                            connectionState = BleConnectionState.DISCONNECTED,
                            connectedDevice = null,
                            reconnectAttempt = 0
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            connectionState = BleConnectionState.DISCONNECTED,
                            connectedDevice = null,
                            lastErrorMessage = "Bluetooth connection lost (status $status)."
                        )
                    }
                    if (dev != null) {
                        _events.tryEmit(BleEvent.UnexpectedDisconnect(dev.name, dev.address))
                        if (isAppActive && _state.value.isBluetoothEnabled && _state.value.hasPermissions) {
                            scheduleBoundedReconnect(dev)
                        }
                    }
                }
            } else if (status != BluetoothGatt.GATT_SUCCESS) {
                pendingConnectDeferred?.complete(status)
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (gatt === activeGatt) {
                pendingServicesDeferred?.complete(status)
            }
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            if (gatt === activeGatt && descriptor.uuid == BleProtocolConfig.CCCD_UUID) {
                pendingDescriptorWriteDeferred?.complete(status)
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (gatt === activeGatt && characteristic.uuid == BleProtocolConfig.RX_CHARACTERISTIC_UUID) {
                pendingCharWriteDeferred?.complete(status)
            }
        }

        // Legacy API < 33 callback
        @Deprecated("Deprecated in API 33")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                handleIncomingCharacteristicBytes(gatt, characteristic, characteristic.value ?: ByteArray(0))
            }
        }

        // API 33+ callback
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleIncomingCharacteristicBytes(gatt, characteristic, value)
        }
    }

    private fun handleIncomingCharacteristicBytes(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        bytes: ByteArray
    ) {
        if (gatt !== activeGatt || characteristic.uuid != BleProtocolConfig.TX_CHARACTERISTIC_UUID) {
            return
        }
        val parsed = BleProtocolParser.parse(bytes)
        val devSummary = _state.value.connectedDevice
        val deviceName = devSummary?.name ?: BleProtocolConfig.TARGET_DEVICE_NAME
        val deviceAddress = devSummary?.address ?: gatt.device.address ?: ""
        _events.tryEmit(
            BleEvent.IncomingProtocolMessage(
                message = parsed,
                deviceName = deviceName,
                deviceAddress = deviceAddress,
                receivedAtMillis = System.currentTimeMillis()
            )
        )
    }

    fun release() {
        stopScan()
        reconnectJob?.cancel()
        connectJob?.cancel()
        cleanupGattResources()
        try {
            appContext.unregisterReceiver(bluetoothStateReceiver)
        } catch (_: Throwable) {
        }
    }

    companion object {
        private const val TAG = "BleDeviceManager"
    }
}
