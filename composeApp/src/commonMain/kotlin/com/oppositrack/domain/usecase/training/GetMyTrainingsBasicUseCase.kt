package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.repository.TrainingRepository

/**
 * Lightweight variant of GetMyTrainingsUseCase.
 *
 * Returns trainings WITHOUT loading exercises / comments / attachments.
 * Costs 1 DB query instead of 1 + N×3.
 *
 * Use this for views that only need basic training metadata
 * (e.g. monthly calendar grid, reactive update emissions).
 */
class GetMyTrainingsBasicUseCase(
    private val trainingRepository: TrainingRepository
) : ParamsUseCase<GetMyTrainingsBasicUseCase.Params, List<Training>>() {

    data class Params(
        val clientId: String,
        val status: TrainingStatus? = null
    )

    override suspend fun execute(params: Params): Result<List<Training>> =
        trainingRepository.getTrainingsForClientBasic(params.clientId, params.status)
}
