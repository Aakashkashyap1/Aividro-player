package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AividroDarkScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianCanvas,
    primaryContainer = CyanContainer,
    onPrimaryContainer = CyanSoft,
    secondary = SignalAmber,
    onSecondary = ObsidianCanvas,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = SignalAmber,
    tertiary = LiveEmerald,
    onTertiary = ObsidianCanvas,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = LiveEmerald,
    background = ObsidianCanvas,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateElevated,
    surfaceContainerHigh = SlateHigh,
    outline = SlateOutline,
    outlineVariant = SlateOutlineSubtle,
    error = AlertCoral,
    onError = ObsidianCanvas,
    errorContainer = CoralContainer,
    onErrorContainer = AlertCoral
)

val AividroShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AividroTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AividroDarkScheme,
        typography = AividroTypography,
        shapes = AividroShapes,
        content = content
    )
}
