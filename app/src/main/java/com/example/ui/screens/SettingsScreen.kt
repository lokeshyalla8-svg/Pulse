package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ble.BleConnectionState
import com.example.ble.BleManagerState
import com.example.ble.BlePermissionHelper
import com.example.ble.isBusyTransition
import com.example.ble.protocol.BleProtocolConfig
import com.example.ui.components.ConnectionStatusBadge
import com.example.ui.components.OfflineModeChip
import com.example.ui.theme.BackgroundWhite
import com.example.ui.theme.DarkGreen
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.OutlineNeutral
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.PrimaryText
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SurfaceMint
import com.example.ui.theme.SurfaceMintHigh

@Composable
fun SettingsScreen(
    bleState: BleManagerState,
    historyCount: Int,
    onReconnectDevice: () -> Unit,
    onDisconnectDevice: () -> Unit,
    onLockApp: () -> Unit,
    onClearHistory: () -> Unit,
    onRefreshEnvironment: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showClearDialog by remember { mutableStateOf(false) }

    val permissionDetails = remember(bleState.hasPermissions) {
        BlePermissionHelper.getPermissionDetails(context)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onRefreshEnvironment()
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = BackgroundWhite,
            title = { Text(stringResource(R.string.history_clear_dialog_title), color = PrimaryText) },
            text = { Text(stringResource(R.string.history_clear_dialog_body), color = SecondaryText) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearHistory()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = ErrorRed)
                ) {
                    Text(stringResource(R.string.history_clear_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.history_cancel), color = PrimaryGreen)
                }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = PrimaryText
                )
            }

            // Connected Device Information
            item {
                SettingsSectionCard(title = stringResource(R.string.settings_device_section)) {
                    val activeOrLast = bleState.connectedDevice ?: bleState.lastKnownDevice
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeOrLast?.name ?: "No device paired yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = PrimaryText
                            )
                            Text(
                                text = activeOrLast?.address ?: "Connect via Devices tab",
                                style = MaterialTheme.typography.labelSmall,
                                color = SecondaryText
                            )
                        }
                        ConnectionStatusBadge(connectionState = bleState.connectionState)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onReconnectDevice,
                            enabled = activeOrLast != null && !bleState.connectionState.isBusyTransition,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_reconnect_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(stringResource(R.string.dashboard_reconnect))
                        }

                        OutlinedButton(
                            onClick = onDisconnectDevice,
                            enabled = bleState.connectionState != BleConnectionState.DISCONNECTED,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_disconnect_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, OutlineSubtle)
                        ) {
                            Icon(Icons.Rounded.BluetoothDisabled, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(stringResource(R.string.dashboard_disconnect))
                        }
                    }
                }
            }

            // Session & Storage Actions
            item {
                SettingsSectionCard(title = stringResource(R.string.settings_actions_section)) {
                    Button(
                        onClick = onLockApp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("settings_lock_app_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DarkGreen,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(stringResource(R.string.settings_lock_app))
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = { showClearDialog = true },
                        enabled = historyCount > 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("settings_clear_history_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (historyCount > 0) ErrorRed.copy(alpha = 0.5f) else OutlineNeutral
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = ErrorRed,
                            disabledContentColor = SecondaryText
                        )
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Clear Measurement History ($historyCount)")
                    }
                }
            }

            // Bluetooth Permission Information
            item {
                SettingsSectionCard(title = stringResource(R.string.settings_permissions_section)) {
                    Text(
                        text = "Android SDK ${Build.VERSION.SDK_INT} (Target ${BuildConfig.VERSION_NAME})",
                        style = MaterialTheme.typography.labelMedium,
                        color = SecondaryText
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    permissionDetails.forEachIndexed { index, info ->
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 10.dp),
                                color = OutlineNeutral
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (info.isGranted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = if (info.isGranted) PrimaryGreen else ErrorRed,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = info.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PrimaryText
                                )
                                Text(
                                    text = info.rationale,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SecondaryText
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (info.isGranted) SurfaceMintHigh else Color(0xFFFEF2F2)
                            ) {
                                Text(
                                    text = if (info.isGranted) "Granted" else "Missing",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (info.isGranted) DarkGreen else ErrorRed,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!bleState.hasPermissions) {
                            Button(
                                onClick = {
                                    permissionLauncher.launch(
                                        BlePermissionHelper.requiredPermissions().toTypedArray()
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
                            ) {
                                Text(stringResource(R.string.devices_grant_permissions))
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                context.startActivity(intent)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(stringResource(R.string.devices_open_settings))
                        }
                    }
                }
            }

            // About Application
            item {
                SettingsSectionCard(title = stringResource(R.string.settings_about_section)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = PrimaryGreen)
                            Text(
                                text = "${stringResource(R.string.app_name)} v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.titleMedium,
                                color = PrimaryText
                            )
                        }
                        OfflineModeChip()
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.settings_about_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceMint,
                        border = BorderStroke(1.dp, OutlineNeutral)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Target Name: ${BleProtocolConfig.TARGET_DEVICE_NAME}",
                                style = MaterialTheme.typography.labelSmall,
                                color = DarkGreen
                            )
                            Text(
                                text = "Service: ${BleProtocolConfig.SERVICE_UUID}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SecondaryText
                            )
                            Text(
                                text = "RX: ${BleProtocolConfig.RX_CHARACTERISTIC_UUID}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SecondaryText
                            )
                            Text(
                                text = "TX: ${BleProtocolConfig.TX_CHARACTERISTIC_UUID}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SecondaryText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = BackgroundWhite),
        border = BorderStroke(1.dp, OutlineNeutral)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = PrimaryGreen
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}
