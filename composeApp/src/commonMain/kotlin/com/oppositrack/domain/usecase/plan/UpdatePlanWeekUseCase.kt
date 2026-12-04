package com.oppositrack.domain.usecase.plan

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PlanWeek
import com.oppositrack.domain.model.TrainingBlock
import com.oppositrack.domain.repository.TrainingPlanRepository

/**
 * Edita el bloque, el foco y las notas de una semana del plan (P-09).
 *
 * El texto se recorta y un valor en blanco se guarda como null para poder
 * limpiar el foco o las notas. RLS comprueba que la semana pertenece a un plan
 * del entrenador de la sesion.
 */
class UpdatePlanWeekUseCase(
    private val trainingPlanRepository: TrainingPlanRepository
) : ParamsUseCase<UpdatePlanWeekUseCase.Params, PlanWeek>() {

    data class Params(
        val weekId: String,
        val block: TrainingBlock,
        val focus: String? = null,
        val notes: String? = null
    )

    override suspend fun execute(params: Params): Result<PlanWeek> {
        val weekId = params.weekId.trim()
        if (weekId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("weekId vacío"),
                "Semana no válida"
            )
        }

        val focus = params.focus?.trim()?.takeIf { it.isNotEmpty() }
        val notes = params.notes?.trim()?.takeIf { it.isNotEmpty() }

        return trainingPlanRepository.updateWeek(
            weekId = weekId,
            block = params.block,
            focus = focus,
            notes = notes
        )
    }
}
