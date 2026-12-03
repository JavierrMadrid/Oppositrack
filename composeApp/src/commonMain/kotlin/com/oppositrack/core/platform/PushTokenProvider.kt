package com.oppositrack.core.platform

import com.oppositrack.domain.model.PushTokenInfo

/**
 * Obtiene el token de push nativo del dispositivo.
 *
 * Android usa Firebase Cloud Messaging. iOS devuelve null hasta que se
 * integre APNs/Firebase iOS (pendiente de cuenta Apple).
 */
interface PushTokenProvider {
    suspend fun getToken(): PushTokenInfo?
}

expect fun createPushTokenProvider(): PushTokenProvider
