package com.oppositrack.data.repository

import com.oppositrack.core.data.AppCacheManager
import com.oppositrack.core.data.CacheKeys
import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.repository.AuthRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Production implementation of AuthRepository using Supabase + AppCacheManager.
 *
 * Cache strategy:
 *  - Cache-first: serve current user from L1/L2 if younger than TTL_10MIN.
 *  - Network: fetch on cache miss / expiry.
 *  - Offline-first: on network error, fall back to stale cached user.
 *  - Invalidation: on logout / profile updates.
 */
class SupabaseAuthRepositoryImp(
    private val cache: AppCacheManager
) : AuthRepository {

    private val supabase = SupabaseClientProvider.client
    private val auth = supabase.auth
    private val postgrest = supabase.postgrest

    override suspend fun login(email: String, password: String): Result<User> {
        return try {
            auth.signInWith(Email) {
                this.email = email
                this.password = password
            }

            val session = auth.currentSessionOrNull()
                ?: return Result.error(Exception("No session found"), "Error al iniciar sesión")
            val userId = session.user?.id
                ?: return Result.error(Exception("No user ID found"), "Error al obtener usuario")

            return when (val profileResult = getUserProfileById(userId)) {
                is Result.Success -> {
                    val user = profileResult.data.toDomainUser()
                    cache.put(CacheKeys.userProfile(userId), user, User.serializer())
                    Result.success(user)
                }
                is Result.Error -> Result.error(profileResult.exception, profileResult.message)
            }
        } catch (e: Exception) {
            Result.error(e, "Credenciales incorrectas")
        }
    }

    override suspend fun register(
        email: String,
        password: String,
        name: String,
        role: UserRole
    ): Result<User?> {
        return try {
            auth.signUpWith(Email) {
                this.email = email
                this.password = password
                this.data = buildJsonObject {
                    put("name", name)
                    put("role", role.name)
                }
            }

            val session = auth.currentSessionOrNull()
            if (session == null) {
                return Result.success(null, "Revisa tu correo para confirmar el registro")
            }

            val userId = session.user?.id
                ?: return Result.error(Exception("No user ID"), "Error al obtener usuario")

            return when (val profileResult = getUserProfileById(userId)) {
                is Result.Success -> {
                    val user = profileResult.data.toDomainUser()
                    cache.put(CacheKeys.userProfile(userId), user, User.serializer())
                    Result.success(user)
                }
                is Result.Error -> Result.error(profileResult.exception, profileResult.message)
            }
        } catch (e: Exception) {
            Result.error(e, "Error al registrar usuario: ${e.message}")
        }
    }

    override suspend fun logout(): Result<Unit> {
        return try {
            // Invalidate user cache before signing out so we know the userId
            val userId = auth.currentSessionOrNull()?.user?.id
            auth.signOut()
            if (userId != null) {
                cache.invalidate(CacheKeys.userProfile(userId))
            }
            cache.clearMemory()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al cerrar sesión")
        }
    }

    override suspend fun getCurrentUser(): Result<User?> {
        return try {
            val session = auth.currentSessionOrNull() ?: return Result.success(null)
            val userId = session.user?.id ?: return Result.success(null)

            // Cache-first
            cache.get(CacheKeys.userProfile(userId), User.serializer(), CacheKeys.TTL_10MIN)
                ?.let { return Result.success(it) }

            // Cache miss — fetch from database
            return when (val profileResult = getUserProfileById(userId)) {
                is Result.Success -> {
                    val user = profileResult.data.toDomainUser()
                    cache.put(CacheKeys.userProfile(userId), user, User.serializer())
                    Result.success(user)
                }
                is Result.Error -> {
                    // Offline-first: serve stale cached user if available
                    val stale = cache.getStale(CacheKeys.userProfile(userId), User.serializer())
                    if (stale != null) Result.success(stale)
                    else Result.error(profileResult.exception, profileResult.message)
                }
            }
        } catch (e: Exception) {
            Result.error(e, "Error al obtener usuario actual")
        }
    }

    override suspend fun getCurrentUserId(): String? {
        return try {
            auth.currentSessionOrNull()?.user?.id
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun isAuthenticated(): Boolean {
        return try {
            auth.currentSessionOrNull() != null
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun getUserProfileById(userId: String): Result<UserProfile> {
        return try {
            val profile = postgrest.from("profiles")
                .select { filter { eq("id", userId) } }
                .decodeSingle<UserProfile>()
            Result.success(profile)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar perfil de usuario")
        }
    }

    override suspend fun signInWithGoogle(): Result<User> {
        return try {
            val session = auth.currentSessionOrNull()
                ?: return Result.error(Exception("No session"), "Error al iniciar sesión con Google")
            val userId = session.user?.id
                ?: return Result.error(Exception("No user ID"), "Error al obtener usuario")

            return when (val profileResult = getUserProfileById(userId)) {
                is Result.Success -> {
                    val user = profileResult.data.toDomainUser()
                    cache.put(CacheKeys.userProfile(userId), user, User.serializer())
                    Result.success(user)
                }
                is Result.Error -> Result.error(profileResult.exception, profileResult.message)
            }
        } catch (e: Exception) {
            Result.error(e, "Error al iniciar sesión con Google: ${e.message}")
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
            val currentEmail = auth.currentSessionOrNull()?.user?.email
                ?: return Result.error(Exception("No active session"), "No hay sesión activa")

            try {
                auth.signInWith(Email) {
                    email = currentEmail
                    password = oldPassword
                }
            } catch (e: Exception) {
                return Result.error(e, "La contraseña actual es incorrecta")
            }

            auth.updateUser { password = newPassword }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar contraseña")
        }
    }

    @Serializable
    private data class UserProfile(
        val id: String,
        val email: String,
        val name: String,
        val role: String,
        @SerialName("subscription_type") val subscriptionType: String,
        @SerialName("profile_image_url") val profileImageUrl: String? = null,
        @SerialName("phone_number") val phoneNumber: String? = null,
        @SerialName("weight") val weight: Float? = null,
        @SerialName("height") val height: Float? = null,
        @SerialName("location") val location: String? = null,
        @SerialName("description") val description: String? = null,
        @SerialName("social_links") val socialLinks: List<String>? = null,
        @SerialName("created_at") val createdAt: String,
        @SerialName("updated_at") val updatedAt: String,
        @SerialName("subscription_expires_at") val subscriptionExpiresAt: String? = null
    ) {
        fun toDomainUser(): User = User(
            id = id,
            email = email,
            name = name,
            role = UserRole.valueOf(role),
            subscriptionType = SubscriptionType.valueOf(subscriptionType),
            profileImageUrl = profileImageUrl,
            phoneNumber = phoneNumber,
            weight = weight,
            height = height,
            location = location,
            description = description,
            socialLinks = socialLinks ?: emptyList(),
            createdAt = Instant.parse(createdAt),
            updatedAt = Instant.parse(updatedAt),
            subscriptionExpiresAt = subscriptionExpiresAt?.let { Instant.parse(it) }
        )
    }
}
