package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ble.BleConnectionState
import com.example.ble.isBusyTransition
import com.example.ui.theme.DarkGreen
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.SecondaryGreen
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SurfaceMint
import com.example.ui.theme.SurfaceMintHigh

@Composable
fun EspMonitorLogo(
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    containerColor: Color = PrimaryGreen,
    symbolColor: Color = Color.White
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(size * 0.28f),
        color = containerColor,
        shadowElevation = 4.dp
    ) {
        Canvas(
            modifier = Modifier
                .padding(size * 0.18f)
        ) {
            val w = this.size.width
            val h = this.size.height
            val strokeW = w * 0.095f

            // Outer wireless arc
            drawArc(
                color = symbolColor,
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(w * 0.08f, h * 0.04f),
                size = Size(w * 0.84f, h * 0.84f),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
            // Inner wireless arc
            drawArc(
                color = symbolColor.copy(alpha = 0.85f),
                startAngle = 205f,
                sweepAngle = 130f,
                useCenter = false,
                topLeft = Offset(w * 0.24f, h * 0.20f),
                size = Size(w * 0.52f, h * 0.52f),
                style = Stroke(width = strokeW * 0.9f, cap = StrokeCap.Round)
            )

            // Precision measurement pulse line
            val pulsePath = Path().apply {
                moveTo(0f, h * 0.72f)
                lineTo(w * 0.28f, h * 0.72f)
                lineTo(w * 0.42f, h * 0.45f)
                lineTo(w * 0.58f, h * 0.92f)
                lineTo(w * 0.72f, h * 0.72f)
                lineTo(w, h * 0.72f)
            }
            drawPath(
                path = pulsePath,
                color = symbolColor,
                style = Stroke(
                    width = strokeW,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

@Composable
fun OfflineModeChip(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = SurfaceMint,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = PrimaryGreen,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = stringResource(R.string.offline_badge_label),
                style = MaterialTheme.typography.labelMedium,
                color = DarkGreen
            )
        }
    }
}

@Composable
fun ConnectionStatusBadge(
    connectionState: BleConnectionState,
    modifier: Modifier = Modifier
) {
    val (bg, contentColor, icon, label) = when (connectionState) {
        BleConnectionState.CONNECTED -> Quad(
            SurfaceMintHigh,
            DarkGreen,
            Icons.Rounded.BluetoothConnected,
            "Connected"
        )
        BleConnectionState.CONNECTING -> Quad(
            SurfaceMint,
            PrimaryGreen,
            Icons.Rounded.BluetoothSearching,
            "Connecting…"
        )
        BleConnectionState.DISCOVERING_SERVICES -> Quad(
            SurfaceMint,
            PrimaryGreen,
            Icons.Rounded.BluetoothSearching,
            "Discovering…"
        )
        BleConnectionState.ENABLING_NOTIFICATIONS -> Quad(
            SurfaceMint,
            PrimaryGreen,
            Icons.Rounded.BluetoothSearching,
            "Subscribing…"
        )
        BleConnectionState.SYNCHRONIZING -> Quad(
            SurfaceMint,
            PrimaryGreen,
            Icons.Rounded.BluetoothSearching,
            "Syncing…"
        )
        BleConnectionState.RECONNECTING -> Quad(
            SurfaceMint,
            PrimaryGreen,
            Icons.Rounded.BluetoothSearching,
            "Reconnecting…"
        )
        BleConnectionState.DISCONNECTED -> Quad(
            Color(0xFFF1F5F9),
            SecondaryText,
            Icons.Rounded.BluetoothDisabled,
            "Disconnected"
        )
    }

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (connectionState == BleConnectionState.CONNECTED) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(SecondaryGreen, CircleShape)
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor
            )
        }
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

fun formatBleStateLabel(state: BleConnectionState): String {
    return when {
        state == BleConnectionState.CONNECTED -> "Connected"
        state == BleConnectionState.DISCONNECTED -> "Disconnected"
        state.isBusyTransition -> state.name.lowercase().replace('_', ' ')
            .replaceFirstChar { it.uppercase() }
        else -> "Disconnected"
    }
}
