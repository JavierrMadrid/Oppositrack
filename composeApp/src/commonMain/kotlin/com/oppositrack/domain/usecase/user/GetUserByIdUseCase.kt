package com.oppositrack.domain.usecase.user

import com.oppositrack.core.domain.UseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.User
import com.oppositrack.domain.repository.UserRepository

/**
 * Use case to get user details by ID
 * Used to fetch trainer information from client profile
 */
class GetUserByIdUseCase(
    private val userRepository: UserRepository
) : UseCase<String, User> {

    override suspend fun invoke(params: String): Result<User> {
        val userId = params.trim()

        if (userId.isBlank()) {
            return Result.error(
                IllegalArgumentException("User ID is required"),
                "El ID de usuario es requerido"
            )
        }

        return userRepository.getUserById(userId)
    }
}
