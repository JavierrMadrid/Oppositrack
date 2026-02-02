package com.oppositrack.domain.usecase.auth

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.User
import com.oppositrack.domain.repository.AuthRepository

/**
 * Use case for user login
 */
class LoginUseCase(
    private val authRepository: AuthRepository
) : ParamsUseCase<LoginUseCase.Params, User>() {

    data class Params(
        val email: String,
        val password: String
    )

    override suspend fun execute(params: Params): Result<User> {
        // Validate input
        if (params.email.isBlank() || !params.email.contains("@")) {
            return Result.error(
                IllegalArgumentException("Email no válido"),
                "Por favor, introduce un email válido"
            )
        }

        if (params.password.isBlank() || params.password.length < 6) {
            return Result.error(
                IllegalArgumentException("Contraseña no válida"),
                "La contraseña debe tener al menos 6 caracteres"
            )
        }

        return authRepository.login(params.email, params.password)
    }
}
