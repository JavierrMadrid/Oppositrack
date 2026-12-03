package com.oppositrack.domain.usecase.auth

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.repository.AuthRepository

/**
 * Use case for user registration
 */
class RegisterUseCase(
    private val authRepository: AuthRepository
) : ParamsUseCase<RegisterUseCase.Params, User?>() {

    data class Params(
        val email: String,
        val password: String,
        val confirmPassword: String,
        val name: String,
        val role: UserRole,
        val acceptedLegal: Boolean,
        val invitationCode: String? = null
    )

    override suspend fun execute(params: Params): Result<User?> {
        // Validate email
        if (params.email.isBlank() || !params.email.contains("@")) {
            return Result.error(
                IllegalArgumentException("Email no válido"),
                "Por favor, introduce un email válido"
            )
        }

        // Validate name
        if (params.name.isBlank() || params.name.length < 2) {
            return Result.error(
                IllegalArgumentException("Nombre no válido"),
                "El nombre debe tener al menos 2 caracteres"
            )
        }

        // Validate password
        if (params.password.isBlank() || params.password.length < 6) {
            return Result.error(
                IllegalArgumentException("Contraseña no válida"),
                "La contraseña debe tener al menos 6 caracteres"
            )
        }

        // Validate password confirmation
        if (params.password != params.confirmPassword) {
            return Result.error(
                IllegalArgumentException("Las contraseñas no coinciden"),
                "Las contraseñas deben coincidir"
            )
        }

        if (!params.acceptedLegal) {
            return Result.error(
                IllegalArgumentException("Legal no aceptado"),
                "Debes aceptar los términos y la política de privacidad para crear la cuenta"
            )
        }

        val invitationCode = params.invitationCode?.trim()?.uppercase()?.takeIf { it.isNotBlank() }

        if (invitationCode != null) {
            if (params.role != UserRole.CLIENT) {
                return Result.error(
                    IllegalArgumentException("Solo los clientes pueden usar invitaciones"),
                    "Solo los clientes pueden usar un código de invitación"
                )
            }
            if (invitationCode.length != 6 && invitationCode.length != 8) {
                return Result.error(
                    IllegalArgumentException("Código de invitación no válido"),
                    "El código debe tener 6 caracteres (grupo) u 8 (entrenador)"
                )
            }
        }

        return authRepository.register(
            email = params.email,
            password = params.password,
            name = params.name,
            role = params.role,
            acceptedLegal = params.acceptedLegal,
            invitationCode = invitationCode
        )
    }
}
