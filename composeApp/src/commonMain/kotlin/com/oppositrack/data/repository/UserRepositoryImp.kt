package com.oppositrack.data.repository

import com.oppositrack.core.data.AppCacheManager
import com.oppositrack.core.data.CacheKeys
import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.repository.UserRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Production implementation of UserRepository using Supabase + AppCacheManager.
 *
 * Usa SharedFlow para emitir cambios de usuario sin duplicar datos.
 * Single Source of Truth: La base de datos.
 *
 * Cache strategy:
 *  - getUserById: TTL_10MIN, offline-first fallback.
 *  - getClientsByTrainerId: TTL_5MIN, offline-first fallback.
 *  - Write ops: invalidate affected keys then store fresh data.
 */
class UserRepositoryImp(
    private val cache: AppCacheManager
) : UserRepository {

    private val supabase = SupabaseClientProvider.client
    private val postgrest = supabase.postgrest

    // SharedFlow para emitir eventos de actualización de usuario
    private val _userUpdates = MutableSharedFlow<User>(replay = 0)

    private val usersSerializer = ListSerializer(User.serializer())

    // =========================================================================
    // READ OPERATIONS
    // =========================================================================

    override suspend fun getUserById(userId: String): Result<User> {
        // Cache-first
        cache.get(CacheKeys.userProfile(userId), User.serializer(), CacheKeys.TTL_10MIN)
            ?.let { return Result.success(it) }

        return try {
            val profileData = postgrest
                .from("profiles")
                .select { filter { eq("id", userId) } }
                .decodeSingle<ProfileData>()

            val oppositionName = if (profileData.oppositionId != null) {
                try {
                    postgrest
                        .from("opposition_types")
                        .select { filter { eq("id", profileData.oppositionId) } }
                        .decodeSingle<OppositionNameData>()
                        .name
                } catch (_: Exception) { null }
            } else null

            val user = profileData.toDomain(oppositionName)
            cache.put(CacheKeys.userProfile(userId), user, User.serializer())
            Result.success(user)
        } catch (e: Exception) {
            val stale = cache.getStale(CacheKeys.userProfile(userId), User.serializer())
            if (stale != null) Result.success(stale)
            else Result.error(e, "Error al cargar usuario")
        }
    }

    override suspend fun searchUsers(query: String, limit: Int): Result<List<User>> {
        return try {
            if (query.isBlank()) return Result.success(emptyList())

            val profilesData = postgrest
                .from("profiles")
                .select {
                    filter {
                        or {
                            ilike("name", "%$query%")
                            ilike("email", "%$query%")
                        }
                    }
                    order(column = "name", order = Order.ASCENDING)
                    limit(limit.toLong())
                }
                .decodeList<ProfileData>()

            Result.success(profilesData.map { it.toDomain() })
        } catch (e: Exception) {
            Result.error(e, "Error al buscar usuarios")
        }
    }

    override suspend fun getClientsByTrainerId(trainerId: String): Result<List<User>> {
        val cacheKey = CacheKeys.clientsByTrainer(trainerId)

        // Cache-first
        cache.get(cacheKey, usersSerializer, CacheKeys.TTL_5MIN)
            ?.let { return Result.success(it) }

        return try {
            val profilesData = postgrest
                .from("profiles")
                .select {
                    filter { eq("trainer_id", trainerId) }
                    order(column = "name", order = Order.ASCENDING)
                }
                .decodeList<ProfileData>()

            // Batch-fetch all unique opposition names in a single query (fixes N+1)
            val oppositionIds = profilesData.mapNotNull { it.oppositionId }.distinct()
            val oppositionNames: Map<String, String> = if (oppositionIds.isNotEmpty()) {
                try {
                    postgrest
                        .from("opposition_types")
                        .select { filter { isIn("id", oppositionIds) } }
                        .decodeList<OppositionNameData>()
                        .associate { it.id to it.name }
                } catch (_: Exception) { emptyMap() }
            } else emptyMap()

            val users = profilesData.map { profile ->
                profile.toDomain(oppositionNames[profile.oppositionId])
            }

            cache.put(cacheKey, users, usersSerializer)
            Result.success(users)
        } catch (e: Exception) {
            val stale = cache.getStale(cacheKey, usersSerializer)
            if (stale != null) Result.success(stale)
            else Result.error(e, "Error al cargar clientes del entrenador")
        }
    }

    // =========================================================================
    // UPDATE OPERATIONS
    // =========================================================================

    override suspend fun updateProfile(
        userId: String,
        name: String?,
        phoneNumber: String?,
        profileImageUrl: String?,
        weight: Float?,
        height: Float?,
        location: String?,
        description: String?,
        socialLinks: List<String>?,
        additionalInfo: String?
    ): Result<User> {
        return try {
            val update = ProfileUpdate(
                name = name,
                phoneNumber = phoneNumber,
                profileImageUrl = profileImageUrl,
                weight = weight,
                height = height,
                location = location,
                description = description,
                socialLinks = socialLinks,
                additionalInfo = additionalInfo,
                updatedAt = Clock.System.now().toString()
            )

            val updatedProfile = postgrest
                .from("profiles")
                .update(update) {
                    filter { eq("id", userId) }
                    select()
                }
                .decodeSingle<ProfileData>()

            val user = updatedProfile.toDomain()
            cache.put(CacheKeys.userProfile(userId), user, User.serializer())
            _userUpdates.emit(user)
            Result.success(user)
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar perfil")
        }
    }

    override suspend fun updateSubscription(
        userId: String,
        subscriptionType: SubscriptionType
    ): Result<User> {
        return try {
            val expiresAt = when (subscriptionType) {
                SubscriptionType.FREE -> null
                SubscriptionType.TRAINER_BASIC,
                SubscriptionType.TRAINER_PRO -> Clock.System.now().plus(30.days).toString()
            }

            val updates = buildMap<String, String?> {
                put("subscription_type", subscriptionType.name)
                put("subscription_expires_at", expiresAt)
                put("updated_at", Clock.System.now().toString())
            }

            val updatedProfile = postgrest
                .from("profiles")
                .update(updates) {
                    filter { eq("id", userId) }
                    select()
                }
                .decodeSingle<ProfileData>()

            val user = updatedProfile.toDomain()
            cache.put(CacheKeys.userProfile(userId), user, User.serializer())
            _userUpdates.emit(user)
            Result.success(user)
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar suscripción")
        }
    }

    override suspend fun updateOpposition(
        userId: String,
        oppositionId: String?,
        gender: com.oppositrack.domain.model.Gender?,
        age: Int?
    ): Result<User> {
        return try {
            val updates = buildMap<String, Any?> {
                put("opposition_id", oppositionId)
                gender?.let { put("gender", it.name) }
                age?.let { put("age", it) }
                put("updated_at", Clock.System.now().toString())
            }

            val updatedProfile = postgrest
                .from("profiles")
                .update(updates) {
                    filter { eq("id", userId) }
                    select()
                }
                .decodeSingle<ProfileData>()

            val user = updatedProfile.toDomain()
            cache.put(CacheKeys.userProfile(userId), user, User.serializer())
            _userUpdates.emit(user)
            Result.success(user)
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar oposición: ${e.message}")
        }
    }

    override suspend fun updateTrainer(
        userId: String,
        trainerId: String?
    ): Result<User> {
        return try {
            val updates = buildMap<String, String?> {
                put("trainer_id", trainerId)
                put("updated_at", Clock.System.now().toString())
            }

            val updatedProfile = postgrest
                .from("profiles")
                .update(updates) {
                    filter { eq("id", userId) }
                    select()
                }
                .decodeSingle<ProfileData>()

            val user = updatedProfile.toDomain()
            cache.put(CacheKeys.userProfile(userId), user, User.serializer())

            // Evict all trainer client-list entries from L1; L2 expires naturally (TTL_5MIN)
            cache.evictByPrefix("clients_trainer_")

            _userUpdates.emit(user)
            Result.success(user)
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar entrenador: ${e.message}")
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

            supabase.storage
                .from(bucket)
                .upload(fileName, imageData) {
                    upsert = true
                    contentType = ContentType.Image.JPEG
                }

            val publicUrl = supabase.storage.from(bucket).publicUrl(fileName)

            val updatedProfile = postgrest
                .from("profiles")
                .update(
                    buildMap {
                        put("profile_image_url", publicUrl)
                        put("updated_at", Clock.System.now().toString())
                    }
                ) {
                    filter { eq("id", userId) }
                    select()
                }
                .decodeSingle<ProfileData>()

            val user = updatedProfile.toDomain()
            cache.put(CacheKeys.userProfile(userId), user, User.serializer())
            _userUpdates.emit(user)
            Result.success(publicUrl)
        } catch (e: Exception) {
            Result.error(e, "Error al subir imagen de perfil")
        }
    }

    // =========================================================================
    // REALTIME OPERATIONS
    // =========================================================================

    override fun observeUserProfile(userId: String): Flow<Result<User>> {
        return _userUpdates
            .filter { it.id == userId }
            .map { Result.success(it) }
            .onStart {
                val initialUser = getUserById(userId)
                if (initialUser is Result.Success) emit(initialUser)
            }
    }

    // =========================================================================
    // PRIVATE DATA CLASSES (Supabase DTOs)
    // =========================================================================

    @Serializable
    private data class OppositionNameData(
        @SerialName("id") val id: String,
        @SerialName("name") val name: String
    )

    @Serializable
    private data class ProfileUpdate(
        val name: String? = null,
        @SerialName("phone_number") val phoneNumber: String? = null,
        @SerialName("profile_image_url") val profileImageUrl: String? = null,
        val weight: Float? = null,
        val height: Float? = null,
        val location: String? = null,
        val description: String? = null,
        @SerialName("social_links") val socialLinks: List<String>? = null,
        @SerialName("additional_info") val additionalInfo: String? = null,
        @SerialName("updated_at") val updatedAt: String? = null
    )

    @Serializable
    private data class ProfileData(
        @SerialName("id") val id: String,
        @SerialName("email") val email: String,
        @SerialName("name") val name: String? = null,
        @SerialName("role") val role: String,
        @SerialName("subscription_type") val subscriptionType: String,
        @SerialName("opposition_id") val oppositionId: String? = null,
        @SerialName("gender") val gender: String? = null,
        @SerialName("age") val age: Int? = null,
        @SerialName("trainer_id") val trainerId: String? = null,
        @SerialName("profile_image_url") val profileImageUrl: String? = null,
        @SerialName("phone_number") val phoneNumber: String? = null,
        @SerialName("weight") val weight: Float? = null,
        @SerialName("height") val height: Float? = null,
        @SerialName("location") val location: String? = null,
        @SerialName("description") val description: String? = null,
        @SerialName("social_links") val socialLinks: List<String>? = null,
        @SerialName("additional_info") val additionalInfo: String? = null,
        @SerialName("created_at") val createdAt: String,
        @SerialName("updated_at") val updatedAt: String,
        @SerialName("subscription_expires_at") val subscriptionExpiresAt: String? = null
    ) {
        fun toDomain(oppositionName: String? = null): User = User(
            id = id,
            email = email,
            name = name ?: "Usuario",
            role = UserRole.valueOf(role),
            subscriptionType = SubscriptionType.valueOf(subscriptionType),
            oppositionId = oppositionId,
            oppositionName = oppositionName,
            gender = gender?.let { com.oppositrack.domain.model.Gender.valueOf(it) },
            age = age,
            trainerId = trainerId,
            profileImageUrl = profileImageUrl,
            phoneNumber = phoneNumber,
            weight = weight,
            height = height,
            location = location,
            description = description,
            additionalInfo = additionalInfo,
            socialLinks = socialLinks ?: emptyList(),
            createdAt = Instant.parse(createdAt),
            updatedAt = Instant.parse(updatedAt),
            subscriptionExpiresAt = subscriptionExpiresAt?.let { Instant.parse(it) }
        )
    }
}
