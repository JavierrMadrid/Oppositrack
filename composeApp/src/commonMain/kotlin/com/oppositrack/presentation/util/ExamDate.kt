package com.oppositrack.presentation.util

import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

/**
 * Formato corto de fecha en español para la fecha de examen (F-01).
 *
 * Se escribe a mano en lugar de usar APIs de localización porque el proyecto
 * no incluye un formateador multiplataforma y las abreviaturas de mes son
 * estables en castellano: "12 mar 2027".
 */
fun formatExamDateShort(date: LocalDate): String {
    val month = when (date.month) {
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
    return "${date.day} $month ${date.year}"
}
