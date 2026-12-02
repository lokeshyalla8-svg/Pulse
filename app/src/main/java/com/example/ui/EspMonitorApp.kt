package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DevicesScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.BackgroundWhite
import com.example.ui.theme.DarkGreen
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SurfaceMint
import com.example.ui.theme.SurfaceMintHigh

object AppRoutes {
    const val ROUTE_DASHBOARD = "dashboard"
    const val ROUTE_DEVICES = "devices"
    const val ROUTE_HISTORY = "history"
    const val ROUTE_SETTINGS = "settings"
}

private enum class MainTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD(
        route = AppRoutes.ROUTE_DASHBOARD,
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Rounded.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_dashboard"
    ),
    DEVICES(
        route = AppRoutes.ROUTE_DEVICES,
        labelRes = R.string.nav_devices,
        selectedIcon = Icons.Rounded.Bluetooth,
        unselectedIcon = Icons.Outlined.Bluetooth,
        testTag = "nav_devices"
    ),
    HISTORY(
        route = AppRoutes.ROUTE_HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_history"
    ),
    SETTINGS(
        route = AppRoutes.ROUTE_SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
}

@Composable
fun EspMonitorApp(
    viewModel: MonitorViewModel,
    skipSplashForTest: Boolean = false
) {
    val pinDigits by viewModel.pinDigits.collectAsStateWithLifecycle()
    val pinError by viewModel.pinError.collectAsStateWithLifecycle()
    val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
    val bleState by viewModel.bleState.collectAsStateWithLifecycle()
    val measurementState by viewModel.measurementState.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val transientNotice by viewModel.transientNotice.collectAsStateWithLifecycle()

    var splashFinished by rememberSaveable { mutableStateOf(skipSplashForTest) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    viewModel.setAppForeground(true)
                    viewModel.refreshBleEnvironment()
                }
                Lifecycle.Event.ON_STOP -> {
                    viewModel.setAppForeground(false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    when {
        !splashFinished -> {
            SplashScreen(onSplashFinished = { splashFinished = true })
        }

        !isUnlocked -> {
            PinLockScreen(
                pinDigits = pinDigits,
                pinError = pinError,
                onDigitClick = viewModel::onPinDigit,
                onBackspaceClick = viewModel::onPinBackspace,
                onClearClick = viewModel::onPinClear,
                onUnlockClick = viewModel::onUnlockClicked
            )
        }

        else -> {
            MainMonitorShell(
                viewModel = viewModel,
                bleState = bleState,
                measurementState = measurementState,
                history = history,
                transientNotice = transientNotice
            )
        }
    }
}

@Composable
private fun MainMonitorShell(
    viewModel: MonitorViewModel,
    bleState: com.example.ble.BleManagerState,
    measurementState: com.example.ble.protocol.MeasurementEngineState,
    history: List<com.example.data.local.MeasurementEntity>,
    transientNotice: String?
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.ROUTE_DASHBOARD
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(transientNotice) {
        if (transientNotice != null) {
            snackbarHostState.showSnackbar(transientNotice)
            viewModel.consumeTransientNotice()
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = BackgroundWhite,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = SurfaceMint,
                        tonalElevation = 0.dp
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = DarkGreen,
                                    selectedTextColor = DarkGreen,
                                    indicatorColor = SurfaceMintHigh,
                                    unselectedIconColor = SecondaryText,
                                    unselectedTextColor = SecondaryText
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = SurfaceMint
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = DarkGreen,
                                    selectedTextColor = DarkGreen,
                                    indicatorColor = SurfaceMintHigh,
                                    unselectedIconColor = SecondaryText,
                                    unselectedTextColor = SecondaryText
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AppRoutes.ROUTE_DASHBOARD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(AppRoutes.ROUTE_DASHBOARD) {
                        DashboardScreen(
                            bleState = bleState,
                            measurementState = measurementState,
                            onOpenDevices = { navigateToTab(AppRoutes.ROUTE_DEVICES) },
                            onDisconnect = viewModel::disconnectDevice,
                            onReconnect = viewModel::reconnectDevice,
                            onStartMeasurement = viewModel::startMeasurement,
                            onRefreshStatus = viewModel::refreshStatus
                        )
                    }
                    composable(AppRoutes.ROUTE_DEVICES) {
                        DevicesScreen(
                            bleState = bleState,
                            onRefreshEnvironment = viewModel::refreshBleEnvironment,
                            onStartScan = viewModel::startScan,
                            onStopScan = viewModel::stopScan,
                            onConnect = viewModel::connectDevice,
                            onDisconnect = viewModel::disconnectDevice,
                            onClearError = viewModel::clearBleError
                        )
                    }
                    composable(AppRoutes.ROUTE_HISTORY) {
                        HistoryScreen(
                            measurements = history,
                            onClearHistory = viewModel::clearHistory
                        )
                    }
                    composable(AppRoutes.ROUTE_SETTINGS) {
                        SettingsScreen(
                            bleState = bleState,
                            historyCount = history.size,
                            onReconnectDevice = viewModel::reconnectDevice,
                            onDisconnectDevice = viewModel::disconnectDevice,
                            onLockApp = viewModel::lockApplication,
                            onClearHistory = viewModel::clearHistory,
                            onRefreshEnvironment = viewModel::refreshBleEnvironment
                        )
                    }
                }
            }
        }
    }
}
