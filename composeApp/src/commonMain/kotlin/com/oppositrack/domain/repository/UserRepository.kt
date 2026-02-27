package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.User
import kotlinx.coroutines.flow.Flow

/**
 * Repository for user data operations
 */
interface UserRepository {

    /**
     * Get user by ID
     */
    suspend fun getUserById(userId: String): Result<User>

    /**
     * Update user profile
     */
    suspend fun updateProfile(
        userId: String,
        name: String? = null,
        phoneNumber: String? = null,
        profileImageUrl: String? = null,
        weight: Float? = null,
        height: Float? = null,
        location: String? = null,
        description: String? = null,
        socialLinks: List<String>? = null
    ): Result<User>

    /**
     * Update user's selected opposition and gender (CLIENT only)
     */
    suspend fun updateOpposition(
        userId: String,
        oppositionId: String?,
        gender: com.oppositrack.domain.model.Gender? = null
    ): Result<User>

    /**
     * Upload profile image
     */
    suspend fun uploadProfileImage(userId: String, imageData: ByteArray): Result<String>

    /**
     * Get user profile as Flow for reactive updates
     */
    fun observeUserProfile(userId: String): Flow<Result<User>>

    /**
     * Update subscription
     */
    suspend fun updateSubscription(
        userId: String,
        subscriptionType: com.oppositrack.domain.model.SubscriptionType
    ): Result<User>

    /**
     * Search users by name or email (for trainers to find clients)
     */
    suspend fun searchUsers(query: String, limit: Int = 20): Result<List<User>>

    /**
     * Update user's trainer (CLIENT only)
     *
     * Used when client accepts trainer invitation
     *
     * @param userId Client user ID
     * @param trainerId Trainer user ID (null to remove trainer)
     * @return Result with updated user or error
     */
    suspend fun updateTrainer(userId: String, trainerId: String?): Result<User>

    /**
     * Get all clients for a specific trainer (TRAINER only)
     *
     * Returns all users where user.trainerId == trainerId
     *
     * @param trainerId Trainer user ID
     * @return Result with list of client users or error
     */
    suspend fun getClientsByTrainerId(trainerId: String): Result<List<User>>

    /**
     * Find a trainer by their personal invitation code.
     *
     * The trainer's code is the first 8 characters of their UUID (case-insensitive).
     * Used when a client enters a trainer's personal code to become their client.
     *
     * @param code 8-character code (prefix of trainer's UUID)
     * @return Result with the matching trainer User or error if not found
     */
    suspend fun getTrainerByCode(code: String): Result<User>
}
