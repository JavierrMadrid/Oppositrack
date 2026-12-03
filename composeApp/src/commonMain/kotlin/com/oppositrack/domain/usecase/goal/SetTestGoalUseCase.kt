package com.oppositrack.domain.usecase.goal

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TestGoal
import com.oppositrack.domain.repository.TestGoalRepository

/**
 * Use case to create or update the client's goal for a physical test (F-02).
 *
 * The target must be a finite number greater than zero.
 */
class SetTestGoalUseCase(
    private val testGoalRepository: TestGoalRepository
) : ParamsUseCase<SetTestGoalUseCase.Params, TestGoal>() {

    data class Params(
        val clientId: String,
        val physicalTestId: String,
        val targetValue: Double
    )

    override suspend fun execute(params: Params): Result<TestGoal> {
        if (params.clientId.isBlank()) {
            return Result.error(
                IllegalArgumentException("clientId vacío"),
                "No se pudo guardar el objetivo: cliente no válido"
            )
        }

        if (params.physicalTestId.isBlank()) {
            return Result.error(
                IllegalArgumentException("physicalTestId vacío"),
                "No se pudo guardar el objetivo: prueba no válida"
            )
        }

        if (!params.targetValue.isFinite() || params.targetValue <= 0.0) {
            return Result.error(
                IllegalArgumentException("targetValue no válido"),
                "El objetivo debe ser un número mayor que cero"
            )
        }

        return testGoalRepository.setTestGoal(
            clientId = params.clientId,
            physicalTestId = params.physicalTestId,
            targetValue = params.targetValue
        )
    }
}
