package com.oppositrack.domain.usecase.auth

import com.oppositrack.core.domain.NoParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.AuthRepository
import com.oppositrack.domain.repository.UserRepository

/**
 * Clears the Supabase session and the local user cache.
 */
class LogoutUseCase(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) : NoParamsUseCase<Unit>() {

    override suspend fun execute(): Result<Unit> {
        val result = authRepository.logout()
        userRepository.clearCache()
        return result
    }
}
