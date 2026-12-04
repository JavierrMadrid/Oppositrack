package com.oppositrack.presentation.util

import androidx.compose.runtime.Composable

/**
 * En iOS no se intercepta el gesto nativo de volver. El editor siempre tiene
 * su botón de volver en la barra superior.
 */
@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // No-op intencionado.
}
