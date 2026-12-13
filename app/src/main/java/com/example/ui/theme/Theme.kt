package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LensLinkDarkColorScheme = darkColorScheme(
    primary = CyanHud,
    onPrimary = ObsidianBg,
    primaryContainer = ObsidianElevated,
    onPrimaryContainer = CyanHud,
    secondary = EmeraldHud,
    onSecondary = ObsidianBg,
    secondaryContainer = ObsidianCard,
    onSecondaryContainer = EmeraldHud,
    tertiary = AmberHud,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = MistText,
    surface = ObsidianSurface,
    onSurface = MistText,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = SlateMuted,
    outline = HudBorder,
    error = CoralAlert,
    onError = ObsidianBg
)

val LensLinkShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LensLinkTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LensLinkDarkColorScheme,
        typography = Typography,
        shapes = LensLinkShapes,
        content = content
    )
}
