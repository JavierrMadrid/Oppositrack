package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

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
        socialLinks: List<String>? = null,
        additionalInfo: String? = null
    ): Result<User>

    /**
     * Update user's selected opposition, gender and age (CLIENT only)
     */
    suspend fun updateOpposition(
        userId: String,
        oppositionId: String?,
        gender: com.oppositrack.domain.model.Gender? = null,
        age: Int? = null
    ): Result<User>

    /**
     * Update the client's exam/call date (F-01)
     *
     * @param userId Client user ID
     * @param examDate Exam date, or null to clear it
     * @return Result with updated user or error
     */
    suspend fun updateExamDate(userId: String, examDate: LocalDate?): Result<User>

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
     * Carga en lote los perfiles indicados en una sola consulta (id IN (...)).
     *
     * Lista vacía → lista vacía. Los perfiles que no existan se omiten. Se usa
     * para resolver fecha de examen y oposición de varios clientes sin N+1
     * (P-11).
     */
    suspend fun getUsersByIds(userIds: List<String>): Result<List<User>>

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
     * Clears the in-memory user and client caches.
     * Called on logout so data from one session is never shown to another.
     */
    fun clearCache()

}
