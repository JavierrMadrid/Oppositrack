package com.oppositrack.domain.usecase.goal

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TestGoal
import com.oppositrack.domain.repository.TestGoalRepository

/**
 * Use case to load the personal goals of a client (F-02).
 */
class GetTestGoalsUseCase(
    private val testGoalRepository: TestGoalRepository
) : ParamsUseCase<GetTestGoalsUseCase.Params, List<TestGoal>>() {

    data class Params(
        val clientId: String
    )

    override suspend fun execute(params: Params): Result<List<TestGoal>> {
        if (params.clientId.isBlank()) {
            return Result.error(
                IllegalArgumentException("clientId vacío"),
                "No se pudieron cargar los objetivos: cliente no válido"
            )
        }

        return testGoalRepository.getTestGoals(params.clientId)
    }
}
