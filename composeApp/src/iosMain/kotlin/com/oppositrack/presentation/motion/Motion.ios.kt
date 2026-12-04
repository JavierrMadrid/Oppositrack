package com.oppositrack.presentation.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIAccessibilityReduceMotionStatusDidChangeNotification

/**
 * iOS: `UIAccessibilityIsReduceMotionEnabled()` devuelve el ajuste
 * «Reducir movimiento» de Ajustes. El aviso
 * `UIAccessibilityReduceMotionStatusDidChangeNotification` mantiene el valor al
 * día si el usuario lo cambia con la app abierta; el observador se elimina al
 * salir de la composición.
 */
@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberReduceMotionEnabled(): Boolean {
    var reduceMotion by remember { mutableStateOf(UIAccessibilityIsReduceMotionEnabled()) }

    DisposableEffect(Unit) {
        // Relee al entrar: el valor pudo cambiar mientras la pantalla no estaba
        // compuesta.
        reduceMotion = UIAccessibilityIsReduceMotionEnabled()

        val observer = NSNotificationCenter.defaultCenter.addObserverForName(
            name = UIAccessibilityReduceMotionStatusDidChangeNotification,
            `object` = null,
            queue = NSOperationQueue.mainQueue,
            usingBlock = { reduceMotion = UIAccessibilityIsReduceMotionEnabled() }
        )

        onDispose { NSNotificationCenter.defaultCenter.removeObserver(observer) }
    }

    return reduceMotion
}
