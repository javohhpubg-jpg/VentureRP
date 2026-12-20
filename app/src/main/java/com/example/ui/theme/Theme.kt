package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VentureDarkColorScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = DarkOnWhite,
    primaryContainer = DarkSurfaceHighest,
    onPrimaryContainer = PureWhite,
    secondary = SoftWhite,
    onSecondary = DarkOnWhite,
    secondaryContainer = DarkSurfaceElevated,
    onSecondaryContainer = SoftWhite,
    tertiary = MutedGray,
    onTertiary = DarkOnWhite,
    background = DarkBackground,
    onBackground = SoftWhite,
    surface = DarkSurface,
    onSurface = SoftWhite,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = MutedGray,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceElevated,
    surfaceContainerHigh = DarkSurfaceHighest,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkBorder,
    outlineVariant = DarkBorderSubtle,
    error = PureWhite,
    onError = DarkOnWhite,
    errorContainer = ErrorSurface,
    onErrorContainer = SoftWhite
)

private val VentureShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun VentureRPTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VentureDarkColorScheme,
        typography = VentureTypography,
        shapes = VentureShapes,
        content = content
    )
}
