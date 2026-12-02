package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val EspLightColorScheme = lightColorScheme(
    primary = PrimaryGreen,
    onPrimary = Color.White,
    primaryContainer = SurfaceMintHigh,
    onPrimaryContainer = DarkGreen,
    secondary = SecondaryGreen,
    onSecondary = Color.White,
    secondaryContainer = SurfaceMint,
    onSecondaryContainer = DarkGreen,
    tertiary = DarkGreen,
    onTertiary = Color.White,
    background = BackgroundWhite,
    onBackground = PrimaryText,
    surface = SurfaceMint,
    onSurface = PrimaryText,
    surfaceVariant = SurfaceMint,
    onSurfaceVariant = SecondaryText,
    surfaceContainerLowest = BackgroundWhite,
    surfaceContainerLow = SurfaceMint,
    surfaceContainer = SurfaceMint,
    surfaceContainerHigh = SurfaceMintHigh,
    outline = OutlineSubtle,
    outlineVariant = OutlineNeutral,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = ErrorRed
)

val EspShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun EspMonitorTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = EspLightColorScheme,
        typography = EspTypography,
        shapes = EspShapes,
        content = content
    )
}
