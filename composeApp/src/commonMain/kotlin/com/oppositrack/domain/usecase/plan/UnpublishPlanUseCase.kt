package com.oppositrack.domain.usecase.plan

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.repository.TrainingPlanRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Despublica un plan PUBLISHED y lo devuelve a DRAFT para poder editarlo
 * (P-10).
 *
 * Valida que la sesión sea de entrenador y delega en el repositorio, que
 * cambia el estado solo si el plan está en PUBLISHED (update atómico filtrado
 * por estado). Un plan DRAFT o ARCHIVED devuelve error. RLS limita la
 * escritura al entrenador autor.
 */
class UnpublishPlanUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val trainingPlanRepository: TrainingPlanRepository
) : ParamsUseCase<UnpublishPlanUseCase.Params, TrainingPlan>() {

    data class Params(val planId: String)

    override suspend fun execute(params: Params): Result<TrainingPlan> {
        val planId = params.planId.trim()
        if (planId.isEmpty()) {
            return invalid("Plan no válido")
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo despublicar el plan: inicia sesión de nuevo"
            )
        } ?: return invalid("No se pudo despublicar el plan: inicia sesión de nuevo")

        if (!user.isTrainer) {
            return invalid("Solo un entrenador puede despublicar el plan")
        }

        return trainingPlanRepository.unpublish(planId)
    }

    private fun invalid(message: String): Result<TrainingPlan> =
        Result.error(IllegalArgumentException(message), message)
}
