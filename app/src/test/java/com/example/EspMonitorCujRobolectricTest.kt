package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ble.BleDeviceManager
import com.example.ble.protocol.ConfirmedMeasurement
import com.example.data.local.AppDatabase
import com.example.data.repository.DevicePreferencesRepository
import com.example.data.repository.MeasurementRepository
import com.example.ui.EspMonitorApp
import com.example.ui.MonitorViewModel
import com.example.ui.theme.EspMonitorTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EspMonitorCujRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var repository: MeasurementRepository
    private lateinit var bleManager: BleDeviceManager
    private lateinit var prefsRepository: DevicePreferencesRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = MeasurementRepository(database.measurementDao())
        bleManager = BleDeviceManager(context)
        prefsRepository = DevicePreferencesRepository(context)
    }

    @After
    fun tearDown() {
        bleManager.release()
        database.close()
    }

    @Test
    fun `pin lock rejects wrong PIN and unlocks only with 1234`() {
        val viewModel = MonitorViewModel(
            bleManager = bleManager,
            measurementRepository = repository,
            devicePreferencesRepository = prefsRepository
        )

        composeTestRule.setContent {
            EspMonitorTheme {
                EspMonitorApp(viewModel = viewModel, skipSplashForTest = true)
            }
        }
        composeTestRule.waitForIdle()

        // Unlock disabled initially
        composeTestRule.onNodeWithTag("pin_unlock_button").assertIsNotEnabled()

        // Enter incorrect 4-digit PIN (4829) -> must remain locked and show error
        composeTestRule.onNodeWithTag("pin_key_4").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("pin_key_8").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("pin_key_2").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("pin_key_9").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pin_unlock_button").performScrollTo().assertIsEnabled()
        composeTestRule.onNodeWithTag("pin_unlock_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pin_lock_screen").assertExists()
        composeTestRule.onNodeWithTag("pin_error_text").assertExists()
        composeTestRule.onNodeWithTag("dashboard_screen").assertDoesNotExist()

        // Enter correct PIN (1234) -> unlocks to Dashboard
        composeTestRule.onNodeWithTag("pin_key_1").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("pin_key_2").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("pin_key_3").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("pin_key_4").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pin_unlock_button").performScrollTo().assertIsEnabled()
        composeTestRule.onNodeWithTag("pin_unlock_button").performClick()
        composeTestRule.waitForIdle()

        // Dashboard shown; Start Measurement must be disabled when disconnected
        composeTestRule.onNodeWithTag("dashboard_screen").assertExists()
        composeTestRule.onNodeWithTag("start_measurement_button").performScrollTo().assertIsNotEnabled()
        composeTestRule.onNodeWithText("No ESP32-MONITOR connected").assertExists()
    }

    @Test
    fun `room repository persists and clears confirmed measurements offline`() = runBlocking {
        repository.recordConfirmedMeasurement(
            ConfirmedMeasurement(
                value = 25.34,
                rawValue = "25.34",
                isDemo = false,
                receivedAtMillis = 1_700_000_000_000L,
                deviceName = "ESP32-MONITOR",
                deviceAddress = "11:22:33:44:55:66"
            )
        )
        repository.recordConfirmedMeasurement(
            ConfirmedMeasurement(
                value = 19.80,
                rawValue = "19.80",
                isDemo = true,
                receivedAtMillis = 1_700_000_060_000L,
                deviceName = "ESP32-MONITOR",
                deviceAddress = "11:22:33:44:55:66"
            )
        )

        val stored = repository.measurements.first()
        assertEquals(2, stored.size)
        assertEquals("19.80", stored[0].rawNumericText)
        assertEquals(true, stored[0].isDemo)
        assertEquals("25.34", stored[1].rawNumericText)
        assertEquals(false, stored[1].isDemo)

        repository.clearHistory()
        assertEquals(0, repository.measurements.first().size)
    }
}
