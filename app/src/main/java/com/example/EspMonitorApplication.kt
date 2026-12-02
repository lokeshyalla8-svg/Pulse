package com.example

import android.app.Application
import com.example.ble.BleDeviceManager
import com.example.data.local.AppDatabase
import com.example.data.repository.DevicePreferencesRepository
import com.example.data.repository.MeasurementRepository

class EspMonitorContainer(application: Application) {
    private val database: AppDatabase by lazy {
        AppDatabase.getInstance(application)
    }

    val measurementRepository: MeasurementRepository by lazy {
        MeasurementRepository(database.measurementDao())
    }

    val devicePreferencesRepository: DevicePreferencesRepository by lazy {
        DevicePreferencesRepository(application)
    }

    val bleDeviceManager: BleDeviceManager by lazy {
        BleDeviceManager(application)
    }
}

class EspMonitorApplication : Application() {
    lateinit var container: EspMonitorContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = EspMonitorContainer(this)
    }
}
