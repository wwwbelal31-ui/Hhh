package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val ZakiDarkColorScheme = darkColorScheme(
    primary = ZakiCyan,
    onPrimary = ObsidianBg,
    primaryContainer = ZakiCyanContainer,
    onPrimaryContainer = ZakiCyan,
    secondary = ZakiAmber,
    onSecondary = ObsidianBg,
    secondaryContainer = ZakiAmberContainer,
    onSecondaryContainer = ZakiAmber,
    tertiary = ZakiBlueAccent,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = IvoryText,
    surface = MidnightSurface,
    onSurface = IvoryText,
    surfaceVariant = MidnightSurfaceVariant,
    onSurfaceVariant = MutedSlateText,
    surfaceContainerHigh = MidnightElevated,
    outline = SubtleOutline,
    error = ZakiCoral,
    onError = ObsidianBg,
    errorContainer = ZakiCoralContainer,
    onErrorContainer = ZakiCoral
)

private val ZakiShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ZakiTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = ZakiDarkColorScheme,
            typography = ZakiTypography,
            shapes = ZakiShapes,
            content = content
        )
    }
}
