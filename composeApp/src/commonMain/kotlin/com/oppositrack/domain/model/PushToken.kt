package com.oppositrack.domain.model

/**
 * Plataforma que emitió el token de notificaciones.
 */
enum class PushPlatform {
    ANDROID,
    IOS
}

/**
 * Token de notificaciones push de este dispositivo.
 */
data class PushTokenInfo(
    val token: String,
    val platform: PushPlatform
)
