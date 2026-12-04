package com.oppositrack.presentation.util

import com.oppositrack.presentation.stats.monthAbbreviation
import kotlinx.datetime.LocalDate

/**
 * P-12 · formatos de semana para la programación de entrenamientos.
 *
 * Se apoyan en [monthAbbreviation] (ya en español y sin dependencias de
 * plataforma) para no repetir una cuarta tabla de meses.
 */

/** "2 dic": día y mes abreviado, sin año. */
fun formatDayMonthShort(date: LocalDate): String =
    "${date.day} ${monthAbbreviation(date.month)}"

/**
 * Rango de siete días desde [weekStart]: "24 – 30 nov" si el rango cae en el
 * mismo mes y "30 nov – 6 dic" cuando cruza de mes.
 */
fun formatWeekRange(weekStart: LocalDate): String {
    val weekEnd = LocalDate.fromEpochDays(weekStart.toEpochDays() + 6)
    return if (weekStart.month == weekEnd.month) {
        "${weekStart.day} – ${weekEnd.day} ${monthAbbreviation(weekEnd.month)}"
    } else {
        "${formatDayMonthShort(weekStart)} – ${formatDayMonthShort(weekEnd)}"
    }
}

/**
 * Lista corta de fechas: "30 nov, 2 dic, 4 dic…". [max] limita cuántas se
 * escriben antes de los puntos suspensivos para que la línea no se desborde.
 */
fun formatShortDateList(dates: List<LocalDate>, max: Int = 3): String {
    if (dates.isEmpty()) return ""
    val shown = dates.take(max).joinToString(", ") { formatDayMonthShort(it) }
    return if (dates.size > max) "$shown…" else shown
}
