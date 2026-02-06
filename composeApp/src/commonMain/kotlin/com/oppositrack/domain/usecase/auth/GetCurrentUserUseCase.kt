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
 * y luego los datos completos y frescos desde UserRepository (base de datos).
 * Esto garantiza que siempre se devuelven datos actualizados.
 */
class GetCurrentUserUseCase(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) : NoParamsUseCase<User?>() {

    override suspend fun execute(): Result<User?> {
        // Obtener ID del usuario desde la sesión de autenticación
        val userId = authRepository.getCurrentUserId()
            ?: return Result.success(null)

        // Obtener datos frescos desde UserRepository
        return userRepository.getUserById(userId)
    }
}
