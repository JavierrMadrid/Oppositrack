package com.oppositrack.domain.usecase.plan

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PlanWeekTemplate
import com.oppositrack.domain.repository.TrainingPlanRepository

/**
 * Reemplaza las plantillas de una semana del plan (P-09).
 *
 * Acepta como maximo 7 plantillas (una por dia) y no admite duplicados: el
 * orden de [Params.templateIds] es el orden de las sesiones de la semana.
 */
class SetWeekTemplatesUseCase(
    private val trainingPlanRepository: TrainingPlanRepository
) : ParamsUseCase<SetWeekTemplatesUseCase.Params, List<PlanWeekTemplate>>() {

    data class Params(
        val weekId: String,
        val templateIds: List<String>
    )

    override suspend fun execute(params: Params): Result<List<PlanWeekTemplate>> {
        val weekId = params.weekId.trim()
        if (weekId.isEmpty()) {
            return invalid("Semana no válida")
        }

        val templateIds = params.templateIds.map { it.trim() }
        if (templateIds.any { it.isEmpty() }) {
            return invalid("Plantilla no válida")
        }
        if (templateIds.size > MAX_TEMPLATES_PER_WEEK) {
            return invalid("Una semana no puede tener más de $MAX_TEMPLATES_PER_WEEK plantillas")
        }
        if (templateIds.distinct().size != templateIds.size) {
            return invalid("No puedes repetir la misma plantilla en una semana")
        }

        return trainingPlanRepository.setWeekTemplates(
            weekId = weekId,
            templateIds = templateIds
        )
    }

    private fun invalid(message: String): Result<List<PlanWeekTemplate>> =
        Result.error(IllegalArgumentException(message), message)

    companion object {
        const val MAX_TEMPLATES_PER_WEEK = 7
    }
}
