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
import io.ktor.http.ContentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Implementation of UserRepository using Supabase
 * Handles user profile management and updates
 *
 * Usa SharedFlow para emitir cambios de usuario sin duplicar datos.
 * Single Source of Truth: La base de datos.
 *
 * CACHE STRATEGY (MVP):
 * - In-memory cache for user profiles
 * - TTL: 2 minutes (same as AuthRepository)
 * - Invalidated on profile updates
 * - Includes cache metrics for monitoring
 */
class UserRepositoryImp : UserRepository {

    private val supabase = SupabaseClientProvider.client
    private val postgrest = supabase.postgrest

    // SharedFlow para emitir eventos de actualización de usuario
    // No duplica datos - solo notifica cambios
    private val _userUpdates = MutableSharedFlow<User>(replay = 0)

    // User cache with TTL (2 minutes - same as AuthRepository)
    private val userCache = mutableMapOf<String, User>()
    private val userCacheTime = mutableMapOf<String, Instant>()
    private val userCacheDuration = 2.minutes

    // Client list cache per trainer (avoids N+1 on every tab switch)
    private val clientsCache = mutableMapOf<String, List<User>>()
    private val clientsCacheTime = mutableMapOf<String, Instant>()

    // Caché en memoria de nombres de oposición (id -> nombre). Los nombres
    // cambian rarísimo, así que no necesita TTL; se limpia con [clearCache].
    private val oppositionNameCache = mutableMapOf<String, String>()

    // Cache metrics
    val cacheMetrics = CacheMetrics()

    // =========================================================================
    // READ OPERATIONS
    // =========================================================================

    override suspend fun getUserById(userId: String): Result<User> {
        return try {
            // Check cache validity
            val now = Clock.System.now()
            val cachedUser = userCache[userId]
            val cacheTime = userCacheTime[userId]

            if (cachedUser != null && cacheTime != null && (now - cacheTime) < userCacheDuration) {
                cacheMetrics.recordHit()
                return Result.success(cachedUser)
            }

            // Cache miss - fetch from database
            cacheMetrics.recordMiss()

            val profileData = postgrest
                .from("profiles")
                .select {
                    filter {
                        eq("id", userId)
                    }
                }
                .decodeSingle<ProfileData>()

            // Load opposition name if user has one (cached by id)
            val oppositionName = loadOppositionName(profileData.oppositionId)

            val user = profileData.toDomain(oppositionName)

            // Update cache
            userCache[userId] = user
            userCacheTime[userId] = now

            Result.success(user)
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
                            ilike("name", "%$query%")
                            ilike("email", "%$query%")
                        }
                    }
                    order(column = "name", order = Order.ASCENDING)
                    limit(limit.toLong())
                }
                .decodeList<ProfileData>()

            val users = profilesData.map { it.toDomain() }
            Result.success(users)
        } catch (e: Exception) {
            Result.error(e, "Error al buscar usuarios")
        }
    }

    override suspend fun getClientsByTrainerId(trainerId: String): Result<List<User>> {
        return try {
            // Check client list cache
            val now = Clock.System.now()
            val cachedClients = clientsCache[trainerId]
            val cacheTime = clientsCacheTime[trainerId]
            if (cachedClients != null && cacheTime != null && (now - cacheTime) < userCacheDuration) {
                cacheMetrics.recordHit()
                return Result.success(cachedClients)
            }
            cacheMetrics.recordMiss()

            val profilesData = postgrest
                .from("profiles")
                .select {
                    filter {
                        eq("trainer_id", trainerId)
                    }
                    order(column = "name", order = Order.ASCENDING)
                }
                .decodeList<ProfileData>()

            // Batch-fetch all unique opposition names in a single query (fixes N+1)
            val oppositionIds = profilesData.mapNotNull { it.oppositionId }.distinct()
            val oppositionNames: Map<String, String> = if (oppositionIds.isNotEmpty()) {
                try {
                    postgrest
                        .from("opposition_types")
                        .select {
                            filter {
                                isIn("id", oppositionIds)
                            }
                        }
                        .decodeList<OppositionNameData>()
                        .associate { it.id to it.name }
                } catch (_: Exception) {
                    emptyMap()
                }
            } else {
                emptyMap()
            }

            // Alimenta la caché de nombres para futuras lecturas de perfil.
            oppositionNames.forEach { (id, name) -> oppositionNameCache[id] = name }

            val users = profilesData.map { profile ->
                profile.toDomain(oppositionNames[profile.oppositionId])
            }

            // Update client list cache
            clientsCache[trainerId] = users
            clientsCacheTime[trainerId] = now

            Result.success(users)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar clientes del entrenador")
        }
    }

    override suspend fun getUsersByIds(userIds: List<String>): Result<List<User>> {
        val ids = userIds.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return Result.success(emptyList())
        return try {
            val profilesData = postgrest
                .from("profiles")
                .select {
                    filter {
                        isIn("id", ids)
                    }
                }
                .decodeList<ProfileData>()

            // Nombres de oposición en una sola consulta adicional (no N+1).
            val oppositionIds = profilesData.mapNotNull { it.oppositionId }.distinct()
            val oppositionNames: Map<String, String> = if (oppositionIds.isNotEmpty()) {
                try {
                    postgrest
                        .from("opposition_types")
                        .select {
                            filter {
                                isIn("id", oppositionIds)
                            }
                        }
                        .decodeList<OppositionNameData>()
                        .associate { it.id to it.name }
                } catch (_: Exception) {
                    emptyMap()
                }
            } else {
                emptyMap()
            }
            oppositionNames.forEach { (id, name) -> oppositionNameCache[id] = name }

            val now = Clock.System.now()
            val users = profilesData.map { profile ->
                profile.toDomain(oppositionNames[profile.oppositionId]).also { user ->
                    userCache[user.id] = user
                    userCacheTime[user.id] = now
                }
            }
            Result.success(users)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar usuarios")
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
                    filter {
                        eq("id", userId)
                    }
                    select()
                }
                .decodeSingle<ProfileData>()

            val user = updatedProfile.toDomain(loadOppositionName(updatedProfile.oppositionId))

            // Update cache
            userCache[userId] = user
            userCacheTime[userId] = Clock.System.now()

            // Emitir evento de actualización para observadores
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
            // Calculate expiration date based on subscription type
            val expiresAt = when (subscriptionType) {
                SubscriptionType.FREE -> null
                SubscriptionType.TRAINER_BASIC,
                SubscriptionType.TRAINER_PRO -> {
                    // Set expiration to 30 days from now (approximately 1 month)
                    Clock.System.now().plus(30.days).toString()
                }
            }

            val updates = buildMap<String, String?> {
                put("subscription_type", subscriptionType.name)
                put("subscription_expires_at", expiresAt)
                put("updated_at", Clock.System.now().toString())
            }

            val updatedProfile = postgrest
                .from("profiles")
                .update(updates) {
                    filter {
                        eq("id", userId)
                    }
                    select()
                }
                .decodeSingle<ProfileData>()

            val user = updatedProfile.toDomain(loadOppositionName(updatedProfile.oppositionId))

            // Update cache
            userCache[userId] = user
            userCacheTime[userId] = Clock.System.now()

            // Emitir evento de actualización para observadores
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
            val updates = buildJsonObject {
                if (oppositionId != null) put("opposition_id", oppositionId) else put("opposition_id", JsonNull)
                gender?.let { put("gender", it.name) }
                age?.let { put("age", it) }
                put("updated_at", Clock.System.now().toString())
            }

            val updatedProfile = postgrest
                .from("profiles")
                .update(updates) {
                    filter {
                        eq("id", userId)
                    }
                    select()
                }
                .decodeSingle<ProfileData>()

            val user = updatedProfile.toDomain(loadOppositionName(updatedProfile.oppositionId))

            // Update cache
            userCache[userId] = user
            userCacheTime[userId] = Clock.System.now()

            // Emitir evento de actualización para observadores
            _userUpdates.emit(user)

            Result.success(user)
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar oposición: ${e.message}")
        }
    }

    override suspend fun updateExamDate(
        userId: String,
        examDate: LocalDate?
    ): Result<User> {
        return try {
            // JsonNull is required to clear the column: a null value would be
            // stripped from the payload and leave the previous date in place.
            val updates = buildJsonObject {
                if (examDate != null) {
                    put("exam_date", examDate.toString())
                } else {
                    put("exam_date", JsonNull)
                }
                put("updated_at", Clock.System.now().toString())
            }

            val updatedProfile = postgrest
                .from("profiles")
                .update(updates) {
                    filter {
                        eq("id", userId)
                    }
                    select()
                }
                .decodeSingle<ProfileData>()

            val user = updatedProfile.toDomain(loadOppositionName(updatedProfile.oppositionId))

            // Update cache
            userCache[userId] = user
            userCacheTime[userId] = Clock.System.now()

            // Emitir evento de actualización para observadores
            _userUpdates.emit(user)

            Result.success(user)
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar la fecha de examen")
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
                    filter {
                        eq("id", userId)
                    }
                    select()
                }
                .decodeSingle<ProfileData>()

            val user = updatedProfile.toDomain(loadOppositionName(updatedProfile.oppositionId))

            // Update user cache
            userCache[userId] = user
            userCacheTime[userId] = Clock.System.now()

            // Invalidate client list cache (trainer assignment changed)
            clientsCache.clear()
            clientsCacheTime.clear()

            // Emitir evento de actualización para observadores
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

            // Upload to Supabase Storage
            supabase.storage
                .from(bucket)
                .upload(fileName, imageData) {
                    upsert = true
                    contentType = ContentType.Image.JPEG
                }

            // Get public URL
            val publicUrl = supabase.storage
                .from(bucket)
                .publicUrl(fileName)

            // Update profile with new image URL
            val updatedProfile = postgrest
                .from("profiles")
                .update(
                    buildMap {
                        put("profile_image_url", publicUrl)
                        put("updated_at", Clock.System.now().toString())
                    }
                ) {
                    filter {
                        eq("id", userId)
                    }
                    select()
                }
                .decodeSingle<ProfileData>()

            val user = updatedProfile.toDomain(loadOppositionName(updatedProfile.oppositionId))

            // Update cache
            userCache[userId] = user
            userCacheTime[userId] = Clock.System.now()

            // Emitir evento de actualización para observadores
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
        // Retorna Flow que emite el valor actual + cualquier actualización futura
        return _userUpdates
            .filter { it.id == userId }
            .map { Result.success(it) }
            .onStart {
                val initialUser = getUserById(userId)
                if (initialUser is Result.Success) {
                    emit(initialUser)
                }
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

    // Update DTO — only non-null fields are serialized, so null = "don't touch this column"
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

    /**
     * Loads the display name of an opposition. Returns null when the user has
     * no opposition or the lookup fails.
     */
    private suspend fun loadOppositionName(oppositionId: String?): String? {
        if (oppositionId == null) return null
        return getOppositionName(oppositionId)
    }

    /**
     * Nombre de la oposición por id, con caché en memoria.
     *
     * Solo consulta `opposition_types` cuando el id no está cacheado. Ante
     * cualquier error devuelve null (el perfil se mantiene) y no cachea el
     * fallo, para reintentar en la próxima lectura.
     */
    @Suppress("SwallowedException")
    private suspend fun getOppositionName(oppositionId: String): String? {
        oppositionNameCache[oppositionId]?.let { return it }
        return try {
            val name = postgrest
                .from("opposition_types")
                .select {
                    filter { eq("id", oppositionId) }
                }
                .decodeSingle<OppositionNameData>()
                .name
            oppositionNameCache[oppositionId] = name
            name
        } catch (_: Exception) {
            null
        }
    }

    override fun clearCache() {
        userCache.clear()
        userCacheTime.clear()
        clientsCache.clear()
        clientsCacheTime.clear()
        oppositionNameCache.clear()
    }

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
        @SerialName("exam_date") val examDate: String? = null,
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
        fun toDomain(oppositionName: String? = null): User {
            return User(
                id = id,
                email = email,
                name = name ?: "Usuario",
                role = UserRole.valueOf(role),
                subscriptionType = SubscriptionType.valueOf(subscriptionType),
                oppositionId = oppositionId,
                oppositionName = oppositionName,
                gender = gender?.let { com.oppositrack.domain.model.Gender.valueOf(it) },
                age = age,
                // A malformed date must not break the whole profile load.
                examDate = examDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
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
}
