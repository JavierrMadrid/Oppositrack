package com.oppositrack.core.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Configuración del deep link de autenticación.
 *
 * El scheme coincide con el applicationId de Android y el bundle ID de iOS.
 * Debe estar registrado en Supabase → Auth → URL Configuration:
 * `com.oppositrack.app://auth-callback`.
 */
object AuthDeepLink {
    const val SCHEME = "com.oppositrack.app"
    const val HOST = "auth-callback"
    const val URL = "$SCHEME://$HOST"
}

/**
 * Resultado del último deep link de autenticación procesado.
 *
 * Supabase importa la sesión desde el enlace; la UI observa este estado para
 * salir de Login si la app ya estaba abierta. Se consume después de navegar.
 */
object AuthDeepLinkEvents {
    private val _result = MutableStateFlow<Boolean?>(null)
    val result: StateFlow<Boolean?> = _result.asStateFlow()

    fun notifyResult(success: Boolean) {
        _result.value = success
    }

    fun consume() {
        _result.value = null
    }
}
