package com.oppositrack.domain.usecase.user

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.User
import com.oppositrack.domain.repository.UserRepository

/**
 * Use case to update user's selected opposition and gender
 *
 * Only for CLIENT users. TRAINER users don't have opposition selection.
 *
 * @param userRepository Repository for user operations
 */
class UpdateUserOppositionUseCase(
    private val userRepository: UserRepository
) {
    /**
     * Update the opposition and gender for a user
     *
     * @param params UpdateParams containing userId, oppositionId, and gender
     * @return Result<User> with updated user data
     */
    suspend operator fun invoke(params: Params): Result<User> {
        return userRepository.updateOpposition(
            userId = params.userId,
            oppositionId = params.oppositionId,
            gender = params.gender
        )
    }

    data class Params(
        val userId: String,
        val oppositionId: String?,  // Null to clear opposition
        val gender: com.oppositrack.domain.model.Gender? = null  // Gender for physical test criteria
    )
}
