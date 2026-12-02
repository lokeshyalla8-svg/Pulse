package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.EspMonitorApp
import com.example.ui.MonitorViewModel
import com.example.ui.theme.EspMonitorTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MonitorViewModel by viewModels {
        val container = (application as EspMonitorApplication).container
        MonitorViewModel.Factory(
            bleManager = container.bleDeviceManager,
            measurementRepository = container.measurementRepository,
            devicePreferencesRepository = container.devicePreferencesRepository
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                scrim = android.graphics.Color.TRANSPARENT,
                darkScrim = android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                scrim = android.graphics.Color.TRANSPARENT,
                darkScrim = android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            EspMonitorTheme {
                EspMonitorApp(viewModel = viewModel)
            }
        }
    }
}
