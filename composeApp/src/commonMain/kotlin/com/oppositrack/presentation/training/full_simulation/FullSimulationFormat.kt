package com.oppositrack.presentation.training.full_simulation

import com.oppositrack.domain.model.FullSimulationSummary
import com.oppositrack.domain.model.TestUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Helpers puros de F-03 / F-04.
 *
 * Se mantienen fuera de los composables para poder probarlos sin Compose y para
 * que la pantalla no repita reglas de formato de fechas y marcas.
 */

/** Título propuesto al abrir el formulario de simulacro. */
const val DEFAULT_FULL_SIMULATION_TITLE = "Simulacro completo"

/** Hora local fija del simulacro: todas las pruebas caen a la misma hora. */
const val FULL_SIMULATION_HOUR = 9

/** Longitud máxima del título que acepta [com.oppositrack.domain.usecase.simulation.CreateFullSimulationUseCase]. */
const val MAX_FULL_SIMULATION_TITLE_LENGTH = 100

/**
 * Fecha por defecto del formulario: hoy a las 09:00 en la zona del dispositivo.
 * Si el usuario elige otro día, la hora se mantiene.
 */
fun defaultFullSimulationDate(
    now: Instant = Clock.System.now(),
    zone: TimeZone = TimeZone.currentSystemDefault()
): Instant = now.toLocalDateTime(zone).date
    .atTime(FULL_SIMULATION_HOUR, 0)
    .toInstant(zone)

/**
 * Fecha legible del simulacro: "Jue, 3 dic 2026 · 09:00".
 */
fun simulationDateLabel(
    instant: Instant,
    zone: TimeZone = TimeZone.currentSystemDefault()
): String {
    val local = instant.toLocalDateTime(zone)
    val hour = local.hour.toString().padStart(2, '0')
    val minute = local.minute.toString().padStart(2, '0')
    return buildString {
        append(weekdayAbbreviation(local.dayOfWeek))
        append(", ")
        append(local.day)
        append(' ')
        append(monthAbbreviation(local.month))
        append(' ')
        append(local.year)
        append(" · ")
        append(hour)
        append(':')
        append(minute)
    }
}

/**
 * Nombre de la unidad de medida para listados y chips.
 */
fun testUnitLabel(unit: TestUnit): String = when (unit) {
    TestUnit.TIME -> "Tiempo"
    TestUnit.REPETITIONS -> "Repeticiones"
    TestUnit.DISTANCE -> "Distancia"
    TestUnit.POINTS -> "Puntos"
    TestUnit.CENTIMETERS -> "Centímetros"
}

/**
 * Marca con su unidad: "1min 5s", "12 reps", "100.5 m", "78 cm", "15 pts".
 *
 * Cuando la unidad no se ha podido resolver se muestra solo el número, para no
 * inventar una unidad que el resumen no trae.
 */
fun formatSimulationMark(value: Double, unit: TestUnit?): String = when (unit) {
    TestUnit.TIME -> formatSimulationTime(value)
    TestUnit.REPETITIONS -> "${value.toInt()} reps"
    TestUnit.DISTANCE -> "${formatSimulationDecimal(value)} m"
    TestUnit.CENTIMETERS -> "${formatSimulationDecimal(value)} cm"
    TestUnit.POINTS -> "${formatSimulationDecimal(value)} pts"
    null -> formatSimulationDecimal(value)
}

/** Estado global del simulacro, derivado de los contadores del resumen. */
enum class SimulationGlobalStatus {
    /** Ninguna prueba tiene marca todavía. */
    PENDING,

    /** Hay alguna prueba apta, pero también pendientes y ningún suspenso. */
    PARTIAL,

    /** Alguna prueba tiene marca y no se ha superado. */
    FAILED,

    /** Todas las pruebas tienen marca y están aptas. */
    PASSED
}

fun simulationGlobalStatus(summary: FullSimulationSummary): SimulationGlobalStatus = when {
    summary.total > 0 && summary.passedCount == summary.total -> SimulationGlobalStatus.PASSED
    summary.failedCount > 0 -> SimulationGlobalStatus.FAILED
    summary.passedCount > 0 -> SimulationGlobalStatus.PARTIAL
    else -> SimulationGlobalStatus.PENDING
}

/**
 * Texto del chip global:
 * - todas aptas → "Simulacro superado"
 * - algún suspenso → "Revisa las pruebas suspensas"
 * - hay resultados pero faltan pruebas → "X de Y pruebas aptas"
 * - sin resultados → "Simulacro pendiente"
 */
fun simulationGlobalLabel(summary: FullSimulationSummary): String =
    when (simulationGlobalStatus(summary)) {
        SimulationGlobalStatus.PASSED -> "Simulacro superado"
        SimulationGlobalStatus.FAILED -> "Revisa las pruebas suspensas"
        SimulationGlobalStatus.PARTIAL -> "${summary.passedCount} de ${summary.total} pruebas aptas"
        SimulationGlobalStatus.PENDING -> "Simulacro pendiente"
    }

/** Etiqueta de la fila de una prueba. */
fun simulationTestStatusLabel(hasResult: Boolean, passed: Boolean?): String = when {
    !hasResult -> "Pendiente"
    passed == true -> "Apto"
    else -> "No apto"
}

/** Número de pruebas con la palabra en singular o plural. */
fun simulationTestCountLabel(total: Int): String =
    if (total == 1) "1 prueba" else "$total pruebas"

private fun formatSimulationTime(totalSeconds: Double): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0.0)
    val hours = (safeSeconds / 3600).toInt()
    val minutes = ((safeSeconds % 3600) / 60).toInt()
    val seconds = safeSeconds % 60

    return when {
        hours > 0 -> "${hours}h ${minutes}min ${formatSimulationDecimal(seconds)}s"
        minutes > 0 -> "${minutes}min ${formatSimulationDecimal(seconds)}s"
        else -> "${formatSimulationDecimal(seconds)}s"
    }
}

private fun formatSimulationDecimal(value: Double): String {
    val rounded = (value * 10).toInt() / 10.0
    return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
}

private fun weekdayAbbreviation(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "Lun"
    DayOfWeek.TUESDAY -> "Mar"
    DayOfWeek.WEDNESDAY -> "Mié"
    DayOfWeek.THURSDAY -> "Jue"
    DayOfWeek.FRIDAY -> "Vie"
    DayOfWeek.SATURDAY -> "Sáb"
    DayOfWeek.SUNDAY -> "Dom"
}

private fun monthAbbreviation(month: Month): String = when (month) {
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
