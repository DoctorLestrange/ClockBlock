package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.example.domain.AppThemeMode

private val DarkGraphiteColorScheme = darkColorScheme(
    primary = GraphitePrimary,
    onPrimary = GraphiteOnPrimary,
    primaryContainer = GraphiteSurfaceHigh,
    onPrimaryContainer = GraphiteOnSurface,
    secondary = GraphiteFocusAccent,
    onSecondary = GraphiteBackground,
    secondaryContainer = GraphiteSurfaceHigh,
    onSecondaryContainer = GraphiteOnSurface,
    tertiary = GraphiteBreakAccent,
    onTertiary = GraphiteBackground,
    tertiaryContainer = GraphiteSurfaceHigh,
    onTertiaryContainer = GraphiteOnSurface,
    background = GraphiteBackground,
    onBackground = GraphiteOnSurface,
    surface = GraphiteSurface,
    onSurface = GraphiteOnSurface,
    surfaceVariant = GraphiteSurfaceContainer,
    onSurfaceVariant = GraphiteOnSurfaceMuted,
    surfaceContainerLowest = GraphiteSurfaceLowest,
    surfaceContainerLow = GraphiteSurfaceLow,
    surfaceContainer = GraphiteSurfaceContainer,
    surfaceContainerHigh = GraphiteSurfaceHigh,
    surfaceContainerHighest = GraphiteSurfaceHighest,
    outline = GraphiteOutline,
    outlineVariant = GraphiteOutlineVariant,
    error = GraphiteError,
    onError = GraphiteBackground
)

private val LightPaperColorScheme = lightColorScheme(
    primary = PaperPrimary,
    onPrimary = PaperOnPrimary,
    primaryContainer = PaperSurfaceHigh,
    onPrimaryContainer = PaperOnSurface,
    secondary = PaperFocusAccent,
    onSecondary = PaperBackground,
    secondaryContainer = PaperSurfaceHigh,
    onSecondaryContainer = PaperOnSurface,
    tertiary = PaperBreakAccent,
    onTertiary = PaperBackground,
    tertiaryContainer = PaperSurfaceHigh,
    onTertiaryContainer = PaperOnSurface,
    background = PaperBackground,
    onBackground = PaperOnSurface,
    surface = PaperSurface,
    onSurface = PaperOnSurface,
    surfaceVariant = PaperSurfaceContainer,
    onSurfaceVariant = PaperOnSurfaceMuted,
    surfaceContainerLowest = PaperSurfaceLowest,
    surfaceContainerLow = PaperSurfaceLow,
    surfaceContainer = PaperSurfaceContainer,
    surfaceContainerHigh = PaperSurfaceHigh,
    surfaceContainerHighest = PaperSurfaceHighest,
    outline = PaperOutline,
    outlineVariant = PaperOutlineVariant,
    error = PaperError,
    onError = PaperBackground
)

private val ClockBlockShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ClockBlockTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK_GRAPHITE,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        AppThemeMode.DARK_GRAPHITE -> DarkGraphiteColorScheme
        AppThemeMode.LIGHT_PAPER -> LightPaperColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ClockBlockTypography,
        shapes = ClockBlockShapes,
        content = content
    )
}
