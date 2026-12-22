package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SonicDarkColorScheme = darkColorScheme(
    primary = SonicCyan,
    onPrimary = SonicObsidian,
    primaryContainer = SonicSurfaceElevated,
    onPrimaryContainer = SonicCyan,
    secondary = SonicBlue,
    onSecondary = SonicIceWhite,
    secondaryContainer = SonicSurfaceHigh,
    onSecondaryContainer = SonicBlueLight,
    tertiary = SonicEmerald,
    onTertiary = SonicObsidian,
    background = SonicObsidian,
    onBackground = SonicIceWhite,
    surface = SonicDeepNavy,
    onSurface = SonicIceWhite,
    surfaceVariant = SonicSurface,
    onSurfaceVariant = SonicMutedText,
    surfaceContainerLowest = SonicObsidian,
    surfaceContainerLow = SonicDeepNavy,
    surfaceContainer = SonicSurface,
    surfaceContainerHigh = SonicSurfaceElevated,
    surfaceContainerHighest = SonicSurfaceHigh,
    outline = SonicBorder,
    outlineVariant = SonicBorder.copy(alpha = 0.55f),
    error = SonicCoral,
    onError = SonicObsidian
)

val SonicShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SonicAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SonicDarkColorScheme,
        typography = SonicTypography,
        shapes = SonicShapes,
        content = content
    )
}
