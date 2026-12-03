package com.oppositrack.domain.usecase.notification

import com.oppositrack.core.platform.PushTokenProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.PushTokenRepository

/**
 * Elimina el token del dispositivo actual antes de cerrar sesión.
 */
class UnregisterPushTokenUseCase(
    private val provider: PushTokenProvider,
    private val repository: PushTokenRepository
) {
    suspend operator fun invoke(): Result<Unit> {
        val token = provider.getToken() ?: return Result.success(Unit)
        return repository.unregister(token.token)
    }
}
