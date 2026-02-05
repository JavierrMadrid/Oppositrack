package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.repository.UserRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Implementation of UserRepository using Supabase
 * Handles user profile management and updates
 */
class UserRepositoryImp : UserRepository {

    private val supabase = SupabaseClientProvider.client
    private val postgrest = supabase.postgrest

    // =========================================================================
    // READ OPERATIONS
    // =========================================================================

    override suspend fun getUserById(userId: String): Result<User> {
        return try {
            val profileData = postgrest
                .from("profiles")
                .select {
                    filter {
                        eq("id", userId)
                    }
                }
                .decodeSingle<ProfileData>()

            Result.success(profileData.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al cargar usuario")
        }
    }

    override suspend fun searchUsers(query: String, limit: Int): Result<List<User>> {
        return try {
            if (query.isBlank()) {
                return Result.success(emptyList())
            }

            val profilesData = postgrest
                .from("profiles")
                .select {
                    filter {
                        or {
                            ilike("full_name", "%$query%")
                            ilike("email", "%$query%")
                        }
                    }
                    order(column = "full_name", order = Order.ASCENDING)
                    limit(limit.toLong())
                }
                .decodeList<ProfileData>()

            val users = profilesData.map { it.toDomain() }
            Result.success(users)
        } catch (e: Exception) {
            Result.error(e, "Error al buscar usuarios")
        }
    }

    // =========================================================================
    // UPDATE OPERATIONS
    // =========================================================================

    override suspend fun updateProfile(
        userId: String,
        name: String?,
        phoneNumber: String?,
        profileImageUrl: String?
    ): Result<User> {
        return try {
            val updates = mutableMapOf<String, Any?>()
            name?.let { updates["full_name"] = it }
            phoneNumber?.let { updates["phone_number"] = it }
            profileImageUrl?.let { updates["profile_image_url"] = it }

            // Always update updated_at
            updates["updated_at"] = Clock.System.now().toString()

            val updatedProfile = postgrest
                .from("profiles")
                .update(updates) {
                    filter {
                        eq("id", userId)
                    }
                    select()
                }
                .decodeSingle<ProfileData>()

            Result.success(updatedProfile.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar perfil")
        }
    }

    override suspend fun updateSubscription(
        userId: String,
        subscriptionType: SubscriptionType
    ): Result<User> {
        return try {
            // Calculate expiration date based on subscription type
            val expiresAt = when (subscriptionType) {
                SubscriptionType.FREE -> null
                SubscriptionType.TRAINER_BASIC,
                SubscriptionType.TRAINER_PRO -> {
                    // Set expiration to 30 days from now (approximately 1 month)
                    Clock.System.now().plus(30.days).toString()
                }
            }

            val updates = mapOf(
                "subscription_type" to subscriptionType.name,
                "subscription_expires_at" to expiresAt,
                "updated_at" to Clock.System.now().toString()
            )

            val updatedProfile = postgrest
                .from("profiles")
                .update(updates) {
                    filter {
                        eq("id", userId)
                    }
                    select()
                }
                .decodeSingle<ProfileData>()

            Result.success(updatedProfile.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar suscripción")
        }
    }

    override suspend fun updateOpposition(
        userId: String,
        oppositionId: String?
    ): Result<User> {
        return try {
            val updates = mapOf(
                "opposition_id" to oppositionId,
                "updated_at" to Clock.System.now().toString()
            )

            val updatedProfile = postgrest
                .from("profiles")
                .update(updates) {
                    filter {
                        eq("id", userId)
                    }
                    select()
                }
                .decodeSingle<ProfileData>()

            Result.success(updatedProfile.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar oposición")
        }
    }

    // =========================================================================
    // STORAGE OPERATIONS
    // =========================================================================

    override suspend fun uploadProfileImage(
        userId: String,
        imageData: ByteArray
    ): Result<String> {
        return try {
            val bucket = "profile-images"
            val fileName = "$userId.jpg"

            // Upload to Supabase Storage
            supabase.storage
                .from(bucket)
                .upload(fileName, imageData) {
                    upsert = true
                }

            // Get public URL
            val publicUrl = supabase.storage
                .from(bucket)
                .publicUrl(fileName)

            // Update profile with new image URL
            postgrest
                .from("profiles")
                .update(
                    mapOf(
                        "profile_image_url" to publicUrl,
                        "updated_at" to Clock.System.now().toString()
                    )
                ) {
                    filter {
                        eq("id", userId)
                    }
                }

            Result.success(publicUrl)
        } catch (e: Exception) {
            Result.error(e, "Error al subir imagen de perfil")
        }
    }

    // =========================================================================
    // REALTIME OPERATIONS
    // =========================================================================

    override fun observeUserProfile(userId: String): Flow<Result<User>> = flow {
        // TODO: Implement Realtime subscription when configured
        // For now, just emit current state
        emit(getUserById(userId))
    }

    // =========================================================================
    // PRIVATE DATA CLASSES (Supabase DTOs)
    // =========================================================================

    @Serializable
    private data class ProfileData(
        @SerialName("id") val id: String,
        @SerialName("email") val email: String,
        @SerialName("full_name") val fullName: String? = null,
        @SerialName("role") val role: String,
        @SerialName("subscription_type") val subscriptionType: String,
        @SerialName("opposition_id") val oppositionId: String? = null,
        @SerialName("profile_image_url") val profileImageUrl: String? = null,
        @SerialName("phone_number") val phoneNumber: String? = null,
        @SerialName("created_at") val createdAt: String,
        @SerialName("updated_at") val updatedAt: String,
        @SerialName("subscription_expires_at") val subscriptionExpiresAt: String? = null
    ) {
        fun toDomain(): User {
            return User(
                id = id,
                email = email,
                name = fullName ?: "Usuario",
                role = UserRole.valueOf(role),
                subscriptionType = SubscriptionType.valueOf(subscriptionType),
                oppositionId = oppositionId,
                profileImageUrl = profileImageUrl,
                phoneNumber = phoneNumber,
                createdAt = Instant.parse(createdAt),
                updatedAt = Instant.parse(updatedAt),
                subscriptionExpiresAt = subscriptionExpiresAt?.let { Instant.parse(it) }
            )
        }
    }
}
