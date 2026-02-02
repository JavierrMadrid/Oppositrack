package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingExercise
import com.oppositrack.domain.repository.TrainingRepository
import kotlinx.datetime.Instant

/**
 * Use case to create a new training
 */
class CreateTrainingUseCase(
    private val trainingRepository: TrainingRepository
) : ParamsUseCase<CreateTrainingUseCase.Params, Training>() {

    data class Params(
        val clientId: String,
        val trainerId: String?,
        val groupId: String?,
        val title: String,
        val description: String?,
        val scheduledDate: Instant,
        val exercises: List<TrainingExercise>
    )

    override suspend fun execute(params: Params): Result<Training> {
        // Validate
        if (params.title.isBlank()) {
            return Result.error(
                IllegalArgumentException("Título vacío"),
                "El entrenamiento debe tener un título"
            )
        }

        if (params.exercises.isEmpty()) {
            return Result.error(
                IllegalArgumentException("Sin ejercicios"),
                "El entrenamiento debe tener al menos un ejercicio"
            )
        }

        return trainingRepository.createTraining(
            clientId = params.clientId,
            trainerId = params.trainerId,
            groupId = params.groupId,
            title = params.title,
            description = params.description,
            scheduledDate = params.scheduledDate,
            exercises = params.exercises
        )
    }
}
