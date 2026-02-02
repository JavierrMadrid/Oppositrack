package com.oppositrack.data.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.repository.AuthRepository
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock

/**
 * Mock implementation of AuthRepository for testing without a real backend
 * This will be replaced with a real implementation using Supabase or Firebase
 */
class MockAuthRepository : AuthRepository {

    private var currentUser: User? = null

    // Mock users database
    private val mockUsers = mutableMapOf(
        "client@test.com" to MockUserData(
            email = "client@test.com",
            password = "123456",
            name = "Juan Cliente",
            role = UserRole.CLIENT
        ),
        "trainer@test.com" to MockUserData(
            email = "trainer@test.com",
            password = "123456",
            name = "María Entrenadora",
            role = UserRole.TRAINER
        )
    )

    override suspend fun login(email: String, password: String): Result<User> {
        delay(500) // Simulate network delay

        val mockUser = mockUsers[email.lowercase()]

        return if (mockUser != null && mockUser.password == password) {
            val user = mockUser.toUser()
            currentUser = user
            Result.success(user)
        } else {
            Result.error(
                Exception("Credenciales incorrectas"),
                "Email o contraseña incorrectos"
            )
        }
    }

    override suspend fun register(
        email: String,
        password: String,
        name: String,
        role: UserRole
    ): Result<User> {
        delay(500) // Simulate network delay

        if (mockUsers.containsKey(email.lowercase())) {
            return Result.error(
                Exception("Usuario ya existe"),
                "Ya existe una cuenta con este email"
            )
        }

        val mockUserData = MockUserData(
            email = email,
            password = password,
            name = name,
            role = role
        )

        mockUsers[email.lowercase()] = mockUserData
        val user = mockUserData.toUser()
        currentUser = user

        return Result.success(user)
    }

    override suspend fun logout(): Result<Unit> {
        delay(300)
        currentUser = null
        return Result.success(Unit)
    }

    override suspend fun getCurrentUser(): Result<User?> {
        delay(100)
        return Result.success(currentUser)
    }

    override suspend fun isAuthenticated(): Boolean {
        return currentUser != null
    }

    override suspend fun resetPassword(email: String): Result<Unit> {
        delay(500)
        return if (mockUsers.containsKey(email.lowercase())) {
            Result.success(Unit)
        } else {
            Result.error(
                Exception("Usuario no encontrado"),
                "No existe una cuenta con este email"
            )
        }
    }

    override suspend fun updatePassword(oldPassword: String, newPassword: String): Result<Unit> {
        delay(500)
        val user = currentUser ?: return Result.error(
            Exception("No autenticado"),
            "Debes iniciar sesión primero"
        )

        val mockUser = mockUsers[user.email.lowercase()] ?: return Result.error(
            Exception("Usuario no encontrado")
        )

        return if (mockUser.password == oldPassword) {
            mockUsers[user.email.lowercase()] = mockUser.copy(password = newPassword)
            Result.success(Unit)
        } else {
            Result.error(
                Exception("Contraseña incorrecta"),
                "La contraseña actual es incorrecta"
            )
        }
    }

    private data class MockUserData(
        val email: String,
        val password: String,
        val name: String,
        val role: UserRole
    ) {
        fun toUser() = User(
            id = email.hashCode().toString(),
            email = email,
            name = name,
            role = role,
            subscriptionType = if (role == UserRole.TRAINER) SubscriptionType.TRAINER_BASIC else SubscriptionType.FREE,
            profileImageUrl = null,
            phoneNumber = null,
            createdAt = Clock.System.now(),
            updatedAt = Clock.System.now(),
            subscriptionExpiresAt = null
        )
    }
}
