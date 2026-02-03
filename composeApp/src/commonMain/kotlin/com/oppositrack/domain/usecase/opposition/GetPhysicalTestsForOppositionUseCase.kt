package com.oppositrack.domain.usecase.opposition

import com.oppositrack.core.domain.UseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.repository.OppositionRepository

/**
 * Use case to get all physical tests for a specific opposition
 */
class GetPhysicalTestsForOppositionUseCase(
    private val repository: OppositionRepository
) : UseCase<String, List<PhysicalTest>>() {

    override suspend fun execute(params: String): Result<List<PhysicalTest>> {
        if (params.isBlank()) {
            return Result.error(
                IllegalArgumentException("Opposition ID cannot be empty"),
                "ID de oposición inválido"
            )
        }

        return repository.getPhysicalTestsForOpposition(params)
    }
}
