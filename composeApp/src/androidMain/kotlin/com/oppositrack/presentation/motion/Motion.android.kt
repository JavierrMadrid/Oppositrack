package com.oppositrack.presentation.motion

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Claves de `Settings.Global` que controlan las animaciones del sistema. */
private val AnimationScaleKeys = listOf(
    Settings.Global.ANIMATOR_DURATION_SCALE,
    Settings.Global.TRANSITION_ANIMATION_SCALE,
    Settings.Global.WINDOW_ANIMATION_SCALE
)

/**
 * Lee la escala de animaciones del sistema.
 *
 * Android expone tres escalas: animaciones de vistas, transiciones de ventana y
 * transiciones de actividad. La opción de accesibilidad «Quitar animaciones»
 * pone las tres a 0. Se considera que el usuario pide reducir el movimiento
 * cuando la escala de animaciones es 0 o cuando lo son las dos de transición.
 */
private fun ContentResolver.isReduceMotionEnabled(): Boolean {
    val resolver = this
    fun scaleOf(key: String): Float = try {
        Settings.Global.getFloat(resolver, key)
    } catch (_: Settings.SettingNotFoundException) {
        // Sin valor guardado el sistema usa 1 (animaciones activas).
        1f
    }

    val animatorScale = scaleOf(Settings.Global.ANIMATOR_DURATION_SCALE)
    if (animatorScale == 0f) return true

    val transitionScale = scaleOf(Settings.Global.TRANSITION_ANIMATION_SCALE)
    val windowScale = scaleOf(Settings.Global.WINDOW_ANIMATION_SCALE)
    return transitionScale == 0f && windowScale == 0f
}

/**
 * Android: el ajuste vive en `Settings.Global`, así que se registra un
 * observador de contenido para reaccionar si el usuario lo cambia mientras la
 * app está abierta y se da de baja al salir de la composición.
 */
@Composable
actual fun rememberReduceMotionEnabled(): Boolean {
    val resolver = LocalContext.current.contentResolver
    var reduceMotion by remember { mutableStateOf(resolver.isReduceMotionEnabled()) }

    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduceMotion = resolver.isReduceMotionEnabled()
            }
        }
        AnimationScaleKeys.forEach { key ->
            resolver.registerContentObserver(Settings.Global.getUriFor(key), false, observer)
        }
        onDispose { resolver.unregisterContentObserver(observer) }
    }

    return reduceMotion
}
