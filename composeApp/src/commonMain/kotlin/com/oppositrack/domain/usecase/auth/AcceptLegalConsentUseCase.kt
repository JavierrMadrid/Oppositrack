package com.oppositrack.domain.usecase.auth

import com.oppositrack.core.domain.NoParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.AuthRepository

/**
 * Guarda el consentimiento legal del usuario actual.
 */
class AcceptLegalConsentUseCase(
    private val authRepository: AuthRepository
) : NoParamsUseCase<Unit>() {

    override suspend fun execute(): Result<Unit> = authRepository.acceptLegalConsent()
}
