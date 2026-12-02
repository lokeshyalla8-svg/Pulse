package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ble.BleConnectionState
import com.example.ble.BleDeviceManager
import com.example.ble.BleEvent
import com.example.ble.BleManagerState
import com.example.ble.isBusyTransition
import com.example.ble.protocol.MeasurementEngineState
import com.example.ble.protocol.MeasurementStateMachine
import com.example.ble.protocol.MeasurementStatus
import com.example.data.local.MeasurementEntity
import com.example.data.repository.DevicePreferencesRepository
import com.example.data.repository.MeasurementRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MonitorViewModel(
    private val bleManager: BleDeviceManager,
    private val measurementRepository: MeasurementRepository,
    private val devicePreferencesRepository: DevicePreferencesRepository
) : ViewModel() {

    private val _pinDigits = MutableStateFlow("")
    val pinDigits: StateFlow<String> = _pinDigits.asStateFlow()

    private val _pinError = MutableStateFlow<String?>(null)
    val pinError: StateFlow<String?> = _pinError.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    val bleState: StateFlow<BleManagerState> = bleManager.state

    private val _measurementState = MutableStateFlow(MeasurementEngineState())
    val measurementState: StateFlow<MeasurementEngineState> = _measurementState.asStateFlow()

    val history: StateFlow<List<MeasurementEntity>> = measurementRepository.measurements
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    private val _transientNotice = MutableStateFlow<String?>(null)
    val transientNotice: StateFlow<String?> = _transientNotice.asStateFlow()

    private var startConfirmationTimeoutJob: Job? = null
    private var statusConfirmationTimeoutJob: Job? = null

    init {
        viewModelScope.launch {
            val savedDevice = devicePreferencesRepository.getLastDeviceOnce()
            if (savedDevice != null) {
                bleManager.setLastKnownDevice(savedDevice)
            }
            val latestStored = measurementRepository.getLatestRecorded()
            if (latestStored != null) {
                val sig = "${latestStored.deviceAddress}|${if (latestStored.isDemo) "DEMO" else "REAL"}|${latestStored.rawNumericText}"
                _measurementState.update { it.copy(lastRecordedSignature = sig) }
            }
        }

        // Observe BLE connection state transitions
        viewModelScope.launch {
            bleManager.state
                .map { it.connectionState to it.connectedDevice }
                .distinctUntilChanged()
                .collect { (connState, device) ->
                    when (connState) {
                        BleConnectionState.CONNECTING,
                        BleConnectionState.RECONNECTING,
                        BleConnectionState.SYNCHRONIZING -> {
                            _measurementState.update { MeasurementStateMachine.onConnecting(it) }
                        }

                        BleConnectionState.CONNECTED -> {
                            if (device != null) {
                                devicePreferencesRepository.saveLastDevice(device)
                            }
                        }

                        BleConnectionState.DISCONNECTED -> {
                            startConfirmationTimeoutJob?.cancel()
                            statusConfirmationTimeoutJob?.cancel()
                            _measurementState.update { MeasurementStateMachine.onDisconnected(it) }
                        }

                        else -> Unit
                    }
                }
        }

        // Observe BLE incoming protocol events & failures
        viewModelScope.launch {
            bleManager.events.collect { event ->
                when (event) {
                    is BleEvent.IncomingProtocolMessage -> {
                        startConfirmationTimeoutJob?.cancel()
                        statusConfirmationTimeoutJob?.cancel()

                        var recordCandidate: com.example.ble.protocol.ConfirmedMeasurement? = null
                        _measurementState.update { current ->
                            val outcome = MeasurementStateMachine.onIncomingMessage(
                                current = current,
                                message = event.message,
                                nowMillis = event.receivedAtMillis,
                                deviceName = event.deviceName,
                                deviceAddress = event.deviceAddress
                            )
                            recordCandidate = outcome.recordToHistory
                            outcome.nextState
                        }
                        recordCandidate?.let { confirmed ->
                            measurementRepository.recordConfirmedMeasurement(confirmed)
                        }
                    }

                    is BleEvent.UnexpectedDisconnect -> {
                        startConfirmationTimeoutJob?.cancel()
                        statusConfirmationTimeoutJob?.cancel()
                        _measurementState.update { MeasurementStateMachine.onDisconnected(it) }
                    }

                    is BleEvent.CommandWriteFailed -> {
                        if (event.command == "START") {
                            startConfirmationTimeoutJob?.cancel()
                            _measurementState.update { MeasurementStateMachine.onStartCommandFailed(it) }
                        } else if (event.command == "STATUS") {
                            statusConfirmationTimeoutJob?.cancel()
                            _measurementState.update { MeasurementStateMachine.onStatusCommandFailed(it) }
                        }
                        _transientNotice.value = event.reason
                    }
                }
            }
        }
    }

    // --- PIN Lock Actions ---

    fun onPinDigit(digit: Char) {
        if (!digit.isDigit()) return
        _pinError.value = null
        _pinDigits.update { current ->
            if (current.length < 4) current + digit else current
        }
    }

    fun onPinBackspace() {
        _pinError.value = null
        _pinDigits.update { current ->
            if (current.isNotEmpty()) current.dropLast(1) else current
        }
    }

    fun onPinClear() {
        _pinError.value = null
        _pinDigits.value = ""
    }

    fun onUnlockClicked() {
        val entered = _pinDigits.value
        if (entered.length != PinValidator.PIN_LENGTH) return
        if (PinValidator.isValidPin(entered)) {
            _isUnlocked.value = true
            _pinDigits.value = ""
            _pinError.value = null
        } else {
            _pinError.value = "Incorrect PIN. Access denied."
            _pinDigits.value = ""
        }
    }

    fun lockApplication() {
        _pinDigits.value = ""
        _pinError.value = null
        _isUnlocked.value = false
    }

    companion object {
        const val REQUIRED_PIN = PinValidator.REQUIRED_PIN
    }

    // --- BLE Actions ---

    fun refreshBleEnvironment() {
        bleManager.refreshEnvironmentState()
    }

    fun setAppForeground(foreground: Boolean) {
        bleManager.setAppForeground(foreground)
    }

    fun startScan() {
        bleManager.startScan()
    }

    fun stopScan() {
        bleManager.stopScan()
    }

    fun connectDevice(address: String, name: String?) {
        if (bleState.value.connectionState.isBusyTransition) return
        bleManager.connect(address, name)
    }

    fun reconnectDevice() {
        if (bleState.value.connectionState.isBusyTransition) return
        bleManager.reconnectLastDevice()
    }

    fun disconnectDevice() {
        bleManager.disconnect()
    }

    fun clearBleError() {
        bleManager.clearError()
    }

    // --- Measurement Commands ---

    fun startMeasurement() {
        val ble = bleState.value
        val meas = _measurementState.value
        if (ble.connectionState != BleConnectionState.CONNECTED) {
            _transientNotice.value = "Connect to ESP32-MONITOR before starting a measurement."
            return
        }
        // Prevent duplicate Start Measurement requests
        if (meas.awaitingStartConfirmation || meas.status == MeasurementStatus.RUNNING) {
            return
        }

        _measurementState.update { MeasurementStateMachine.onStartCommandRequested(it) }
        startConfirmationTimeoutJob?.cancel()
        startConfirmationTimeoutJob = viewModelScope.launch {
            val sent = bleManager.sendStartCommand()
            if (!sent) {
                _measurementState.update { MeasurementStateMachine.onStartCommandFailed(it) }
                return@launch
            }
            // Wait for ESP32 confirmation notification (RUNNING / RESULT / ERROR)
            delay(5_000L)
            if (_measurementState.value.awaitingStartConfirmation) {
                _measurementState.update { MeasurementStateMachine.onStartCommandFailed(it) }
                _transientNotice.value = "No confirmation received from ESP32 after START. Tap Refresh Status."
            }
        }
    }

    fun refreshStatus() {
        val ble = bleState.value
        if (ble.connectionState != BleConnectionState.CONNECTED) {
            _transientNotice.value = "Connect to ESP32-MONITOR to refresh status."
            return
        }
        if (_measurementState.value.awaitingStatusConfirmation) return

        _measurementState.update { MeasurementStateMachine.onStatusCommandRequested(it) }
        statusConfirmationTimeoutJob?.cancel()
        statusConfirmationTimeoutJob = viewModelScope.launch {
            val sent = bleManager.sendStatusCommand()
            if (!sent) {
                _measurementState.update { MeasurementStateMachine.onStatusCommandFailed(it) }
                return@launch
            }
            delay(4_000L)
            if (_measurementState.value.awaitingStatusConfirmation) {
                _measurementState.update { MeasurementStateMachine.onStatusCommandFailed(it) }
                _transientNotice.value = "ESP32 did not respond to STATUS request."
            }
        }
    }

    // --- History Actions ---

    fun clearHistory() {
        viewModelScope.launch {
            measurementRepository.clearHistory()
            _measurementState.update { it.copy(lastRecordedSignature = null) }
            _transientNotice.value = "Measurement history cleared."
        }
    }

    fun consumeTransientNotice() {
        _transientNotice.value = null
    }

    class Factory(
        private val bleManager: BleDeviceManager,
        private val measurementRepository: MeasurementRepository,
        private val devicePreferencesRepository: DevicePreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(MonitorViewModel::class.java)) {
                return MonitorViewModel(
                    bleManager = bleManager,
                    measurementRepository = measurementRepository,
                    devicePreferencesRepository = devicePreferencesRepository
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
