package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TrainingExercise
import com.oppositrack.domain.repository.TrainingRepository

/**
 * Use case to check/uncheck one exercise during a session (F-08).
 */
class SetExerciseCompletedUseCase(
    private val trainingRepository: TrainingRepository
) : ParamsUseCase<SetExerciseCompletedUseCase.Params, TrainingExercise>() {

    data class Params(
        val trainingId: String,
        val exerciseId: String,
        val completed: Boolean
    )

    override suspend fun execute(params: Params): Result<TrainingExercise> {
        val trainingId = params.trainingId.trim()
        val exerciseId = params.exerciseId.trim()

        if (trainingId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("trainingId requerido"),
                "El ID del entrenamiento es requerido"
            )
        }
        if (exerciseId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("exerciseId requerido"),
                "El ID del ejercicio es requerido"
            )
        }

        return trainingRepository.setExerciseCompleted(
            trainingId = trainingId,
            exerciseId = exerciseId,
            completed = params.completed
        )
    }
}
