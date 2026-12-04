package com.oppositrack.domain.usecase.plan

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.TrainingPlanRepository

/**
 * Borra un plan en DRAFT (P-09). Un plan publicado o archivado no se borra por
 * esta via: P-10 anadira despublicar/archivar.
 */
class DeletePlanDraftUseCase(
    private val trainingPlanRepository: TrainingPlanRepository
) : ParamsUseCase<DeletePlanDraftUseCase.Params, Unit>() {

    data class Params(val planId: String)

    override suspend fun execute(params: Params): Result<Unit> {
        val planId = params.planId.trim()
        if (planId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("planId vacío"),
                "Plan no válido"
            )
        }
        return trainingPlanRepository.deleteDraft(planId)
    }
}
