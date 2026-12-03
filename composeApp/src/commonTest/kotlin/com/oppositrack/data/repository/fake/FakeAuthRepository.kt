package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.repository.AuthRepository

/**
 * Fake mínimo de AuthRepository para tests de casos de uso que resuelven al
 * usuario actual. Solo implementa la sesión: el perfil lo resuelve
 * FakeUserRepository a través de GetCurrentUserUseCase.
 */
class FakeAuthRepository(private val currentUserId: String?) : AuthRepository {

    override suspend fun login(email: String, password: String): Result<User> =
        Result.error(UnsupportedOperationException("No usado en el test"), "No implementado")

    override suspend fun register(
        email: String,
        password: String,
        name: String,
        role: UserRole,
        acceptedLegal: Boolean,
        invitationCode: String?
    ): Result<User?> =
        Result.error(UnsupportedOperationException("No usado en el test"), "No implementado")

    override suspend fun logout(): Result<Unit> = Result.success(Unit)

    override suspend fun getCurrentUser(): Result<User?> = Result.success(null)

    override suspend fun getCurrentUserId(): String? = currentUserId

    override suspend fun isAuthenticated(): Boolean = currentUserId != null

    override suspend fun hasAcceptedLegalConsent(): Boolean = true

    override suspend fun acceptLegalConsent(): Result<Unit> = Result.success(Unit)

    override suspend fun resetPassword(email: String): Result<Unit> = Result.success(Unit)

    override suspend fun updatePassword(oldPassword: String, newPassword: String): Result<Unit> =
        Result.success(Unit)

    override suspend fun signInWithGoogle(): Result<User> =
        Result.error(UnsupportedOperationException("No usado en el test"), "No implementado")
}
