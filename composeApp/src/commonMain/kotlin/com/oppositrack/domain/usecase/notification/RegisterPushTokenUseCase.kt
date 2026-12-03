package com.oppositrack.domain.usecase.notification

import com.oppositrack.core.platform.PushTokenProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.PushTokenRepository

/**
 * Registra el token del dispositivo actual para el usuario autenticado.
 * Si la plataforma no devuelve token (por ejemplo, iOS sin APNs), no hace nada.
 */
class RegisterPushTokenUseCase(
    private val provider: PushTokenProvider,
    private val repository: PushTokenRepository
) {
    suspend operator fun invoke(): Result<Unit> {
        val token = provider.getToken() ?: return Result.success(Unit)
        return repository.register(token)
    }
}
