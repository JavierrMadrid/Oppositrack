package com.oppositrack.domain.model

import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/**
 * Plan de entrenamiento por semanas que un entrenador prepara para un cliente
 * (P-09). Nace siempre como borrador ([PlanStatus.DRAFT]) y no se publica solo:
 * la publicacion y la vista del cliente llegan en P-10.
 *
 * Un cliente tiene como maximo un plan activo (DRAFT o PUBLISHED) gracias al
 * indice unico parcial de training_plans. Los planes ARCHIVED quedan como
 * historico y no ocupan ese hueco.
 *
 * [startDate] es el lunes de la primera semana. [examDate] orienta el plan
 * inverso: la semana que contiene el examen se marca con [TrainingBlock.EXAM]
 * y la inmediatamente anterior con [TrainingBlock.TAPER].
 *
 * [trainerName] lo resuelve la capa de datos contra profiles al leer el plan
 * (P-10) para que el cliente vea "preparada por [entrenador]" sin otra query.
 * Puede ser null si el nombre no esta disponible.
 */
data class TrainingPlan(
    val id: String,
    val clientId: String,
    val trainerId: String,
    val name: String,
    val examDate: LocalDate,
    val startDate: LocalDate,
    val totalWeeks: Int,
    val status: PlanStatus = PlanStatus.DRAFT,
    val weeks: List<PlanWeek> = emptyList(),
    val createdAt: Instant = Clock.System.now(),
    val updatedAt: Instant = Clock.System.now(),
    val trainerName: String? = null
) {
    val isDraft: Boolean
        get() = status == PlanStatus.DRAFT

    val isPublished: Boolean
        get() = status == PlanStatus.PUBLISHED
}

/**
 * Semana de un plan. [weekStart] siempre es lunes y [weekNumber] empieza en 1.
 * [focus] y [notes] son texto libre editable por el entrenador; [templates]
 * son las plantillas de sesion asignadas, en orden.
 */
data class PlanWeek(
    val id: String,
    val planId: String,
    val weekNumber: Int,
    val weekStart: LocalDate,
    val block: TrainingBlock,
    val focus: String? = null,
    val notes: String? = null,
    val templates: List<PlanWeekTemplate> = emptyList()
)

/**
 * Plantilla asignada a una semana del plan. [templateId] puede ser null si la
 * plantilla original se borro (la FK usa "on delete set null"); el resto de la
 * fila se conserva para no perder el orden de la semana.
 */
data class PlanWeekTemplate(
    val id: String,
    val planWeekId: String,
    val templateId: String?,
    val sortOrder: Int
)

enum class PlanStatus(val label: String) {
    DRAFT("Borrador"),
    PUBLISHED("Publicado"),
    ARCHIVED("Archivado")
}

/** Bloque de periodizacion de una semana del plan (P-09). */
enum class TrainingBlock(val label: String) {
    BASE("Base"),
    BUILD("Construcción"),
    PEAK("Pico"),
    TAPER("Descarga"),
    EXAM("Examen")
}

/** Etiqueta en espanol para mostrar el estado del plan. */
fun PlanStatus.displayName(): String = label

/** Etiqueta en espanol para mostrar el bloque de la semana. */
fun TrainingBlock.displayName(): String = label
