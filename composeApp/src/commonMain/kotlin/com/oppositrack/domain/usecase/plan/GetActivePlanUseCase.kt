package com.oppositrack.domain.usecase.plan

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.repository.TrainingPlanRepository

/**
 * Devuelve el plan activo de un cliente con semanas y plantillas (P-09/P-10).
 *
 * RLS decide que puede ver la sesion: el entrenador autor ve el borrador y el
 * publicado; el cliente solo ve el publicado (P-10). Si no hay plan, el
 * resultado es exito con null.
 */
class GetActivePlanUseCase(
    private val trainingPlanRepository: TrainingPlanRepository
) : ParamsUseCase<GetActivePlanUseCase.Params, TrainingPlan?>() {

    data class Params(val clientId: String)

    override suspend fun execute(params: Params): Result<TrainingPlan?> {
        val clientId = params.clientId.trim()
        if (clientId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("clientId vacío"),
                "Cliente no válido"
            )
        }
        return trainingPlanRepository.getActivePlan(clientId)
    }
}
