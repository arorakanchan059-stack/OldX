package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ColorErrorDark = Color(0xFF7F1D1D)

private val LightColorScheme = lightColorScheme(
    primary = RoyalIndigo,
    onPrimary = PureWhite,
    primaryContainer = IndigoContainer,
    onPrimaryContainer = OnIndigoContainer,
    secondary = SunsetOrange,
    onSecondary = PureWhite,
    secondaryContainer = SunsetContainer,
    onSecondaryContainer = OnSunsetContainer,
    tertiary = MintEmerald,
    onTertiary = PureWhite,
    tertiaryContainer = MintContainer,
    onTertiaryContainer = OnMintContainer,
    background = CoolCanvas,
    onBackground = InkDark,
    surface = PureWhite,
    onSurface = InkDark,
    surfaceVariant = SoftLavenderSurface,
    onSurfaceVariant = InkMuted,
    outline = OutlineIndigo,
    outlineVariant = OutlineSubtle,
    error = RejectedCrimson,
    onError = PureWhite,
    errorContainer = RejectedCrimsonBg,
    onErrorContainer = ColorErrorDark
)

private val DarkColorScheme = darkColorScheme(
    primary = IndigoDarkPrimary,
    onPrimary = OnIndigoDarkPrimary,
    primaryContainer = IndigoDarkContainer,
    onPrimaryContainer = OnIndigoDarkContainer,
    secondary = SunsetDark,
    onSecondary = OnSunsetDark,
    secondaryContainer = SunsetDarkContainer,
    onSecondaryContainer = OnSunsetDarkContainer,
    tertiary = MintDark,
    onTertiary = OnMintDark,
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkInkMuted,
    outline = DarkOutline,
    outlineVariant = DarkSurfaceHigh,
    error = RejectedCrimson,
    onError = PureWhite
)

val OldXShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun OldXTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = OldXTypography,
        shapes = OldXShapes,
        content = content
    )
}
