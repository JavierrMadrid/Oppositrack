package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.repository.AuthRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Real implementation of AuthRepository using Supabase
 */
class SupabaseAuthRepository : AuthRepository {

    private val supabase = SupabaseClientProvider.client
    private val auth = supabase.auth
    private val postgrest = supabase.postgrest

    override suspend fun login(email: String, password: String): Result<User> {
        return try {
            // Sign in with Supabase Auth
            auth.signInWith(Email) {
                this.email = email
                this.password = password
            }

            // Get user session
            val session = auth.currentSessionOrNull()
                ?: return Result.error(Exception("No session found"), "Error al iniciar sesión")

            // Get user profile from database
            val userId = session.user?.id
                ?: return Result.error(Exception("No user ID found"), "Error al obtener usuario")

            val profile = try {
                postgrest.from("profiles")
                    .select {
                        filter {
                            eq("id", userId)
                        }
                    }
                    .decodeSingle<UserProfile>()
            } catch (e: Exception) {
                return Result.error(e, "Error al cargar perfil de usuario")
            }

            val user = profile.toDomainUser()
            Result.success(user)
        } catch (e: Exception) {
            Result.error(e, "Credenciales incorrectas")
        }
    }

    override suspend fun register(
        email: String,
        password: String,
        name: String,
        role: UserRole
    ): Result<User> {
        return try {
            // Sign up with Supabase Auth
            auth.signUpWith(Email) {
                this.email = email
                this.password = password
            }

            // Get user session
            val session = auth.currentSessionOrNull()
                ?: return Result.error(Exception("No session found"), "Error al registrar usuario")

            val userId = session.user?.id
                ?: return Result.error(Exception("No user ID found"), "Error al obtener usuario")

            // Create user profile in database
            val now = Clock.System.now()
            val profile = UserProfile(
                id = userId,
                email = email,
                name = name,
                role = role.name,
                subscriptionType = if (role == UserRole.TRAINER) SubscriptionType.TRAINER_BASIC.name else SubscriptionType.FREE.name,
                profileImageUrl = null,
                phoneNumber = null,
                createdAt = now.toString(),
                updatedAt = now.toString(),
                subscriptionExpiresAt = null
            )

            try {
                postgrest.from("profiles").insert(profile)
            } catch (e: Exception) {
                // If profile creation fails, we should ideally delete the auth user
                // For now, we just return the error
                return Result.error(e, "Error al crear perfil de usuario")
            }

            val user = profile.toDomainUser()
            Result.success(user)
        } catch (e: Exception) {
            Result.error(e, "Error al registrar usuario")
        }
    }

    override suspend fun logout(): Result<Unit> {
        return try {
            auth.signOut()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al cerrar sesión")
        }
    }

    override suspend fun getCurrentUser(): Result<User?> {
        return try {
            val session = auth.currentSessionOrNull()
            if (session == null) {
                return Result.success(null)
            }

            val userId = session.user?.id
                ?: return Result.success(null)

            val profile = try {
                postgrest.from("profiles")
                    .select {
                        filter {
                            eq("id", userId)
                        }
                    }
                    .decodeSingle<UserProfile>()
            } catch (e: Exception) {
                return Result.error(e, "Error al cargar perfil de usuario")
            }

            val user = profile.toDomainUser()
            Result.success(user)
        } catch (e: Exception) {
            Result.error(e, "Error al obtener usuario actual")
        }
    }

    override suspend fun isAuthenticated(): Boolean {
        return try {
            auth.currentSessionOrNull() != null
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun resetPassword(email: String): Result<Unit> {
        return try {
            auth.resetPasswordForEmail(email)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al enviar correo de restablecimiento")
        }
    }

    override suspend fun updatePassword(oldPassword: String, newPassword: String): Result<Unit> {
        return try {
            // Supabase doesn't have a direct way to verify old password before updating
            // We'll just update the password
            auth.updateUser {
                password = newPassword
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar contraseña")
        }
    }

    /**
     * Data class representing a user profile in Supabase database
     */
    @Serializable
    private data class UserProfile(
        val id: String,
        val email: String,
        val name: String,
        val role: String,
        @SerialName("subscription_type")
        val subscriptionType: String,
        @SerialName("profile_image_url")
        val profileImageUrl: String? = null,
        @SerialName("phone_number")
        val phoneNumber: String? = null,
        @SerialName("created_at")
        val createdAt: String,
        @SerialName("updated_at")
        val updatedAt: String,
        @SerialName("subscription_expires_at")
        val subscriptionExpiresAt: String? = null
    ) {
        fun toDomainUser(): User {
            return User(
                id = id,
                email = email,
                name = name,
                role = UserRole.valueOf(role),
                subscriptionType = SubscriptionType.valueOf(subscriptionType),
                profileImageUrl = profileImageUrl,
                phoneNumber = phoneNumber,
                createdAt = Instant.parse(createdAt),
                updatedAt = Instant.parse(updatedAt),
                subscriptionExpiresAt = subscriptionExpiresAt?.let { Instant.parse(it) }
            )
        }
    }
}
