package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PushTokenInfo

/**
 * Persistencia de los tokens de notificaciones del usuario actual.
 */
interface PushTokenRepository {
    suspend fun register(token: PushTokenInfo): Result<Unit>
    suspend fun unregister(token: String): Result<Unit>
}
