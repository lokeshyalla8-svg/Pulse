package com.example.data.repository

import com.example.ble.protocol.ConfirmedMeasurement
import com.example.data.local.MeasurementDao
import com.example.data.local.MeasurementEntity
import kotlinx.coroutines.flow.Flow

class MeasurementRepository(
    private val measurementDao: MeasurementDao
) {
    val measurements: Flow<List<MeasurementEntity>> = measurementDao.observeAll()

    suspend fun getLatestRecorded(): MeasurementEntity? = measurementDao.getLatestOnce()

    suspend fun recordConfirmedMeasurement(confirmed: ConfirmedMeasurement) {
        measurementDao.insert(
            MeasurementEntity(
                numericValue = confirmed.value,
                rawNumericText = confirmed.rawValue,
                receivedAtMillis = confirmed.receivedAtMillis,
                deviceName = confirmed.deviceName,
                deviceAddress = confirmed.deviceAddress,
                isDemo = confirmed.isDemo
            )
        )
    }

    suspend fun clearHistory() {
        measurementDao.clearAll()
    }
}
