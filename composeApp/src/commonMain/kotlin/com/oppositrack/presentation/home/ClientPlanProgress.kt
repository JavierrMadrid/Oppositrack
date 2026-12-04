package com.oppositrack.presentation.home

import com.oppositrack.domain.model.PlanWeek
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.util.weekStartOf
import kotlinx.datetime.LocalDate

/**
 * P-10 · vista de la semana en curso del plan publicado del cliente.
 *
 * resolveClientPlanProgress es pura: recibe la fecha de hoy ya resuelta para
 * poder probarse con fechas fijas. No calcula días ni índices a mano: compara
 * el lunes de la semana de hoy (weekStartOf) con el weekStart de cada semana,
 * que es la misma aritmética que usa el resto de la app.
 *
 * Fases:
 *  - ClientPlanPhase.NOT_STARTED: hoy es anterior al inicio del plan.
 *  - ClientPlanPhase.ACTIVE: hay una semana del plan para la semana actual.
 *  - ClientPlanPhase.FINISHED: hoy es posterior a la fecha de examen.
 */
enum class ClientPlanPhase { NOT_STARTED, ACTIVE, FINISHED }

data class ClientPlanProgress(
    val plan: TrainingPlan,
    val phase: ClientPlanPhase,
    /** Semana que contiene hoy; null antes de empezar o al terminar. */
    val currentWeek: PlanWeek?
) {
    /** Número de la semana actual (X en "Semana X de Y"). */
    val weekNumber: Int? get() = currentWeek?.weekNumber

    /** Total de semanas del plan (Y en "Semana X de Y"). */
    val totalWeeks: Int get() = plan.totalWeeks

    /** Sesiones (plantillas) asignadas a la semana actual. */
    val sessionsThisWeek: Int get() = currentWeek?.templates?.size ?: 0

    val trainerName: String? get() = plan.trainerName
}

/**
 * Resuelve la fase y la semana actual del plan para today.
 *
 * Solo se considera ACTIVE si existe una semana cuyo weekStart sea igual o
 * anterior al lunes de hoy; así una lista de semanas incompleta nunca pinta una
 * semana futura como actual. La última semana candidata gana, de modo que el
 * índice sigue siendo correcto aunque falte alguna fila intermedia.
 */
fun resolveClientPlanProgress(
    plan: TrainingPlan,
    today: LocalDate
): ClientPlanProgress {
    val currentMonday = weekStartOf(today)
    val firstMonday = weekStartOf(plan.startDate)

    val phase = when {
        today > plan.examDate -> ClientPlanPhase.FINISHED
        currentMonday < firstMonday -> ClientPlanPhase.NOT_STARTED
        else -> ClientPlanPhase.ACTIVE
    }

    val currentWeek = if (phase == ClientPlanPhase.ACTIVE) {
        plan.weeks
            .filter { weekStartOf(it.weekStart) <= currentMonday }
            .maxByOrNull { it.weekStart }
    } else {
        null
    }

    return ClientPlanProgress(
        plan = plan,
        phase = phase,
        currentWeek = currentWeek
    )
}
