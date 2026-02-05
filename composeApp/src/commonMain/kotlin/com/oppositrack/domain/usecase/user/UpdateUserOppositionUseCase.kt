package com.oppositrack.domain.usecase.user

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.User
import com.oppositrack.domain.repository.UserRepository

/**
 * Use case to update user's selected opposition
 *
 * Only for CLIENT users. TRAINER users don't have opposition selection.
 *
 * @param userRepository Repository for user operations
 */
class UpdateUserOppositionUseCase(
    private val userRepository: UserRepository
) {
    /**
     * Update the opposition for a user
     *
     * @param params UpdateParams containing userId and oppositionId
     * @return Result<User> with updated user data
     */
    suspend operator fun invoke(params: Params): Result<User> {
        return userRepository.updateOpposition(
            userId = params.userId,
            oppositionId = params.oppositionId
        )
    }

    data class Params(
        val userId: String,
        val oppositionId: String?  // Null to clear opposition
    )
}
