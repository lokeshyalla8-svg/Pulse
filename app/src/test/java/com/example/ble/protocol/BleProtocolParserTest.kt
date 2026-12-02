package com.example.ble.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class BleProtocolParserTest {

    @Test
    fun `parses IDLE and RUNNING messages`() {
        assertEquals(EspMessage.Idle, BleProtocolParser.parse("IDLE".toByteArray(StandardCharsets.UTF_8)))
        assertEquals(EspMessage.Running, BleProtocolParser.parse("RUNNING".toByteArray(StandardCharsets.UTF_8)))
    }

    @Test
    fun `parses RESULT with dynamic numeric payload`() {
        val msg = BleProtocolParser.parse("RESULT:25.34".toByteArray(StandardCharsets.UTF_8))
        assertTrue(msg is EspMessage.Result)
        val result = msg as EspMessage.Result
        assertEquals(25.34, result.value, 0.0001)
        assertEquals("25.34", result.rawNumericText)
    }

    @Test
    fun `parses negative and integer DEMO payloads`() {
        val demo = BleProtocolParser.parse("DEMO:-104.5".toByteArray(StandardCharsets.UTF_8))
        assertTrue(demo is EspMessage.Demo)
        assertEquals(-104.5, (demo as EspMessage.Demo).value, 0.0001)
        assertEquals("-104.5", demo.rawNumericText)

        val exact20Bytes = "RESULT:1234567890.12".toByteArray(StandardCharsets.UTF_8)
        assertEquals(20, exact20Bytes.size)
        assertTrue(BleProtocolParser.parse(exact20Bytes) is EspMessage.Result)
    }

    @Test
    fun `parses known and unknown ERROR payloads`() {
        val noSensor = BleProtocolParser.parse("ERROR:NO_SENSOR".toByteArray(StandardCharsets.UTF_8))
        assertEquals(EspMessage.Error(EspErrorCode.NO_SENSOR, "NO_SENSOR"), noSensor)

        val readFailed = BleProtocolParser.parse("ERROR:READ_FAILED".toByteArray(StandardCharsets.UTF_8))
        assertEquals(EspMessage.Error(EspErrorCode.READ_FAILED, "READ_FAILED"), readFailed)

        val other = BleProtocolParser.parse("ERROR:TIMEOUT".toByteArray(StandardCharsets.UTF_8))
        assertEquals(EspMessage.Error(EspErrorCode.UNKNOWN, "TIMEOUT"), other)
    }

    @Test
    fun `rejects empty, oversized, and malformed messages`() {
        assertTrue(BleProtocolParser.parse(ByteArray(0)) is EspMessage.Invalid)
        assertTrue(BleProtocolParser.parse("   ".toByteArray(StandardCharsets.UTF_8)) is EspMessage.Invalid)

        val over20 = "RESULT:123456789012345".toByteArray(StandardCharsets.UTF_8)
        assertTrue(over20.size > 20)
        assertTrue(BleProtocolParser.parse(over20) is EspMessage.Invalid)

        assertTrue(BleProtocolParser.parse("RESULT:abc".toByteArray(StandardCharsets.UTF_8)) is EspMessage.Invalid)
        assertTrue(BleProtocolParser.parse("RESULT:".toByteArray(StandardCharsets.UTF_8)) is EspMessage.Invalid)
        assertTrue(BleProtocolParser.parse("DEMO:NaN".toByteArray(StandardCharsets.UTF_8)) is EspMessage.Invalid)
        assertTrue(BleProtocolParser.parse("ERROR:".toByteArray(StandardCharsets.UTF_8)) is EspMessage.Invalid)
        assertTrue(BleProtocolParser.parse("{\"v\":25.34}".toByteArray(StandardCharsets.UTF_8)) is EspMessage.Invalid)
    }
}
