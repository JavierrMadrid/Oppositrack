package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.repository.TrainingRepository

/**
 * Use case to get detailed information about a specific training
 * including exercises, comments, and attachments
 */
class GetTrainingDetailUseCase(
    private val trainingRepository: TrainingRepository
) : ParamsUseCase<GetTrainingDetailUseCase.Params, Training>() {

    data class Params(
        val trainingId: String
    )

    override suspend fun execute(params: Params): Result<Training> {
        return trainingRepository.getTrainingById(params.trainingId)
    }
}
