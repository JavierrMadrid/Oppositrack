package com.oppositrack.domain.model

import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/**
 * Revisión semanal del entrenador sobre un cliente (P-05).
 *
 * Hay como máximo una fila por [clientId] y [weekStart]. [weekStart] es
 * siempre el lunes de la semana ISO (fecha local Europe/Madrid), calculado en
 * dominio con weekStartOf. [reviewedAt] es el momento en que el entrenador
 * marcó la semana como revisada y [notes] un comentario opcional.
 */
data class WeeklyReview(
    val id: String,
    val clientId: String,
    val trainerId: String,
    val weekStart: LocalDate,
    val reviewedAt: Instant,
    val notes: String? = null
)
