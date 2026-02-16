package com.oppositrack.domain.usecase.auth

import com.oppositrack.core.domain.NoParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.User
import com.oppositrack.domain.repository.AuthRepository
import com.oppositrack.domain.repository.UserRepository

/**
 * Use case to get the current authenticated user
 *
 * Obtiene el ID del usuario desde AuthRepository (sesión),
 * y luego los datos completos desde UserRepository.
 * UserRepository usa cache con TTL de 2 minutos para optimizar rendimiento.
 */
class GetCurrentUserUseCase(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) : NoParamsUseCase<User?>() {

    override suspend fun execute(): Result<User?> {
        // Obtener ID del usuario desde la sesión de autenticación
        val userId = authRepository.getCurrentUserId()
            ?: return Result.success(null)

        // Obtener datos del usuario (con cache de 2 minutos)
        return userRepository.getUserById(userId)
    }
}
