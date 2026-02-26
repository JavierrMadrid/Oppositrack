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
    primaryContainer = PrimaryVariant,
    onPrimaryContainer = OnPrimary,

    secondary = Secondary,
    onSecondary = OnSecondary,
    secondaryContainer = SecondaryVariant,
    onSecondaryContainer = OnSecondary,

    tertiary = Success,  // Green for approved/success
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),  // Light green background
    onTertiaryContainer = Color(0xFF065F46),  // Dark green text

    background = Background,
    onBackground = OnBackground,

    surface = Surface,
    onSurface = OnSurface,
    surfaceVariant = Gray100,
    onSurfaceVariant = Gray700,

    error = Error,
    onError = Color.White,

    outline = Gray300,
    outlineVariant = Gray200
)

/**
 * Dark color scheme for OpposiTrack
 * Currently using the same as light - can be customized later
 */
private val DarkColorScheme = darkColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = PrimaryVariant,
    onPrimaryContainer = OnPrimary,

    secondary = Secondary,
    onSecondary = OnSecondary,
    secondaryContainer = SecondaryVariant,
    onSecondaryContainer = OnSecondary,

    tertiary = Success,  // Green for approved/success
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),  // Light green background
    onTertiaryContainer = Color(0xFF065F46),  // Dark green text

    background = Gray900,
    onBackground = Gray100,

    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceTint = Color.Transparent,

    error = Error,
    onError = Color.White,

    outline = Gray600,
    outlineVariant = Gray700
)

/**
 * Main theme for OpposiTrack app
 *
 * Features:
 * - Modern Material3 design
 * - Light/Dark mode support
 * - Custom color palette with Electric Blue primary and Mint Green secondary
 * - Rounded shapes for modern feel
 * - Material3 typography
 *
 * @param darkTheme Whether to use dark theme (follows system by default)
 * @param content The content to be wrapped with the theme
 */
@Composable
fun OpposiTrackTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        DarkColorScheme
    } else {
        LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = Shapes,
        content = content
    )
}
