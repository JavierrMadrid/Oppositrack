/*
package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

*/
/**
 * Fake implementation of UserRepository for testing
 * No database connection required - all data stored in memory
 *//*

class FakeUserRepository : UserRepository {

    // In-memory storage
    private val users = mutableMapOf<String, User>()

    // Simulated storage for profile images
    private val uploadedImages = mutableMapOf<String, ByteArray>()

    init {
        setupSampleData()
    }

    // =========================================================================
    // READ OPERATIONS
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

    // =========================================================================
    // UPDATE OPERATIONS
    // =========================================================================

    override suspend fun updateProfile(
        userId: String,
        name: String?,
        phoneNumber: String?,
        profileImageUrl: String?
    ): Result<User> {
        val existing = users[userId]
            ?: return Result.error(Exception("Not found"), "Usuario no encontrado")

        val updated = existing.copy(
            name = name ?: existing.name,
            phoneNumber = phoneNumber ?: existing.phoneNumber,
            profileImageUrl = profileImageUrl ?: existing.profileImageUrl,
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
            SubscriptionType.TRAINER_PRO -> {
                // 1 month from now (30 days)
                Clock.System.now().plus(30.days)
            }
        }

        val updated = existing.copy(
            subscriptionType = subscriptionType,
            subscriptionExpiresAt = expiresAt,
            updatedAt = Clock.System.now()
        )

        users[userId] = updated
        return Result.success(updated)
    }

    override suspend fun updateOpposition(
        userId: String,
        oppositionId: String?
    ): Result<User> {
        val existing = users[userId]
            ?: return Result.error(Exception("Not found"), "Usuario no encontrado")

        val updated = existing.copy(
            oppositionId = oppositionId,
            updatedAt = Clock.System.now()
        )

        users[userId] = updated
        return Result.success(updated)
    }

    // =========================================================================
    // STORAGE OPERATIONS
    // =========================================================================

    override suspend fun uploadProfileImage(
        userId: String,
        imageData: ByteArray
    ): Result<String> {
        val user = users[userId]
            ?: return Result.error(Exception("User not found"), "Usuario no encontrado")

        // Store image data
        uploadedImages[userId] = imageData

        // Generate fake URL
        val imageUrl = "fake://storage/profile-images/$userId.jpg"

        // Update user profile
        users[userId] = user.copy(
            profileImageUrl = imageUrl,
            updatedAt = Clock.System.now()
        )

        return Result.success(imageUrl)
    }

    // =========================================================================
    // REALTIME OPERATIONS
    // =========================================================================

    override fun observeUserProfile(userId: String): Flow<Result<User>> = flow {
        emit(getUserById(userId))
    }

    // =========================================================================
    // TEST HELPERS
    // =========================================================================

    private fun setupSampleData() {
        val now = Clock.System.now()

        // Client user
        users["fake-client-1"] = User(
            id = "fake-client-1",
            email = "client@test.com",
            name = "Test Client",
            role = UserRole.CLIENT,
            subscriptionType = SubscriptionType.FREE,
            profileImageUrl = null,
            phoneNumber = null,
            createdAt = now.minus(30.days),
            updatedAt = now.minus(30.days),
            subscriptionExpiresAt = null
        )

        // Trainer user
        users["fake-trainer-1"] = User(
            id = "fake-trainer-1",
            email = "trainer@test.com",
            name = "Test Trainer",
            role = UserRole.TRAINER,
            subscriptionType = SubscriptionType.TRAINER_PRO,
            profileImageUrl = "fake://storage/profile-images/fake-trainer-1.jpg",
            phoneNumber = "+34 123 456 789",
            createdAt = now.minus(90.days),
            updatedAt = now.minus(10.days),
            subscriptionExpiresAt = now.plus(20.days)
        )

        // Another client for search tests
        users["fake-client-2"] = User(
            id = "fake-client-2",
            email = "another.client@test.com",
            name = "Another Client",
            role = UserRole.CLIENT,
            subscriptionType = SubscriptionType.FREE,
            profileImageUrl = null,
            phoneNumber = null,
            createdAt = now.minus(15.days),
            updatedAt = now.minus(15.days),
            subscriptionExpiresAt = null
        )
    }

    fun clear() {
        users.clear()
        uploadedImages.clear()
    }

    fun reset() {
        clear()
        setupSampleData()
    }

    // Additional test helpers
    fun addUser(user: User) {
        users[user.id] = user
    }

    fun getAllUsers() = users.values.toList()

    fun getUploadedImage(userId: String) = uploadedImages[userId]
}
*/
