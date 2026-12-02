package com.example.ble.protocol

/**
 * Authoritative ESP32 measurement phase synchronized from BLE notifications.
 */
enum class MeasurementStatus {
    UNKNOWN,
    IDLE,
    RUNNING,
    RESULT,
    DEMO,
    ERROR
}

data class ConfirmedMeasurement(
    val value: Double,
    val rawValue: String,
    val isDemo: Boolean,
    val receivedAtMillis: Long,
    val deviceName: String,
    val deviceAddress: String
)

data class MeasurementEngineState(
    val status: MeasurementStatus = MeasurementStatus.UNKNOWN,
    val latestValue: Double? = null,
    val latestRawValue: String? = null,
    val isDemo: Boolean = false,
    val lastReceivedAtMillis: Long? = null,
    val errorCode: EspErrorCode? = null,
    val errorRawCode: String? = null,
    val invalidMessageText: String? = null,
    val awaitingStartConfirmation: Boolean = false,
    val awaitingStatusConfirmation: Boolean = false,
    val disconnectedDuringActiveRun: Boolean = false,
    val hasObservedRunningSinceRecord: Boolean = false,
    val awaitingInitialStatusSync: Boolean = false,
    val lastRecordedSignature: String? = null
)

data class MeasurementReduceOutcome(
    val nextState: MeasurementEngineState,
    val recordToHistory: ConfirmedMeasurement? = null
)

/**
 * Pure deterministic reducer governing measurement state transitions,
 * deduplication of repeated status notifications, and RUNNING-to-RESULT history capture.
 */
object MeasurementStateMachine {

    fun onConnecting(current: MeasurementEngineState): MeasurementEngineState =
        current.copy(
            awaitingInitialStatusSync = true,
            disconnectedDuringActiveRun = false,
            invalidMessageText = null
        )

    fun onStartCommandRequested(current: MeasurementEngineState): MeasurementEngineState =
        current.copy(
            awaitingStartConfirmation = true,
            invalidMessageText = null
        )

    fun onStartCommandFailed(current: MeasurementEngineState): MeasurementEngineState =
        current.copy(awaitingStartConfirmation = false)

    fun onStatusCommandRequested(current: MeasurementEngineState): MeasurementEngineState =
        current.copy(
            awaitingStatusConfirmation = true,
            invalidMessageText = null
        )

    fun onStatusCommandFailed(current: MeasurementEngineState): MeasurementEngineState =
        current.copy(awaitingStatusConfirmation = false)

    fun onDisconnected(current: MeasurementEngineState): MeasurementEngineState =
        current.copy(
            awaitingStartConfirmation = false,
            awaitingStatusConfirmation = false,
            awaitingInitialStatusSync = false,
            disconnectedDuringActiveRun = current.status == MeasurementStatus.RUNNING
        )

    fun onIncomingMessage(
        current: MeasurementEngineState,
        message: EspMessage,
        nowMillis: Long,
        deviceName: String,
        deviceAddress: String
    ): MeasurementReduceOutcome {
        return when (message) {
            is EspMessage.Idle -> {
                MeasurementReduceOutcome(
                    nextState = current.copy(
                        status = MeasurementStatus.IDLE,
                        errorCode = null,
                        errorRawCode = null,
                        invalidMessageText = null,
                        awaitingStartConfirmation = false,
                        awaitingStatusConfirmation = false,
                        awaitingInitialStatusSync = false,
                        disconnectedDuringActiveRun = false,
                        hasObservedRunningSinceRecord = false
                    )
                )
            }

            is EspMessage.Running -> {
                MeasurementReduceOutcome(
                    nextState = current.copy(
                        status = MeasurementStatus.RUNNING,
                        errorCode = null,
                        errorRawCode = null,
                        invalidMessageText = null,
                        awaitingStartConfirmation = false,
                        awaitingStatusConfirmation = false,
                        awaitingInitialStatusSync = false,
                        disconnectedDuringActiveRun = false,
                        hasObservedRunningSinceRecord = true
                    )
                )
            }

            is EspMessage.Result -> handleCompletedReading(
                current = current,
                value = message.value,
                rawValue = message.rawNumericText,
                isDemo = false,
                nowMillis = nowMillis,
                deviceName = deviceName,
                deviceAddress = deviceAddress
            )

            is EspMessage.Demo -> handleCompletedReading(
                current = current,
                value = message.value,
                rawValue = message.rawNumericText,
                isDemo = true,
                nowMillis = nowMillis,
                deviceName = deviceName,
                deviceAddress = deviceAddress
            )

            is EspMessage.Error -> {
                MeasurementReduceOutcome(
                    nextState = current.copy(
                        status = MeasurementStatus.ERROR,
                        errorCode = message.code,
                        errorRawCode = message.rawCode,
                        invalidMessageText = null,
                        awaitingStartConfirmation = false,
                        awaitingStatusConfirmation = false,
                        awaitingInitialStatusSync = false,
                        disconnectedDuringActiveRun = false,
                        hasObservedRunningSinceRecord = false
                    )
                )
            }

            is EspMessage.Invalid -> {
                MeasurementReduceOutcome(
                    nextState = current.copy(
                        invalidMessageText = message.rawPayload.ifBlank { message.reason },
                        awaitingStartConfirmation = false,
                        awaitingStatusConfirmation = false
                    )
                )
            }
        }
    }

    private fun handleCompletedReading(
        current: MeasurementEngineState,
        value: Double,
        rawValue: String,
        isDemo: Boolean,
        nowMillis: Long,
        deviceName: String,
        deviceAddress: String
    ): MeasurementReduceOutcome {
        val signature = "$deviceAddress|${if (isDemo) "DEMO" else "REAL"}|$rawValue"
        val isRunToResultTransition = current.hasObservedRunningSinceRecord ||
            current.status == MeasurementStatus.RUNNING

        // Record if:
        // 1) We observed a RUNNING -> RESULT/DEMO transition (always records once per run, even if numeric value repeats).
        // 2) Initial STATUS sync after connecting returned a result that wasn't already the last recorded signature
        //    (captures a measurement started physically while disconnected without duplicating stale volatile memory).
        val shouldRecord = when {
            isRunToResultTransition -> true
            current.awaitingInitialStatusSync && current.lastRecordedSignature != signature -> true
            else -> false
        }

        val isDuplicateNotification = !shouldRecord &&
            current.status == (if (isDemo) MeasurementStatus.DEMO else MeasurementStatus.RESULT) &&
            current.latestRawValue == rawValue &&
            current.isDemo == isDemo

        val timestampToUse = if (isDuplicateNotification && current.lastReceivedAtMillis != null) {
            current.lastReceivedAtMillis
        } else {
            nowMillis
        }

        val confirmed = if (shouldRecord) {
            ConfirmedMeasurement(
                value = value,
                rawValue = rawValue,
                isDemo = isDemo,
                receivedAtMillis = nowMillis,
                deviceName = deviceName,
                deviceAddress = deviceAddress
            )
        } else {
            null
        }

        val nextState = current.copy(
            status = if (isDemo) MeasurementStatus.DEMO else MeasurementStatus.RESULT,
            latestValue = value,
            latestRawValue = rawValue,
            isDemo = isDemo,
            lastReceivedAtMillis = timestampToUse,
            errorCode = null,
            errorRawCode = null,
            invalidMessageText = null,
            awaitingStartConfirmation = false,
            awaitingStatusConfirmation = false,
            awaitingInitialStatusSync = false,
            disconnectedDuringActiveRun = false,
            hasObservedRunningSinceRecord = false,
            lastRecordedSignature = if (shouldRecord) signature else current.lastRecordedSignature
        )

        return MeasurementReduceOutcome(nextState = nextState, recordToHistory = confirmed)
    }
}
