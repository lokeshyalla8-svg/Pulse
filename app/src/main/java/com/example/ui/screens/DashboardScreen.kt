package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ble.BleConnectionState
import com.example.ble.BleManagerState
import com.example.ble.isBusyTransition
import com.example.ble.protocol.EspErrorCode
import com.example.ble.protocol.MeasurementEngineState
import com.example.ble.protocol.MeasurementStatus
import com.example.config.MeasurementConfig
import com.example.ui.components.ConnectionStatusBadge
import com.example.ui.components.OfflineModeChip
import com.example.ui.theme.BackgroundWhite
import com.example.ui.theme.DarkGreen
import com.example.ui.theme.DemoWarningBg
import com.example.ui.theme.DemoWarningBorder
import com.example.ui.theme.DemoWarningText
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutlineNeutral
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.PrimaryText
import com.example.ui.theme.SecondaryGreen
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SurfaceMint
import com.example.ui.theme.SurfaceMintHigh
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun DashboardScreen(
    bleState: BleManagerState,
    measurementState: MeasurementEngineState,
    onOpenDevices: () -> Unit,
    onDisconnect: () -> Unit,
    onReconnect: () -> Unit,
    onStartMeasurement: () -> Unit,
    onRefreshStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isConnected = bleState.connectionState == BleConnectionState.CONNECTED
    val isRunning = measurementState.status == MeasurementStatus.RUNNING
    val canStartMeasurement = isConnected &&
        !isRunning &&
        !measurementState.awaitingStartConfirmation
    val canRefreshStatus = isConnected && !measurementState.awaitingStatusConfirmation

    val timeFormatter = remember {
        DateTimeFormatter.ofPattern("MMM dd, yyyy • HH:mm:ss")
    }
    val formattedTimestamp = measurementState.lastReceivedAtMillis?.let { millis ->
        Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .format(timeFormatter)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("dashboard_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = PrimaryText
                    )
                    OfflineModeChip()
                }
                ConnectionStatusBadge(connectionState = bleState.connectionState)
            }

            // Connection Overview Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceMint),
                border = BorderStroke(1.dp, OutlineSubtle),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Connected Hardware",
                                style = MaterialTheme.typography.labelMedium,
                                color = SecondaryText
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val deviceTitle = bleState.connectedDevice?.name
                                ?: bleState.lastKnownDevice?.let { "${it.name} (offline)" }
                                ?: stringResource(R.string.dashboard_connect_prompt_title)
                            Text(
                                text = deviceTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = PrimaryText,
                                modifier = Modifier.testTag("dashboard_device_name")
                            )
                            val addr = bleState.connectedDevice?.address ?: bleState.lastKnownDevice?.address
                            if (addr != null) {
                                Text(
                                    text = addr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SecondaryText
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isConnected || bleState.connectionState.isBusyTransition) {
                            OutlinedButton(
                                onClick = onDisconnect,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dashboard_disconnect_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, OutlineSubtle),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryText)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BluetoothDisabled,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(stringResource(R.string.dashboard_disconnect))
                            }
                        } else {
                            Button(
                                onClick = onOpenDevices,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dashboard_connect_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PrimaryGreen,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bluetooth,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(stringResource(R.string.dashboard_open_scanner))
                            }

                            if (bleState.lastKnownDevice != null) {
                                OutlinedButton(
                                    onClick = onReconnect,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("dashboard_reconnect_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, PrimaryGreen),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryGreen)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(stringResource(R.string.dashboard_reconnect))
                                }
                            }
                        }
                    }

                    if (!isConnected && !bleState.connectionState.isBusyTransition) {
                        Text(
                            text = stringResource(R.string.dashboard_connect_prompt_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = SecondaryText
                        )
                    }
                }
            }

            // Disconnected during active run warning
            AnimatedVisibility(
                visible = measurementState.disconnectedDuringActiveRun && !isConnected,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = ErrorContainerLight,
                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = ErrorRed
                        )
                        Text(
                            text = stringResource(R.string.dashboard_status_disconnected_during_run),
                            style = MaterialTheme.typography.bodySmall,
                            color = ErrorRed
                        )
                    }
                }
            }

            // Primary Latest Measurement Hero Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("latest_measurement_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = BackgroundWhite),
                border = BorderStroke(
                    width = 1.5.dp,
                    color = when {
                        measurementState.status == MeasurementStatus.ERROR -> ErrorRed.copy(alpha = 0.45f)
                        measurementState.isDemo && measurementState.latestRawValue != null -> DemoWarningBorder
                        isConnected -> OutlineSubtle
                        else -> OutlineNeutral
                    }
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sensors,
                            contentDescription = null,
                            tint = PrimaryGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = MeasurementConfig.MEASUREMENT_NAME,
                            style = MaterialTheme.typography.titleMedium,
                            color = SecondaryText
                        )
                    }

                    // DEMO Warning Banner
                    AnimatedVisibility(
                        visible = measurementState.isDemo && measurementState.latestRawValue != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            modifier = Modifier.testTag("demo_measurement_banner"),
                            shape = RoundedCornerShape(12.dp),
                            color = DemoWarningBg,
                            border = BorderStroke(1.dp, DemoWarningBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Science,
                                    contentDescription = null,
                                    tint = DemoWarningText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.dashboard_demo_banner),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = DemoWarningText
                                )
                            }
                        }
                    }

                    // Numeric Value or Active Progress
                    if (isRunning) {
                        Spacer(modifier = Modifier.height(6.dp))
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(54.dp)
                                .testTag("measurement_running_progress"),
                            color = SecondaryGreen,
                            trackColor = SurfaceMintHigh,
                            strokeWidth = 5.dp
                        )
                        Text(
                            text = stringResource(R.string.dashboard_measurement_in_progress),
                            style = MaterialTheme.typography.titleLarge,
                            color = PrimaryGreen,
                            textAlign = TextAlign.Center
                        )
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .height(4.dp),
                            color = SecondaryGreen,
                            trackColor = SurfaceMintHigh
                        )
                    } else {
                        val displayValue = measurementState.latestRawValue
                            ?: stringResource(R.string.dashboard_no_reading_yet)
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = displayValue,
                                style = MaterialTheme.typography.displayLarge,
                                color = if (measurementState.latestRawValue != null) PrimaryText else SecondaryText,
                                modifier = Modifier.testTag("measurement_value_text")
                            )
                            if (MeasurementConfig.MEASUREMENT_UNIT.isNotBlank() &&
                                measurementState.latestRawValue != null
                            ) {
                                Text(
                                    text = MeasurementConfig.MEASUREMENT_UNIT,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = SecondaryText,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                            }
                        }
                    }

                    // Current status pill
                    StatusBannerInsideCard(
                        measurementState = measurementState,
                        isConnected = isConnected
                    )

                    // Error message detail if in ERROR state
                    if (measurementState.status == MeasurementStatus.ERROR) {
                        val errorText = when (measurementState.errorCode) {
                            EspErrorCode.NO_SENSOR -> stringResource(R.string.error_no_sensor)
                            EspErrorCode.READ_FAILED -> stringResource(R.string.error_read_failed)
                            EspErrorCode.UNKNOWN, null -> stringResource(
                                R.string.error_unknown_device,
                                measurementState.errorRawCode ?: "UNKNOWN"
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("measurement_error_box"),
                            shape = RoundedCornerShape(14.dp),
                            color = ErrorContainerLight,
                            border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = ErrorRed
                                )
                                Text(
                                    text = errorText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorRed
                                )
                            }
                        }
                    }

                    // Invalid protocol payload warning if observed
                    measurementState.invalidMessageText?.let { invalidRaw ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = ErrorContainerLight
                        ) {
                            Text(
                                text = stringResource(R.string.error_invalid_payload, invalidRaw),
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    // Last Received Timestamp
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = SecondaryText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (formattedTimestamp != null) {
                                "${stringResource(R.string.dashboard_last_received_prefix)} $formattedTimestamp"
                            } else {
                                "${stringResource(R.string.dashboard_last_received_prefix)} Not yet received"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SecondaryText,
                            modifier = Modifier.testTag("dashboard_timestamp_text")
                        )
                    }
                }
            }

            // Action Buttons: Start Measurement + Refresh Status
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onStartMeasurement,
                    enabled = canStartMeasurement,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("start_measurement_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryGreen,
                        contentColor = Color.White,
                        disabledContainerColor = SurfaceMintHigh,
                        disabledContentColor = SecondaryText
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = when {
                            measurementState.awaitingStartConfirmation ->
                                stringResource(R.string.dashboard_awaiting_confirmation)
                            measurementState.status == MeasurementStatus.ERROR ->
                                stringResource(R.string.dashboard_retry_measurement)
                            else ->
                                stringResource(R.string.dashboard_start_measurement)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedButton(
                    onClick = onRefreshStatus,
                    enabled = canRefreshStatus,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("refresh_status_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        if (canRefreshStatus) PrimaryGreen else OutlineNeutral
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = PrimaryGreen,
                        disabledContentColor = SecondaryText
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.dashboard_refresh_status),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusBannerInsideCard(
    measurementState: MeasurementEngineState,
    isConnected: Boolean
) {
    val (label, bg, textColor, showCheck) = when {
        measurementState.awaitingStartConfirmation ->
            StatusMeta(stringResource(R.string.dashboard_awaiting_confirmation), SurfaceMint, PrimaryGreen, false)
        measurementState.status == MeasurementStatus.RUNNING ->
            StatusMeta("Active on ESP32-MONITOR", SurfaceMintHigh, DarkGreen, false)
        measurementState.status == MeasurementStatus.RESULT ->
            StatusMeta(stringResource(R.string.dashboard_status_completed), SurfaceMintHigh, DarkGreen, true)
        measurementState.status == MeasurementStatus.DEMO ->
            StatusMeta("Simulated reading from device", DemoWarningBg, DemoWarningText, false)
        measurementState.status == MeasurementStatus.ERROR ->
            StatusMeta("Measurement failed", ErrorContainerLight, ErrorRed, false)
        measurementState.status == MeasurementStatus.IDLE ->
            StatusMeta(stringResource(R.string.dashboard_status_idle), SurfaceMint, DarkGreen, true)
        isConnected ->
            StatusMeta("Synchronizing with ESP32…", SurfaceMint, PrimaryGreen, false)
        else ->
            StatusMeta("Waiting for connection", Color(0xFFF1F5F9), SecondaryText, false)
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showCheck) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = textColor,
                modifier = Modifier.testTag("dashboard_status_label")
            )
        }
    }
}

private data class StatusMeta(
    val label: String,
    val bg: Color,
    val textColor: Color,
    val showCheck: Boolean
)
