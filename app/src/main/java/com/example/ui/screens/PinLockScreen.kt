package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.EspMonitorLogo
import com.example.ui.components.OfflineModeChip
import com.example.ui.theme.BackgroundWhite
import com.example.ui.theme.DarkGreen
import com.example.ui.theme.ErrorContainerLight
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutlineNeutral
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.PrimaryText
import com.example.ui.theme.SecondaryText
import com.example.ui.theme.SurfaceMint
import com.example.ui.theme.SurfaceMintHigh

@Composable
fun PinLockScreen(
    pinDigits: String,
    pinError: String?,
    onDigitClick: (Char) -> Unit,
    onBackspaceClick: () -> Unit,
    onClearClick: () -> Unit,
    onUnlockClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canUnlock = pinDigits.length == 4

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundWhite)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .testTag("pin_lock_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            OfflineModeChip()

            Spacer(modifier = Modifier.height(4.dp))

            EspMonitorLogo(size = 68.dp)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.pin_welcome_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = PrimaryText,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.pin_welcome_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText,
                    textAlign = TextAlign.Center
                )
            }

            // Four PIN indicators
            Row(
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .testTag("pin_indicators"),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(4) { index ->
                    val filled = index < pinDigits.length
                    val bgColor by animateColorAsState(
                        targetValue = when {
                            pinError != null -> ErrorContainerLight
                            filled -> SurfaceMintHigh
                            else -> SurfaceMint
                        },
                        label = "pin_box_bg"
                    )
                    val borderColor by animateColorAsState(
                        targetValue = when {
                            pinError != null -> ErrorRed
                            filled -> PrimaryGreen
                            else -> OutlineSubtle
                        },
                        label = "pin_box_border"
                    )
                    val dotSize by animateDpAsState(
                        targetValue = if (filled) 16.dp else 8.dp,
                        animationSpec = spring(),
                        label = "pin_dot_size"
                    )

                    Surface(
                        modifier = Modifier.size(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = bgColor,
                        border = BorderStroke(1.5.dp, borderColor)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(dotSize)
                                    .background(
                                        color = if (filled) PrimaryGreen else OutlineSubtle,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = pinError != null) {
                pinError?.let { errorMsg ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pin_error_banner"),
                        shape = RoundedCornerShape(12.dp),
                        color = ErrorContainerLight,
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = ErrorRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = errorMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed,
                                modifier = Modifier.testTag("pin_error_text")
                            )
                        }
                    }
                }
            }

            // Custom Numeric Keypad (0-9, Clear, Backspace)
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val rows = listOf(
                    listOf('1', '2', '3'),
                    listOf('4', '5', '6'),
                    listOf('7', '8', '9')
                )
                rows.forEach { rowDigits ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowDigits.forEach { digit ->
                            KeypadDigitButton(
                                digit = digit,
                                onClick = { onDigitClick(digit) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Bottom row: Clear, 0, Backspace
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        onClick = onClearClick,
                        enabled = pinDigits.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("pin_clear"),
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceMint,
                        border = BorderStroke(1.dp, OutlineNeutral)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(R.string.pin_clear_button),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (pinDigits.isNotEmpty()) DarkGreen else SecondaryText
                            )
                        }
                    }

                    KeypadDigitButton(
                        digit = '0',
                        onClick = { onDigitClick('0') },
                        modifier = Modifier.weight(1f)
                    )

                    Surface(
                        onClick = onBackspaceClick,
                        enabled = pinDigits.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("pin_backspace"),
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceMint,
                        border = BorderStroke(1.dp, OutlineNeutral)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                contentDescription = stringResource(R.string.pin_backspace_cd),
                                tint = if (pinDigits.isNotEmpty()) PrimaryText else SecondaryText
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Unlock Button
            Button(
                onClick = onUnlockClick,
                enabled = canUnlock,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("pin_unlock_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = Color.White,
                    disabledContainerColor = SurfaceMintHigh,
                    disabledContentColor = SecondaryText
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.LockOpen,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    text = stringResource(R.string.pin_unlock_button),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Text(
                text = stringResource(R.string.pin_demo_note),
                style = MaterialTheme.typography.bodySmall,
                color = SecondaryText,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun KeypadDigitButton(
    digit: Char,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .height(60.dp)
            .minimumInteractiveComponentSize()
            .testTag("pin_key_$digit"),
        shape = RoundedCornerShape(16.dp),
        color = SurfaceMint,
        border = BorderStroke(1.dp, OutlineSubtle),
        shadowElevation = 1.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = digit.toString(),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.headlineMedium,
                color = PrimaryText
            )
        }
    }
}
