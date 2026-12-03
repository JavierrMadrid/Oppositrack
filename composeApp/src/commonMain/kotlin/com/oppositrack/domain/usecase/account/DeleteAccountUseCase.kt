package com.oppositrack.domain.usecase.account

import com.oppositrack.core.domain.NoParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.AccountDataRepository

/**
 * Elimina la cuenta del usuario y sus datos en el servidor.
 */
class DeleteAccountUseCase(
    private val repository: AccountDataRepository
) : NoParamsUseCase<Unit>() {

    override suspend fun execute(): Result<Unit> = repository.deleteAccount()
}
