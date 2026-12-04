package com.oppositrack.presentation.trainer.plan

import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlin.math.ceil

/**
 * Utilidades puras de presentación del plan de entrenamiento (P-09).
 *
 * Se mantienen sin Compose ni reloj para poder probarlas con fechas fijas y
 * compartirlas entre la tarjeta de la ficha, el diálogo de generación y el
 * editor de semanas.
 */

/** Fecha corta en castellano: `9 dic 2026`. */
fun formatPlanDate(date: LocalDate): String =
    "${date.day} ${monthShort(date.month)} ${date.year}"

/** Rango de una semana (lunes a domingo): `9 – 15 dic` o `30 nov – 6 dic`. */
fun formatPlanWeekRange(weekStart: LocalDate): String {
    val end = LocalDate.fromEpochDays(weekStart.toEpochDays() + 6)
    return if (weekStart.month == end.month) {
        "${weekStart.day} – ${end.day} ${monthShort(end.month)}"
    } else {
        "${weekStart.day} ${monthShort(weekStart.month)} – ${end.day} ${monthShort(end.month)}"
    }
}

/** Último día del plan: el domingo de la última semana. */
fun planEndDate(startDate: LocalDate, totalWeeks: Int): LocalDate =
    LocalDate.fromEpochDays(startDate.toEpochDays() + 7L * totalWeeks - 1)

/**
 * Semanas que caben entre el inicio y el examen, redondeando hacia arriba y
 * acotadas al rango que admite el caso de uso (4..24). Null si el examen no es
 * posterior al inicio.
 */
fun planWeeksUntil(startDate: LocalDate, examDate: LocalDate): Int? {
    val days = examDate.toEpochDays() - startDate.toEpochDays()
    if (days <= 0L) return null
    val weeks = ceil(days.toDouble() / 7.0).toInt()
    return weeks.coerceIn(
        GeneratePlanViewModel.MIN_WEEKS,
        GeneratePlanViewModel.MAX_WEEKS
    )
}

private fun monthShort(month: Month): String = when (month) {
    Month.JANUARY -> "ene"
    Month.FEBRUARY -> "feb"
    Month.MARCH -> "mar"
    Month.APRIL -> "abr"
    Month.MAY -> "may"
    Month.JUNE -> "jun"
    Month.JULY -> "jul"
    Month.AUGUST -> "ago"
    Month.SEPTEMBER -> "sep"
    Month.OCTOBER -> "oct"
    Month.NOVEMBER -> "nov"
    Month.DECEMBER -> "dic"
}
