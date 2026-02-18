package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.TrainingRepository

/**
 * Use case to delete a training
 *
 * When a training is deleted:
 * - training_exercises are automatically deleted (CASCADE in DB)
 * - test_results have training_id set to null (CASCADE SET NULL)
 * - Attachments and comments are also deleted (CASCADE)
 *
 * Permissions:
 * - Client can delete their own trainings (client_id = current_user_id)
 * - Trainer can delete trainings they created (trainer_id = current_user_id)
 * - RLS policy already enforces this at DB level
 */
class DeleteTrainingUseCase(
    private val trainingRepository: TrainingRepository
) : ParamsUseCase<String, Unit>() {

    override suspend fun execute(params: String): Result<Unit> {
        if (params.isBlank()) {
            return Result.error(
                IllegalArgumentException("Training ID cannot be blank"),
                "ID del entrenamiento inválido"
            )
        }

        return trainingRepository.deleteTraining(trainingId = params)
    }
}
