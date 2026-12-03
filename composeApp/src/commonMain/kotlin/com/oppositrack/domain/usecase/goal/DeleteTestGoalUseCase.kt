package com.oppositrack.domain.usecase.goal

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.TestGoalRepository

/**
 * Use case to delete the client's goal for a physical test (F-02).
 */
class DeleteTestGoalUseCase(
    private val testGoalRepository: TestGoalRepository
) : ParamsUseCase<DeleteTestGoalUseCase.Params, Unit>() {

    data class Params(
        val clientId: String,
        val physicalTestId: String
    )

    override suspend fun execute(params: Params): Result<Unit> {
        if (params.clientId.isBlank()) {
            return Result.error(
                IllegalArgumentException("clientId vacío"),
                "No se pudo eliminar el objetivo: cliente no válido"
            )
        }

        if (params.physicalTestId.isBlank()) {
            return Result.error(
                IllegalArgumentException("physicalTestId vacío"),
                "No se pudo eliminar el objetivo: prueba no válida"
            )
        }

        return testGoalRepository.deleteTestGoal(
            clientId = params.clientId,
            physicalTestId = params.physicalTestId
        )
    }
}
