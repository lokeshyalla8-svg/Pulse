package com.example.ui.screens

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ble.BleConnectionState
import com.example.ble.BleManagerState
import com.example.ble.BlePermissionHelper
import com.example.ble.DiscoveredBleDevice
import com.example.ble.isBusyTransition
import com.example.ble.protocol.BleProtocolConfig
import com.example.ui.components.ConnectionStatusBadge
import com.example.ui.theme.BackgroundWhite
import com.example.ui.theme.DarkGreen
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

@Composable
fun DevicesScreen(
    bleState: BleManagerState,
    onRefreshEnvironment: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnect: (address: String, name: String?) -> Unit,
    onDisconnect: () -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        onRefreshEnvironment()
    }

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { _ ->
        onRefreshEnvironment()
    }

    LaunchedEffect(Unit) {
        onRefreshEnvironment()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("devices_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.devices_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = PrimaryText
                    )
                    ConnectionStatusBadge(connectionState = bleState.connectionState)
                }
            }

            // Hardware / Permission / Bluetooth Disabled Gate Cards
            if (!bleState.isBleSupported) {
                item {
                    ErrorNoticeCard(
                        title = "BLE Unavailable",
                        body = stringResource(R.string.devices_ble_unsupported),
                        onDismiss = null
                    )
                }
            } else if (!bleState.hasPermissions) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceMint),
                        border = BorderStroke(1.dp, OutlineSubtle)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.devices_permission_denied_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = PrimaryText
                            )
                            Text(
                                text = stringResource(R.string.devices_permission_denied_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SecondaryText
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        permissionLauncher.launch(
                                            BlePermissionHelper.requiredPermissions().toTypedArray()
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("grant_ble_permissions_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
                                ) {
                                    Text(stringResource(R.string.devices_grant_permissions))
                                }
                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.fromParts("package", context.packageName, null)
                                        }
                                        context.startActivity(intent)
                                    },
                                    modifier = Modifier.height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(stringResource(R.string.devices_open_settings))
                                }
                            }
                        }
                    }
                }
            } else if (!bleState.isBluetoothEnabled) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceMint),
                        border = BorderStroke(1.dp, OutlineSubtle)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BluetoothDisabled,
                                    contentDescription = null,
                                    tint = PrimaryGreen
                                )
                                Text(
                                    text = stringResource(R.string.devices_bluetooth_disabled_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PrimaryText
                                )
                            }
                            Text(
                                text = stringResource(R.string.devices_bluetooth_disabled_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SecondaryText
                            )
                            Button(
                                onClick = {
                                    val enableIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                                    enableBluetoothLauncher.launch(enableIntent)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("enable_bluetooth_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bluetooth,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(stringResource(R.string.devices_enable_bluetooth))
                            }
                        }
                    }
                }
            }

            // Error banner if BLE error occurred
            item {
                AnimatedVisibility(visible = bleState.lastErrorMessage != null) {
                    bleState.lastErrorMessage?.let { errorMsg ->
                        ErrorNoticeCard(
                            title = "Bluetooth Notice",
                            body = errorMsg,
                            onDismiss = onClearError
                        )
                    }
                }
            }

            // Active Connected / Reconnecting Device Card
            bleState.connectedDevice?.let { activeDev ->
                if (bleState.connectionState != BleConnectionState.DISCONNECTED) {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = SurfaceMintHigh),
                            border = BorderStroke(1.5.dp, PrimaryGreen)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (bleState.connectionState.isBusyTransition) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(22.dp),
                                                strokeWidth = 2.5.dp,
                                                color = PrimaryGreen
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.BluetoothConnected,
                                                contentDescription = null,
                                                tint = DarkGreen
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = activeDev.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = DarkGreen
                                            )
                                            Text(
                                                text = activeDev.address,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PrimaryGreen
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = onDisconnect,
                                        modifier = Modifier.height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, DarkGreen),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkGreen)
                                    ) {
                                        Text(stringResource(R.string.dashboard_disconnect))
                                    }
                                }

                                if (bleState.connectionState == BleConnectionState.RECONNECTING &&
                                    bleState.reconnectAttempt > 0
                                ) {
                                    Text(
                                        text = "Reconnecting automatically (attempt ${bleState.reconnectAttempt}/${bleState.maxReconnectAttempts})…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DarkGreen
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Scan Control Row
            if (bleState.isBleSupported && bleState.hasPermissions && bleState.isBluetoothEnabled) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = if (bleState.isScanning) onStopScan else onStartScan,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("scan_devices_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (bleState.isScanning) DarkGreen else PrimaryGreen,
                                contentColor = Color.White
                            )
                        ) {
                            if (bleState.isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.size(10.dp))
                                Text(stringResource(R.string.devices_scan_stop))
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.BluetoothSearching,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(stringResource(R.string.devices_scan_start))
                            }
                        }
                    }
                }

                // Target Protocol Hint
                item {
                    Text(
                        text = "Scanning for ${BleProtocolConfig.TARGET_DEVICE_NAME} • Service ${BleProtocolConfig.SERVICE_UUID}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SecondaryText
                    )
                }
            }

            if (bleState.discoveredDevices.isEmpty() && bleState.hasPermissions && bleState.isBluetoothEnabled) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceMint,
                        border = BorderStroke(1.dp, OutlineNeutral)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sensors,
                                contentDescription = null,
                                tint = PrimaryGreen,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = stringResource(R.string.devices_empty_scan),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SecondaryText
                            )
                        }
                    }
                }
            } else {
                items(
                    items = bleState.discoveredDevices,
                    key = { it.address }
                ) { device ->
                    val isThisConnected = bleState.connectedDevice?.address == device.address &&
                        bleState.connectionState == BleConnectionState.CONNECTED
                    val isThisBusy = bleState.connectedDevice?.address == device.address &&
                        bleState.connectionState.isBusyTransition

                    DiscoveredDeviceCard(
                        device = device,
                        isConnected = isThisConnected,
                        isConnecting = isThisBusy,
                        connectEnabled = !bleState.connectionState.isBusyTransition,
                        onConnect = { onConnect(device.address, device.name) },
                        onDisconnect = onDisconnect
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoveredDeviceCard(
    device: DiscoveredBleDevice,
    isConnected: Boolean,
    isConnecting: Boolean,
    connectEnabled: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("discovered_device_${device.address}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (device.isTargetEsp32Monitor) SurfaceMint else BackgroundWhite
        ),
        border = BorderStroke(
            width = if (device.isTargetEsp32Monitor) 1.5.dp else 1.dp,
            color = if (device.isTargetEsp32Monitor) PrimaryGreen else OutlineNeutral
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = device.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = PrimaryText
                    )
                    if (device.isTargetEsp32Monitor) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SurfaceMintHigh
                        ) {
                            Text(
                                text = stringResource(R.string.devices_target_badge),
                                style = MaterialTheme.typography.labelMedium,
                                color = DarkGreen,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = device.address,
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryText
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SignalCellularAlt,
                        contentDescription = "Signal strength",
                        tint = if (device.rssi >= -70) SecondaryGreen else SecondaryText,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${device.rssi} dBm",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = SecondaryText
                    )
                }
            }

            if (isConnected) {
                OutlinedButton(
                    onClick = onDisconnect,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PrimaryGreen),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryGreen)
                ) {
                    Text("Disconnect")
                }
            } else {
                Button(
                    onClick = onConnect,
                    enabled = connectEnabled && !isConnecting,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (device.isTargetEsp32Monitor) PrimaryGreen else DarkGreen,
                        contentColor = Color.White
                    )
                ) {
                    if (isConnecting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Connect")
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorNoticeCard(
    title: String,
    body: String,
    onDismiss: (() -> Unit)?
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ErrorContainerLight,
        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = ErrorRed
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = ErrorRed
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRed
                )
            }
            if (onDismiss != null) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss error",
                        tint = ErrorRed
                    )
                }
            }
        }
    }
}
