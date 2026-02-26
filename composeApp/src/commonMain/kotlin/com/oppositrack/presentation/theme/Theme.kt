package com.oppositrack.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Light color scheme for OpposiTrack.
 * Uses light tonal containers so hero cards feel airy, not heavy.
 */
private val LightColorScheme = lightColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = LightPrimaryContainer,       // blue-100 (was dark navy)
    onPrimaryContainer = LightOnPrimaryContainer,   // blue-900 — high contrast

    secondary = Secondary,
    onSecondary = OnSecondary,
    secondaryContainer = LightSecondaryContainer,   // emerald-100
    onSecondaryContainer = LightOnSecondaryContainer,

    tertiary = Success,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF065F46),

    background = Background,
    onBackground = OnBackground,

    surface = Surface,
    onSurface = OnSurface,
    surfaceVariant = Gray100,
    onSurfaceVariant = Gray700,

    error = Error,
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),   // rose-100
    onErrorContainer = Color(0xFF9F1239), // rose-800

    outline = Gray300,
    outlineVariant = Gray200
)

/**
 * Dark color scheme for OpposiTrack.
 * Slate palette: clear delta between surface and background so cards
 * are always visible without heavy elevation or borders.
 */
private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,

    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,

    tertiary = DarkSecondary,
    onTertiary = DarkOnSecondary,
    tertiaryContainer = Color(0xFF064E3B),
    onTertiaryContainer = Color(0xFFA7F3D0),

    background = DarkBackground,
    onBackground = DarkOnBackground,

    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceTint = Color.Transparent,
    surfaceDim = DarkSurfaceDim,
    surfaceBright = DarkSurfaceBright,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,

    error = DarkError,
    onError = Color(0xFF7F1D1D),
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,

    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

/**
 * Main theme for OpposiTrack app.
 *
 * Features:
 * - Material3 design with proper tonal surfaces
 * - True dark mode support (slate-based palette — clear contrast)
 * - Light mode with airy tonal containers (blue-100 / emerald-100)
 * - Electric Blue primary, Mint Green secondary
 *
 * @param darkTheme Whether to use dark theme (follows system by default)
 * @param content The content to be wrapped with the theme
 */
@Composable
fun OpposiTrackTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = Shapes,
        content = content
    )
}
