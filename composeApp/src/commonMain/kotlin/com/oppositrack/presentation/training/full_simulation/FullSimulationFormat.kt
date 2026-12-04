package com.oppositrack.presentation.training.full_simulation

import com.oppositrack.domain.model.FullSimulationSummary
import com.oppositrack.domain.model.SimulationReportStatus
import com.oppositrack.domain.model.TestScoreBreakdown
import com.oppositrack.domain.model.TestScoreStatus
import com.oppositrack.domain.model.TestUnit
import kotlin.math.abs
import kotlin.math.round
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

// =============================================================================
// P-14 · NOTA ESTIMADA
// =============================================================================

/**
 * Nota con un decimal y coma española: `9,0`, `7,5`.
 *
 * El dominio ya redondea a un decimal; aquí solo se fija el formato para que
 * el número no aparezca como `9.0` en una pantalla en español.
 */
fun formatSimulationGrade(grade: Double): String {
    val rounded = round(grade * 10.0) / 10.0
    val whole = rounded.toInt()
    val tenths = round(abs(rounded - whole) * 10.0).toInt().coerceIn(0, 9)
    return "$whole,$tenths"
}

/**
 * Puntos con signo explícito: `+2`, `-2`, `0`. Sirve para el delta al corte
 * y para los puntos de cada prueba, donde el signo es información, no ruido.
 */
fun formatSignedPoints(points: Double): String = when {
    points > 0.0 -> "+" + formatScoreDecimal(points)
    points < 0.0 -> "-" + formatScoreDecimal(abs(points))
    else -> "0"
}

/** Total de puntos: `36 de 40 puntos` cuando hay máximo; si no, `36 puntos`. */
fun simulationPointsLabel(totalPoints: Double, totalMaxPoints: Double?): String {
    val total = formatScoreDecimal(totalPoints)
    return if (totalMaxPoints != null && totalMaxPoints > 0.0) {
        "$total de ${formatScoreDecimal(totalMaxPoints)} puntos"
    } else {
        "$total ${pointsWord(totalPoints)}"
    }
}

/** Delta al corte: `+2 puntos sobre el corte`, `-2 puntos bajo el corte` o `En el corte`. */
fun simulationDeltaLabel(deltaToCut: Double): String = when {
    deltaToCut > 0.0 -> "+" + formatScoreDecimal(deltaToCut) +
        " ${pointsWord(deltaToCut)} sobre el corte"
    deltaToCut < 0.0 -> "-" + formatScoreDecimal(abs(deltaToCut)) +
        " ${pointsWord(deltaToCut)} bajo el corte"
    else -> "En el corte"
}

/** Puntos que faltan para el corte, o null si ya se está dentro. */
fun simulationMissingLabel(pointsMissing: Double): String? {
    if (pointsMissing <= 0.0) return null
    return "Te faltan ${formatScoreDecimal(pointsMissing)} " +
        "${pointsWord(pointsMissing)} para el corte"
}

/**
 * Distancia al corte en unidades de la prueba:
 * - `TIME`: `10s más rápido que el corte` / `10s más lento que el corte`.
 * - Resto: `10 reps por encima del corte` / `10 reps por debajo del corte`.
 *
 * Un cero se lee como `Justo en el corte`. Sin distancia, null.
 */
fun simulationDistanceToCutLabel(distance: Double?, unit: TestUnit?): String? {
    if (distance == null) return null
    if (distance == 0.0) return "Justo en el corte"
    val amount = formatSimulationMark(abs(distance), unit)
    return if (unit == TestUnit.TIME) {
        if (distance > 0.0) "$amount más rápido que el corte"
        else "$amount más lento que el corte"
    } else {
        if (distance > 0.0) "$amount por encima del corte"
        else "$amount por debajo del corte"
    }
}

/** Etiqueta del chip de una prueba con baremo: sin marca, sin baremo o apto. */
fun simulationScoreStatusLabel(status: TestScoreStatus, passed: Boolean): String =
    when (status) {
        TestScoreStatus.PENDING -> "Pendiente"
        TestScoreStatus.UNSCORED -> "Sin baremo"
        TestScoreStatus.SCORED -> if (passed) "Apto" else "No apto"
    }

/**
 * Línea de marca y corte de una prueba. En pendientes solo se muestra el corte
 * si el baremo lo conoce; nunca se inventa una marca.
 */
fun simulationTestMarkLabel(test: TestScoreBreakdown): String? {
    val parts = buildList {
        val rawValue = test.rawValue
        if (rawValue != null) {
            add("Marca ${formatSimulationMark(rawValue, test.unit)}")
        } else if (test.status == TestScoreStatus.PENDING) {
            add("Sin marca todavía")
        }
        test.cutValue?.let { add("Corte ${formatSimulationMark(it, test.unit)}") }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

/**
 * Línea de resultado de una prueba:
 * - con baremo: `+20 pts de 30 · 10s más rápido que el corte`;
 * - sin baremo: `Apto · 10s más rápido que el corte`;
 * - pendiente: null.
 *
 * No suma ni deduce puntos: usa solo lo que trae el dominio.
 */
fun simulationTestResultLabel(test: TestScoreBreakdown): String? {
    val distance = simulationDistanceToCutLabel(test.rawDistanceToCut, test.unit)
    val parts = buildList {
        when (test.status) {
            TestScoreStatus.PENDING -> return null
            TestScoreStatus.SCORED -> {
                val points = test.points ?: return null
                val pointsText = formatSignedPoints(points) + " pts"
                val max = test.maxPoints
                add(
                    if (max != null && max > 0.0) {
                        "$pointsText de ${formatScoreDecimal(max)}"
                    } else {
                        pointsText
                    }
                )
            }
            TestScoreStatus.UNSCORED -> add(if (test.passed) "Apto" else "No apto")
        }
        distance?.let { add(it) }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

/** Resumen apto/no apto del modo sin baremo: `2 aptas · 1 no apta · 1 pendiente`. */
fun simulationAptitudeSummary(
    passedCount: Int,
    failedCount: Int,
    pendingTests: Int
): String {
    val parts = buildList {
        if (passedCount > 0) add("$passedCount apta${if (passedCount == 1) "" else "s"}")
        if (failedCount > 0) add("$failedCount no apta${if (failedCount == 1) "" else "s"}")
        if (pendingTests > 0) {
            add("$pendingTests pendiente${if (pendingTests == 1) "" else "s"}")
        }
    }
    return parts.joinToString(" · ")
}

// =============================================================================
// P-15 · INFORME POST-SIMULACRO
// =============================================================================

/** Chip del estado del informe: `Borrador` o `Firmado`. */
fun simulationReportStatusLabel(status: SimulationReportStatus): String = when (status) {
    SimulationReportStatus.DRAFT -> "Borrador"
    SimulationReportStatus.SIGNED -> "Firmado"
}

/**
 * Objetivo de una prioridad con la unidad de su prueba: `4min 0s`,
 * `12 reps`, `78 cm`. Sin unidad solo se muestra el número, sin inventarla.
 */
fun simulationPriorityTargetLabel(targetValue: Double, unit: TestUnit?): String =
    formatSimulationMark(targetValue, unit)

/** Número de prioridad de la lista: `Prioridad 1`, `Prioridad 2`. */
fun simulationPriorityPositionLabel(index: Int): String = "Prioridad " + (index + 1)

private fun pointsWord(value: Double): String =
    if (abs(value) == 1.0) "punto" else "puntos"

/**
 * Decimal corto con coma: `36`, `36,5`, `-2,5`. Recorta a un decimal como el
 * resto de formateadores del resumen.
 */
private fun formatScoreDecimal(value: Double): String {
    val rounded = round(value * 10.0) / 10.0
    val negative = rounded < 0.0
    val absolute = abs(rounded)
    val text = if (absolute % 1.0 == 0.0) {
        absolute.toInt().toString()
    } else {
        absolute.toString().replace('.', ',')
    }
    return if (negative) "-$text" else text
}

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
