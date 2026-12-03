package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.repository.TrainingRepository

/**
 * Use case to start a session (F-08). Persists the real start time so the
 * timer survives leaving the detail screen.
 */
class StartTrainingSessionUseCase(
    private val trainingRepository: TrainingRepository
) : ParamsUseCase<StartTrainingSessionUseCase.Params, Training>() {

    data class Params(val trainingId: String)

    override suspend fun execute(params: Params): Result<Training> {
        val trainingId = params.trainingId.trim()
        if (trainingId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("trainingId requerido"),
                "El ID del entrenamiento es requerido"
            )
        }
        return trainingRepository.startTrainingSession(trainingId)
    }
}
