package com.oppositrack.domain.usecase.plan

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.repository.TrainingPlanRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Publica un plan en DRAFT para que el cliente lo vea (P-10).
 *
 * Valida que la sesión sea de entrenador y delega en el repositorio, que
 * cambia el estado solo si el plan está en DRAFT (update atómico filtrado por
 * estado). Un plan PUBLISHED o ARCHIVED devuelve error con un mensaje claro.
 * La propiedad del plan la impone RLS: solo el entrenador autor actualiza.
 */
class PublishPlanUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val trainingPlanRepository: TrainingPlanRepository
) : ParamsUseCase<PublishPlanUseCase.Params, TrainingPlan>() {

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
                currentUser.message ?: "No se pudo publicar el plan: inicia sesión de nuevo"
            )
        } ?: return invalid("No se pudo publicar el plan: inicia sesión de nuevo")

        if (!user.isTrainer) {
            return invalid("Solo un entrenador puede publicar el plan")
        }

        return trainingPlanRepository.publish(planId)
    }

    private fun invalid(message: String): Result<TrainingPlan> =
        Result.error(IllegalArgumentException(message), message)
}
