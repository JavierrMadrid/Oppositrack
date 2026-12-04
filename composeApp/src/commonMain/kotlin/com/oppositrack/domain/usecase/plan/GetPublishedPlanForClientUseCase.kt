package com.oppositrack.domain.usecase.plan

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.repository.TrainingPlanRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Devuelve el plan PUBLISHED del cliente con semanas, plantillas y el nombre
 * del entrenador resuelto (P-10).
 *
 * Valida que la sesión sea de cliente y que [Params.clientId] sea el propio:
 * un cliente no consulta el plan de otro y un entrenador usa
 * [GetActivePlanUseCase]. Si el cliente no tiene plan publicado, el resultado
 * es éxito con null. RLS y el filtro del repositorio ocultan los DRAFT.
 */
class GetPublishedPlanForClientUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val trainingPlanRepository: TrainingPlanRepository
) : ParamsUseCase<GetPublishedPlanForClientUseCase.Params, TrainingPlan?>() {

    data class Params(val clientId: String)

    override suspend fun execute(params: Params): Result<TrainingPlan?> {
        val clientId = params.clientId.trim()
        if (clientId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("clientId vacío"),
                "Cliente no válido"
            )
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo cargar el plan: inicia sesión de nuevo"
            )
        } ?: return Result.error(
            IllegalStateException("No session"),
            "No se pudo cargar el plan: inicia sesión de nuevo"
        )

        if (!user.isClient) {
            return Result.error(
                IllegalArgumentException("La sesión no es de cliente"),
                "Solo un cliente puede consultar su plan publicado"
            )
        }
        if (user.id != clientId) {
            return Result.error(
                IllegalArgumentException("Cliente ajeno"),
                "No puedes consultar el plan de otro cliente"
            )
        }

        return trainingPlanRepository.getPublishedPlanForClient(clientId)
    }
}
