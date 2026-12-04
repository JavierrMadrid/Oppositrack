package com.oppositrack.presentation.motion

import androidx.compose.runtime.Composable

/**
 * V-07 · movimiento de la app.
 *
 * Todas las animaciones de interfaz comparten estas duraciones (dentro de la
 * franja de 200-300 ms que pide el diseño) y respetan el ajuste de
 * accesibilidad del sistema para reducir el movimiento.
 */

/** Duración del cambio de pestaña (240 ms). */
const val TabTransitionMillis = 240

/** Duración del gesto de éxito al completar una sesión (260 ms). */
const val CompletionMillis = 260

/**
 * Duración efectiva de una animación.
 *
 * Con «reducir movimiento» activo en el sistema la duración es 0: el cambio se
 * aplica de inmediato, sin transición.
 */
fun motionDurationMillis(baseMillis: Int, reduceMotion: Boolean): Int =
    if (reduceMotion) 0 else baseMillis

/**
 * Dirección del deslizamiento entre dos pestañas según su posición en la barra:
 * +1 si la nueva está a la derecha, -1 si está a la izquierda y 0 si es la misma.
 */
fun tabSlideDirection(fromIndex: Int, toIndex: Int): Int =
    (toIndex - fromIndex).coerceIn(-1, 1)

/**
 * Indica si el sistema pide reducir el movimiento (ajuste de accesibilidad).
 *
 * - Android: lee la escala de animaciones del sistema y se mantiene al día
 *   con un observador de ajustes.
 * - iOS: lee `UIAccessibilityIsReduceMotionEnabled()` y observa el aviso de
 *   cambio de estado.
 */
@Composable
expect fun rememberReduceMotionEnabled(): Boolean
