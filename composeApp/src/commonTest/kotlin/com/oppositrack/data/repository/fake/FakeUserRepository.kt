package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.*
import com.oppositrack.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.LocalDate
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/**
 * Fake implementation of UserRepository for testing.
 * No database connection required — all data stored in memory.
 */
class FakeUserRepository : UserRepository {

    // In-memory storage
    private val users = mutableMapOf<String, User>()

    // Simulated storage for profile images
    private val uploadedImages = mutableMapOf<String, ByteArray>()

    /** P-11 · número de llamadas batch, para comprobar que no hay N+1. */
    var getUsersByIdsCalls = 0

    var failGetUsersByIds: Throwable? = null

    init {
        setupSampleData()
    }

    // =========================================================================
    // READ
    // =========================================================================

    override suspend fun getUserById(userId: String): Result<User> {
        val user = users[userId]
        return if (user != null) {
            Result.success(user)
        } else {
            Result.error(Exception("Not found"), "Usuario no encontrado")
        }
    }

    override suspend fun searchUsers(query: String, limit: Int): Result<List<User>> {
        if (query.isBlank()) {
            return Result.success(emptyList())
        }
        val results = users.values
            .filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.email.contains(query, ignoreCase = true)
            }
            .take(limit)
            .sortedBy { it.name }
        return Result.success(results)
    }

    override suspend fun getClientsByTrainerId(trainerId: String): Result<List<User>> {
        val clients = users.values
            .filter { it.trainerId == trainerId }
            .sortedBy { it.name }
        return Result.success(clients)
    }

    override suspend fun getUsersByIds(userIds: List<String>): Result<List<User>> {
        getUsersByIdsCalls++
        failGetUsersByIds?.let {
            return Result.error(it, "Error simulado al cargar usuarios")
        }
        val ids = userIds.filter { it.isNotBlank() }.distinct()
        return Result.success(ids.mapNotNull { users[it] })
    }

    // =========================================================================
    // UPDATE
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
        val existing = users[userId]
            ?: return Result.error(Exception("Not found"), "Usuario no encontrado")

        val updated = existing.copy(
            name = name ?: existing.name,
            phoneNumber = phoneNumber ?: existing.phoneNumber,
            profileImageUrl = profileImageUrl ?: existing.profileImageUrl,
            weight = weight ?: existing.weight,
            height = height ?: existing.height,
            location = location ?: existing.location,
            description = description ?: existing.description,
            socialLinks = socialLinks ?: existing.socialLinks,
            additionalInfo = additionalInfo ?: existing.additionalInfo,
            updatedAt = Clock.System.now()
        )

        users[userId] = updated
        return Result.success(updated)
    }

    override suspend fun updateOpposition(
        userId: String,
        oppositionId: String?,
        gender: Gender?,
        age: Int?
    ): Result<User> {
        val existing = users[userId]
            ?: return Result.error(Exception("Not found"), "Usuario no encontrado")

        val updated = existing.copy(
            oppositionId = oppositionId,
            gender = gender ?: existing.gender,
            age = age ?: existing.age,
            updatedAt = Clock.System.now()
        )

        users[userId] = updated
        return Result.success(updated)
    }

    override suspend fun updateSubscription(
        userId: String,
        subscriptionType: SubscriptionType
    ): Result<User> {
        val existing = users[userId]
            ?: return Result.error(Exception("Not found"), "Usuario no encontrado")

        val expiresAt = when (subscriptionType) {
            SubscriptionType.FREE -> null
            SubscriptionType.TRAINER_BASIC,
            SubscriptionType.TRAINER_PRO -> Clock.System.now() + 30.days
        }

        val updated = existing.copy(
            subscriptionType = subscriptionType,
            subscriptionExpiresAt = expiresAt,
            updatedAt = Clock.System.now()
        )

        users[userId] = updated
        return Result.success(updated)
    }

    override suspend fun updateExamDate(userId: String, examDate: LocalDate?): Result<User> {
        val existing = users[userId]
            ?: return Result.error(Exception("Not found"), "Usuario no encontrado")

        val updated = existing.copy(
            examDate = examDate,
            updatedAt = Clock.System.now()
        )

        users[userId] = updated
        return Result.success(updated)
    }

    override suspend fun updateTrainer(userId: String, trainerId: String?): Result<User> {
        val existing = users[userId]
            ?: return Result.error(Exception("Not found"), "Usuario no encontrado")

        val updated = existing.copy(
            trainerId = trainerId,
            updatedAt = Clock.System.now()
        )

        users[userId] = updated
        return Result.success(updated)
    }

    // =========================================================================
    // STORAGE
    // =========================================================================

    override suspend fun uploadProfileImage(
        userId: String,
        imageData: ByteArray
    ): Result<String> {
        users[userId]
            ?: return Result.error(Exception("User not found"), "Usuario no encontrado")

        uploadedImages[userId] = imageData
        val imageUrl = "fake://storage/profile-images/$userId.jpg"

        users[userId] = users[userId]!!.copy(
            profileImageUrl = imageUrl,
            updatedAt = Clock.System.now()
        )

        return Result.success(imageUrl)
    }

    // =========================================================================
    // REALTIME
    // =========================================================================

    override fun observeUserProfile(userId: String): Flow<Result<User>> = flow {
        emit(getUserById(userId))
    }

    // =========================================================================
    // TEST HELPERS
    // =========================================================================

    private fun setupSampleData() {
        val now = Clock.System.now()

        users["fake-client-1"] = User(
            id = "fake-client-1",
            email = "client@test.com",
            name = "Test Client",
            role = UserRole.CLIENT,
            subscriptionType = SubscriptionType.FREE,
            profileImageUrl = null,
            phoneNumber = null,
            createdAt = now - 30.days,
            updatedAt = now - 30.days,
            subscriptionExpiresAt = null
        )

        users["fake-trainer-1"] = User(
            id = "fake-trainer-1",
            email = "trainer@test.com",
            name = "Test Trainer",
            role = UserRole.TRAINER,
            subscriptionType = SubscriptionType.TRAINER_PRO,
            profileImageUrl = "fake://storage/profile-images/fake-trainer-1.jpg",
            phoneNumber = "+34 123 456 789",
            createdAt = now - 90.days,
            updatedAt = now - 10.days,
            subscriptionExpiresAt = now + 20.days
        )

        users["fake-client-2"] = User(
            id = "fake-client-2",
            email = "another.client@test.com",
            name = "Another Client",
            role = UserRole.CLIENT,
            subscriptionType = SubscriptionType.FREE,
            profileImageUrl = null,
            phoneNumber = null,
            trainerId = "fake-trainer-1",
            createdAt = now - 15.days,
            updatedAt = now - 15.days,
            subscriptionExpiresAt = null
        )
    }

    override fun clearCache() {
        // No in-memory cache in the fake: data is the source of truth.
    }

    fun clear() {
        users.clear()
        uploadedImages.clear()
        getUsersByIdsCalls = 0
        failGetUsersByIds = null
    }

    fun reset() {
        clear()
        setupSampleData()
    }

    fun addUser(user: User) {
        users[user.id] = user
    }

    fun getAllUsers() = users.values.toList()

    fun getUploadedImage(userId: String) = uploadedImages[userId]
}
