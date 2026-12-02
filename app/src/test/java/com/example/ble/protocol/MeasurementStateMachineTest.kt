package com.example.ble.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasurementStateMachineTest {

    private val devName = "ESP32-MONITOR"
    private val devAddr = "AA:BB:CC:DD:EE:FF"

    @Test
    fun `RUNNING to RESULT transition records measurement once and deduplicates repeated STATUS`() {
        var state = MeasurementEngineState()

        // Device reports RUNNING
        val r1 = MeasurementStateMachine.onIncomingMessage(state, EspMessage.Running, 1000L, devName, devAddr)
        state = r1.nextState
        assertEquals(MeasurementStatus.RUNNING, state.status)
        assertNull(r1.recordToHistory)

        // Duplicate RUNNING notification does not alter or record
        val r2 = MeasurementStateMachine.onIncomingMessage(state, EspMessage.Running, 1500L, devName, devAddr)
        state = r2.nextState
        assertEquals(MeasurementStatus.RUNNING, state.status)
        assertNull(r2.recordToHistory)

        // RESULT arrives -> records once
        val r3 = MeasurementStateMachine.onIncomingMessage(
            state,
            EspMessage.Result(25.34, "25.34"),
            2000L,
            devName,
            devAddr
        )
        state = r3.nextState
        assertEquals(MeasurementStatus.RESULT, state.status)
        assertEquals("25.34", state.latestRawValue)
        assertFalse(state.isDemo)
        assertNotNull(r3.recordToHistory)
        assertEquals(2000L, r3.recordToHistory?.receivedAtMillis)

        // Repeated STATUS notification with same RESULT does NOT record a duplicate
        val r4 = MeasurementStateMachine.onIncomingMessage(
            state,
            EspMessage.Result(25.34, "25.34"),
            3000L,
            devName,
            devAddr
        )
        state = r4.nextState
        assertNull(r4.recordToHistory)
        assertEquals(2000L, state.lastReceivedAtMillis)
    }

    @Test
    fun `two separate RUNNING to RESULT cycles with identical values both record`() {
        var state = MeasurementEngineState()

        // First cycle
        state = MeasurementStateMachine.onIncomingMessage(state, EspMessage.Running, 1000L, devName, devAddr).nextState
        val firstResult = MeasurementStateMachine.onIncomingMessage(
            state,
            EspMessage.Result(25.34, "25.34"),
            2000L,
            devName,
            devAddr
        )
        state = firstResult.nextState
        assertNotNull(firstResult.recordToHistory)

        // Second cycle produces exact same numeric reading
        state = MeasurementStateMachine.onIncomingMessage(state, EspMessage.Running, 4000L, devName, devAddr).nextState
        val secondResult = MeasurementStateMachine.onIncomingMessage(
            state,
            EspMessage.Result(25.34, "25.34"),
            5000L,
            devName,
            devAddr
        )
        assertNotNull(secondResult.recordToHistory)
        assertEquals(5000L, secondResult.recordToHistory?.receivedAtMillis)
    }

    @Test
    fun `DEMO message sets demo flag and records with isDemo true`() {
        var state = MeasurementEngineState()
        state = MeasurementStateMachine.onIncomingMessage(state, EspMessage.Running, 1000L, devName, devAddr).nextState
        val outcome = MeasurementStateMachine.onIncomingMessage(
            state,
            EspMessage.Demo(42.10, "42.10"),
            2000L,
            devName,
            devAddr
        )
        assertEquals(MeasurementStatus.DEMO, outcome.nextState.status)
        assertTrue(outcome.nextState.isDemo)
        assertTrue(outcome.recordToHistory?.isDemo == true)
    }

    @Test
    fun `recovering unseen offline measurement via initial STATUS records once without duplicating on reconnect`() {
        // Connect for the first time
        var state = MeasurementStateMachine.onConnecting(MeasurementEngineState())
        val sync1 = MeasurementStateMachine.onIncomingMessage(
            state,
            EspMessage.Result(31.50, "31.50"),
            5000L,
            devName,
            devAddr
        )
        state = sync1.nextState
        assertNotNull(sync1.recordToHistory)

        // Disconnect and reconnect while ESP32 still holds same volatile result 31.50
        state = MeasurementStateMachine.onDisconnected(state)
        state = MeasurementStateMachine.onConnecting(state)
        val sync2 = MeasurementStateMachine.onIncomingMessage(
            state,
            EspMessage.Result(31.50, "31.50"),
            9000L,
            devName,
            devAddr
        )
        assertNull(sync2.recordToHistory)
    }

    @Test
    fun `disconnecting during RUNNING flags disconnectedDuringActiveRun and invalid messages preserve status`() {
        var state = MeasurementEngineState()
        state = MeasurementStateMachine.onIncomingMessage(state, EspMessage.Running, 1000L, devName, devAddr).nextState
        val invalid = MeasurementStateMachine.onIncomingMessage(
            state,
            EspMessage.Invalid("GARBAGE", "Unknown token"),
            1500L,
            devName,
            devAddr
        )
        state = invalid.nextState
        assertEquals(MeasurementStatus.RUNNING, state.status)
        assertEquals("GARBAGE", state.invalidMessageText)

        state = MeasurementStateMachine.onDisconnected(state)
        assertTrue(state.disconnectedDuringActiveRun)
    }

    @Test
    fun `ERROR message sets error status and clears awaitingStartConfirmation`() {
        var state = MeasurementStateMachine.onStartCommandRequested(MeasurementEngineState())
        val err = MeasurementStateMachine.onIncomingMessage(
            state,
            EspMessage.Error(EspErrorCode.NO_SENSOR, "NO_SENSOR"),
            2000L,
            devName,
            devAddr
        )
        state = err.nextState
        assertEquals(MeasurementStatus.ERROR, state.status)
        assertEquals(EspErrorCode.NO_SENSOR, state.errorCode)
        assertFalse(state.awaitingStartConfirmation)
        assertNull(err.recordToHistory)
    }
}
