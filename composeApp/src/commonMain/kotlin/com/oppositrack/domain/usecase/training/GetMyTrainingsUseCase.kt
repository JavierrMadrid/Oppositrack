package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.repository.TrainingRepository

/**
 * Use case to get trainings for a client
 */
class GetMyTrainingsUseCase(
    private val trainingRepository: TrainingRepository
) : ParamsUseCase<GetMyTrainingsUseCase.Params, List<Training>>() {

    data class Params(
        val clientId: String,
        val status: TrainingStatus? = null
    )

    override suspend fun execute(params: Params): Result<List<Training>> {
        return trainingRepository.getTrainingsForClient(params.clientId, params.status)
    }
}
