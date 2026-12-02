package com.example.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinValidatorTest {

    @Test
    fun `accepts only 1234 and rejects all other codes`() {
        assertTrue(PinValidator.isValidPin("1234"))

        assertFalse(PinValidator.isValidPin("0000"))
        assertFalse(PinValidator.isValidPin("4321"))
        assertFalse(PinValidator.isValidPin("4829"))
        assertFalse(PinValidator.isValidPin("123"))
        assertFalse(PinValidator.isValidPin("12345"))
        assertFalse(PinValidator.isValidPin(""))
    }
}
