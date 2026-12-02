package com.example.config

/**
 * Centralized measurement presentation configuration.
 *
 * Customize [MEASUREMENT_NAME] and [MEASUREMENT_UNIT] here when adapting the app
 * for a specific physical sensor firmware without modifying UI or BLE layers.
 * Kept neutral by default so no sensor type, unit, or threshold is assumed.
 */
object MeasurementConfig {
    const val MEASUREMENT_NAME: String = "Measured Value"
    const val MEASUREMENT_UNIT: String = ""
}
