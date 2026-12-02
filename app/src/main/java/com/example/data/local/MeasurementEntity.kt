package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "measurements")
data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val numericValue: Double,
    val rawNumericText: String,
    val receivedAtMillis: Long,
    val deviceName: String,
    val deviceAddress: String,
    val isDemo: Boolean
)
