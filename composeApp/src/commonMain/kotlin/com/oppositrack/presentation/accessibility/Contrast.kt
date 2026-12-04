package com.oppositrack.presentation.accessibility

import androidx.compose.ui.graphics.Color
import kotlin.math.pow

/**
 * Utilidades de contraste según WCAG 2.2 (1.4.3 / 1.4.11).
 *
 * Vive en `commonMain` y no depende de Android ni de iOS para poder usarse
 * tanto en la app como en los tests de tema.
 */

/**
 * Luminancia relativa de un color (0.0 = negro, 1.0 = blanco).
 *
 * Aplica la transformación sRGB de WCAG 2.2:
 * `c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ^ 2.4`.
 */
fun relativeLuminance(color: Color): Double {
    fun linear(channel: Float): Double {
        val value = channel.toDouble()
        return if (value <= 0.04045) {
            value / 12.92
        } else {
            ((value + 0.055) / 1.055).pow(2.4)
        }
    }

    return 0.2126 * linear(color.red) +
        0.7152 * linear(color.green) +
        0.0722 * linear(color.blue)
}

/**
 * Relación de contraste entre [foreground] y [background] (rango 1..21).
 *
 * 1 significa que ambos colores son idénticos; 21 es blanco sobre negro.
 * Para texto normal se exige >= 4.5; para texto grande y elementos gráficos,
 * >= 3.0.
 */
fun contrastRatio(foreground: Color, background: Color): Double {
    val foregroundLuminance = relativeLuminance(foreground)
    val backgroundLuminance = relativeLuminance(background)
    val lighter = maxOf(foregroundLuminance, backgroundLuminance)
    val darker = minOf(foregroundLuminance, backgroundLuminance)
    return (lighter + 0.05) / (darker + 0.05)
}
