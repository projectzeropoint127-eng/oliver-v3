package com.example.oliver.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val OliverDarkColorScheme = darkColorScheme(
    primary = OliverCyan,
    onPrimary = StudioObsidian,
    primaryContainer = StudioSlateElevated,
    onPrimaryContainer = OliverCyan,
    secondary = OliverIndigo,
    onSecondary = StudioObsidian,
    secondaryContainer = StudioBorder,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = OliverEmerald,
    background = StudioObsidian,
    onBackground = TextPrimaryDark,
    surface = StudioSlate,
    onSurface = TextPrimaryDark,
    surfaceVariant = StudioSlateElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = StudioBorder,
    error = OliverRose
)

private val OliverLightColorScheme = lightColorScheme(
    primary = OliverCyanDim,
    onPrimary = LightSurface,
    primaryContainer = LightSurfaceVariant,
    onPrimaryContainer = TextPrimaryLight,
    secondary = OliverIndigo,
    onSecondary = LightSurface,
    background = LightBackground,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    error = OliverRose
)

val OliverShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun OliverTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) OliverDarkColorScheme else OliverLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = OliverTypography,
        shapes = OliverShapes,
        content = content
    )
}
