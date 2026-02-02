package com.oppositrack.domain.usecase.auth

import com.oppositrack.core.domain.NoParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.User
import com.oppositrack.domain.repository.AuthRepository

/**
 * Use case to get the current authenticated user
 */
class GetCurrentUserUseCase(
    private val authRepository: AuthRepository
) : NoParamsUseCase<User?>() {

    override suspend fun execute(): Result<User?> {
        return authRepository.getCurrentUser()
    }
}
