package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.repository.TrainingRepository

/**
 * Use case to mark a training as completed
 * Sets status to COMPLETED and records completion timestamp
 */
class CompleteTrainingUseCase(
    private val trainingRepository: TrainingRepository
) : ParamsUseCase<CompleteTrainingUseCase.Params, Training>() {

    data class Params(
        val trainingId: String
    )

    override suspend fun execute(params: Params): Result<Training> {
        return trainingRepository.completeTraining(params.trainingId)
    }
}
