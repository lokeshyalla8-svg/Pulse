package com.example.ui

object PinValidator {
    const val REQUIRED_PIN: String = "1234"
    const val PIN_LENGTH: Int = 4

    fun isValidPin(enteredPin: String): Boolean =
        enteredPin.length == PIN_LENGTH && enteredPin == REQUIRED_PIN
}
