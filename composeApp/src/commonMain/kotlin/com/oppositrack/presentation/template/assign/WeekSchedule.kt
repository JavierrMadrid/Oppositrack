package com.oppositrack.presentation.template.assign

import com.oppositrack.domain.util.weekStartOf
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber

/**
 * Fechas que crea la asignación por semanas, calculadas sin tocar la red.
 *
 * Replica a propósito la regla de `AssignTemplateForWeeksUseCase.buildDates`
 * (lunes de la semana de inicio + desplazamiento ISO del día + 7 días por
 * semana, descartando lo anterior al inicio) para poder enseñar el resumen
 * antes de pulsar el botón. `AssignTemplateViewModelTest` comprueba que el
 * resumen coincide con las fechas que devuelve el caso de uso, así que si una
 * de las dos implementaciones cambia, el test falla.
 */
internal fun weekSchedule(
    startDate: LocalDate?,
    weeks: Int,
    daysOfWeek: Set<DayOfWeek>
): List<LocalDate> {
    if (startDate == null) return emptyList()
    if (weeks !in AssignTemplateState.MIN_WEEKS..AssignTemplateState.MAX_WEEKS) return emptyList()
    if (daysOfWeek.isEmpty()) return emptyList()

    val weekStart = weekStartOf(startDate)
    val sortedDays = daysOfWeek.sortedBy { it.isoDayNumber }

    return buildList {
        for (week in 0 until weeks) {
            for (day in sortedDays) {
                val offset = (day.isoDayNumber - 1).toLong() + week * 7L
                val date = LocalDate.fromEpochDays(weekStart.toEpochDays() + offset)
                if (date >= startDate) add(date)
            }
        }
    }
}
