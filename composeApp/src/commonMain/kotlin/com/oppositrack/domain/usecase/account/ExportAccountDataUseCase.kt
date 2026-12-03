package com.oppositrack.domain.usecase.account

import com.oppositrack.core.domain.NoParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.AccountDataRepository

/**
 * Exporta todos los datos personales del usuario en JSON.
 */
class ExportAccountDataUseCase(
    private val repository: AccountDataRepository
) : NoParamsUseCase<String>() {

    override suspend fun execute(): Result<String> = repository.exportData()
}
