package com.oppositrack.domain.usecase.opposition

import com.oppositrack.core.domain.UseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.repository.OppositionRepository

/**
 * Use case to get a specific physical test by ID
 */
class GetPhysicalTestByIdUseCase(
    private val repository: OppositionRepository
) : UseCase<String, PhysicalTest>() {

    override suspend fun execute(params: String): Result<PhysicalTest> {
        if (params.isBlank()) {
            return Result.error(
                IllegalArgumentException("Physical test ID cannot be empty"),
                "ID de prueba física inválido"
            )
        }

        return repository.getPhysicalTestById(params)
    }
}
