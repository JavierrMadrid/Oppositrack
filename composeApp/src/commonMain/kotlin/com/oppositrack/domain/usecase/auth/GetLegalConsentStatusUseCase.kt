package com.oppositrack.domain.usecase.auth

import com.oppositrack.core.domain.NoParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.AuthRepository

/**
 * Comprueba si el usuario actual ya aceptó términos y privacidad.
 */
class GetLegalConsentStatusUseCase(
    private val authRepository: AuthRepository
) : NoParamsUseCase<Boolean>() {

    override suspend fun execute(): Result<Boolean> {
        return Result.success(authRepository.hasAcceptedLegalConsent())
    }
}
