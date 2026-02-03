package com.oppositrack.domain.usecase.opposition

import com.oppositrack.core.domain.UseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.OppositionType
import com.oppositrack.domain.repository.OppositionRepository

/**
 * Use case to get a specific opposition by ID
 */
class GetOppositionByIdUseCase(
    private val repository: OppositionRepository
) : UseCase<String, OppositionType>() {

    override suspend fun execute(params: String): Result<OppositionType> {
        if (params.isBlank()) {
            return Result.error(
                IllegalArgumentException("Opposition ID cannot be empty"),
                "ID de oposición inválido"
            )
        }

        return repository.getOppositionById(params)
    }
}
