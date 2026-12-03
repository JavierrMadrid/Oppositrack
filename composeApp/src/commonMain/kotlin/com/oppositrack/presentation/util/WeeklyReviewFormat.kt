package com.oppositrack.presentation.util

import com.oppositrack.domain.util.APP_TIME_ZONE
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * P-05 · formatos de la revisión semanal.
 *
 * [reviewedAt] llega como instante UTC: se pasa a la zona de producto
 * (Europe/Madrid) antes de escribir el día para que "Revisado el ..." coincida
 * con el día que vio el entrenador. La semana (el lunes) la calcula siempre el
 * dominio con `weekStartOf` / `currentWeekStart`; aquí solo se pinta.
 */

/** "3 dic 2026": fecha legible en español del momento de la revisión. */
fun formatReviewDate(
    reviewedAt: Instant,
    zone: TimeZone = APP_TIME_ZONE
): String = formatExamDateShort(reviewedAt.toLocalDateTime(zone).date)

/** "Semana del 1 dic 2026": etiqueta de la semana revisada. */
fun formatReviewWeekLabel(weekStart: LocalDate): String =
    "Semana del ${formatExamDateShort(weekStart)}"
