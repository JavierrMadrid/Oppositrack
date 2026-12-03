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
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Real implementation of AuthRepository using Supabase
 *
 * CACHE STRATEGY (MVP):
 * - In-memory cache for current user profile
 * - TTL: 2 minutes (profiles change less frequently)
 * - Invalidated on logout or profile updates
 * - Includes cache metrics for monitoring
 *
 * TODO (Production):
 * - Migrar a una caché persistente (DataStore/Room) si se añade modo offline.
 */
class SupabaseAuthRepositoryImp : AuthRepository {

    private val supabase = SupabaseClientProvider.client
    private val auth = supabase.auth
    private val postgrest = supabase.postgrest

    // User cache with TTL
    private var cachedUser: User? = null
    private var cachedUserId: String? = null
    private var userCacheTime: Instant? = null
    private val userCacheDuration = 2.minutes

    // Cache metrics
    val cacheMetrics = CacheMetrics()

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

            return when (val profileResult = getUserProfileById(userId)) {
                is Result.Success -> Result.success(profileResult.data.toDomainUser())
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
        role: UserRole,
        acceptedLegal: Boolean,
        invitationCode: String?
    ): Result<User?> {
        if (!acceptedLegal) {
            return Result.error(
                IllegalArgumentException("Legal no aceptado"),
                "Debes aceptar los términos y la política de privacidad para crear la cuenta"
            )
        }

        return try {
            val acceptedAt = Clock.System.now().toString()
            // Pass name, role and consent timestamps as metadata. The trigger
            // creates the profile; auth.users conserva la prueba de consentimiento.
            auth.signUpWith(Email) {
                this.email = email
                this.password = password
                this.data = buildJsonObject {
                    put("name", name)
                    put("role", role.name)
                    put("terms_accepted_at", acceptedAt)
                    put("privacy_accepted_at", acceptedAt)
                    if (!invitationCode.isNullOrBlank() && role == UserRole.CLIENT) {
                        put("pending_invite_code", invitationCode)
                    }
                }
            }

            val session = auth.currentSessionOrNull()
                ?: // Email confirmation required — the DB trigger will create the profile when
                // the user clicks the verification link and Supabase confirms the account.
                return Result.success(null, "Revisa tu correo para confirmar el registro")

            // Dev mode: session available immediately — the trigger already created the profile.
            val userId = session.user?.id
                ?: return Result.error(Exception("No user ID"), "Error al obtener usuario")

            return when (val profileResult = getUserProfileById(userId)) {
                is Result.Success -> Result.success(profileResult.data.toDomainUser())
                is Result.Error -> Result.error(profileResult.exception, profileResult.message)
            }
        } catch (e: Exception) {
            val message = e.message ?: ""
            when {
                message.contains("user_already_exists", ignoreCase = true) ||
                message.contains("User already registered", ignoreCase = true) ||
                message.contains("already registered", ignoreCase = true) ||
                message.contains("already been registered", ignoreCase = true) ||
                message.contains("422") -> Result.error(
                    EmailAlreadyRegisteredException(),
                    "Este correo electrónico ya está registrado. Inicia sesión o usa otro correo."
                )
                else -> Result.error(e, "Error al registrar usuario: $message")
            }
        }
    }

    override suspend fun logout(): Result<Unit> {
        return try {
            auth.signOut()
            // Invalidate user cache on logout
            invalidateUserCache()
            Result.success(Unit)
        } catch (e: Exception) {
            // Si el usuario ya no existe en el servidor (por ejemplo, tras
            // borrar la cuenta), la sesión local debe limpiarse igualmente.
            runCatching { auth.clearSession() }
            invalidateUserCache()
            Result.error(e, "Error al cerrar sesión")
        }
    }

    override suspend fun getCurrentUser(): Result<User?> {
        return try {
            val session = auth.currentSessionOrNull() ?: return Result.success(null)

            val userId = session.user?.id
                ?: return Result.success(null)

            // Check cache validity
            val now = Clock.System.now()
            if (cachedUser != null &&
                cachedUserId == userId &&
                userCacheTime != null &&
                (now - userCacheTime!!) < userCacheDuration
            ) {
                cacheMetrics.recordHit()
                return Result.success(cachedUser)
            }

            // Cache miss - fetch from database
            cacheMetrics.recordMiss()

            return when (val profileResult = getUserProfileById(userId)) {
                is Result.Success -> {
                    val user = profileResult.data.toDomainUser()
                    // Update cache
                    cachedUser = user
                    cachedUserId = userId
                    userCacheTime = now
                    Result.success(user)
                }
                is Result.Error -> Result.error(profileResult.exception, profileResult.message)
            }
        } catch (e: Exception) {
            Result.error(e, "Error al obtener usuario actual")
        }
    }

    /**
     * Invalidate user cache
     * Call this when user profile changes
     */
    fun invalidateUserCache() {
        cachedUser = null
        cachedUserId = null
        userCacheTime = null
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

    /**
     * Helper function to get user profile from database
     * Reuses common query logic to avoid code duplication
     */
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

            // Nombre real de Google desde los metadatos de Auth
            val googleName = session.user?.userMetadata?.let { metadata ->
                (metadata["full_name"] ?: metadata["name"])
                    ?.toString()
                    ?.trim('"')
                    ?.takeIf { it.isNotBlank() }
            }

            return when (val profileResult = getUserProfileById(userId)) {
                is Result.Success -> {
                    val profile = profileResult.data
                    val email = profile.email

                    // Si el nombre del perfil es la parte local del email (valor por defecto
                    // del trigger), actualizarlo con el nombre real de Google
                    val nameIsDefault = profile.name == email.substringBefore("@")
                    if (googleName != null && (nameIsDefault || profile.name.isBlank())) {
                        try {
                            postgrest.from("profiles")
                                .update(mapOf("name" to googleName)) {
                                    filter { eq("id", userId) }
                                }
                        } catch (_: Exception) { }
                    }

                    val user = profile.copy(
                        name = if (googleName != null && (nameIsDefault || profile.name.isBlank()))
                            googleName else profile.name
                    ).toDomainUser()
                    cachedUser = user
                    cachedUserId = userId
                    userCacheTime = Clock.System.now()
                    Result.success(user)
                }
                is Result.Error -> Result.error(profileResult.exception, profileResult.message)
            }
        } catch (e: Exception) {
            Result.error(e, "Error al iniciar sesión con Google: ${e.message}")
        }
    }

    override suspend fun hasAcceptedLegalConsent(): Boolean {
        return try {
            val metadata = auth.currentSessionOrNull()?.user?.userMetadata ?: return false
            metadata["terms_accepted_at"] != null && metadata["privacy_accepted_at"] != null
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun acceptLegalConsent(): Result<Unit> {
        return try {
            val acceptedAt = Clock.System.now().toString()
            auth.updateUser {
                data = buildJsonObject {
                    put("terms_accepted_at", acceptedAt)
                    put("privacy_accepted_at", acceptedAt)
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "No se pudo guardar el consentimiento legal")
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
            // Verify old password by re-authenticating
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

            // Old password verified — update to new password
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
        @SerialName("weight")
        val weight: Float? = null,
        @SerialName("height")
        val height: Float? = null,
        @SerialName("location")
        val location: String? = null,
        @SerialName("description")
        val description: String? = null,
        @SerialName("social_links")
        val socialLinks: List<String>? = null,
        @SerialName("exam_date")
        val examDate: String? = null,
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
                weight = weight,
                height = height,
                location = location,
                description = description,
                socialLinks = socialLinks ?: emptyList(),
                examDate = examDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                createdAt = Instant.parse(createdAt),
                updatedAt = Instant.parse(updatedAt),
                subscriptionExpiresAt = subscriptionExpiresAt?.let { Instant.parse(it) }
            )
        }
    }
}

/** Lanzada cuando Supabase rechaza el registro porque el email ya existe. */
class EmailAlreadyRegisteredException : Exception("user_already_exists")

