package com.example.ble.protocol

import java.nio.charset.StandardCharsets

enum class EspErrorCode {
    NO_SENSOR,
    READ_FAILED,
    UNKNOWN
}

sealed interface EspMessage {
    data object Idle : EspMessage
    data object Running : EspMessage
    data class Result(val value: Double, val rawNumericText: String) : EspMessage
    data class Demo(val value: Double, val rawNumericText: String) : EspMessage
    data class Error(val code: EspErrorCode, val rawCode: String) : EspMessage
    data class Invalid(val rawPayload: String, val reason: String) : EspMessage
}

/**
 * Pure, stateless parser for incoming UTF-8 messages from ESP32-MONITOR.
 *
 * Protocol rules:
 * - Complete message <= 20 bytes in UTF-8
 * - No newline delimiters or JSON required
 * - Valid messages: IDLE, RUNNING, RESULT:<number>, DEMO:<number>, ERROR:NO_SENSOR, ERROR:READ_FAILED (or ERROR:<code>)
 */
object BleProtocolParser {

    fun parse(payload: ByteArray): EspMessage {
        if (payload.isEmpty()) {
            return EspMessage.Invalid("", "Empty payload")
        }
        if (payload.size > BleProtocolConfig.MAX_MESSAGE_BYTES) {
            val preview = String(payload.copyOf(BleProtocolConfig.MAX_MESSAGE_BYTES), StandardCharsets.UTF_8)
            return EspMessage.Invalid(
                rawPayload = preview,
                reason = "Payload exceeds ${BleProtocolConfig.MAX_MESSAGE_BYTES} bytes (${payload.size})"
            )
        }
        val text = String(payload, StandardCharsets.UTF_8)
        return parseText(text)
    }

    fun parseText(rawText: String): EspMessage {
        val trimmed = rawText.trim { it <= ' ' || it == '\u0000' }
        if (trimmed.isEmpty()) {
            return EspMessage.Invalid(rawText, "Blank message")
        }
        val byteLen = trimmed.toByteArray(StandardCharsets.UTF_8).size
        if (byteLen > BleProtocolConfig.MAX_MESSAGE_BYTES) {
            return EspMessage.Invalid(trimmed, "Message exceeds ${BleProtocolConfig.MAX_MESSAGE_BYTES} bytes")
        }

        return when {
            trimmed == "IDLE" -> EspMessage.Idle
            trimmed == "RUNNING" -> EspMessage.Running
            trimmed.startsWith("RESULT:") -> parseNumericPayload(
                prefix = "RESULT:",
                message = trimmed,
                onValid = { num, rawNum -> EspMessage.Result(num, rawNum) }
            )
            trimmed.startsWith("DEMO:") -> parseNumericPayload(
                prefix = "DEMO:",
                message = trimmed,
                onValid = { num, rawNum -> EspMessage.Demo(num, rawNum) }
            )
            trimmed.startsWith("ERROR:") -> parseErrorPayload(trimmed)
            else -> EspMessage.Invalid(trimmed, "Unknown protocol token")
        }
    }

    private inline fun parseNumericPayload(
        prefix: String,
        message: String,
        onValid: (Double, String) -> EspMessage
    ): EspMessage {
        val rawNumber = message.removePrefix(prefix).trim()
        if (rawNumber.isEmpty()) {
            return EspMessage.Invalid(message, "Missing numeric payload after $prefix")
        }
        val parsed = rawNumber.toDoubleOrNull()
        if (parsed == null || parsed.isNaN() || parsed.isInfinite()) {
            return EspMessage.Invalid(message, "Invalid numeric value: '$rawNumber'")
        }
        return onValid(parsed, rawNumber)
    }

    private fun parseErrorPayload(message: String): EspMessage {
        val codeStr = message.removePrefix("ERROR:").trim()
        if (codeStr.isEmpty()) {
            return EspMessage.Invalid(message, "Missing error code after ERROR:")
        }
        val code = when (codeStr) {
            "NO_SENSOR" -> EspErrorCode.NO_SENSOR
            "READ_FAILED" -> EspErrorCode.READ_FAILED
            else -> EspErrorCode.UNKNOWN
        }
        return EspMessage.Error(code = code, rawCode = codeStr)
    }
}
