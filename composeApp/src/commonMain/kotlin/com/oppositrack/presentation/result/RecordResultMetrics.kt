package com.oppositrack.presentation.result

import com.oppositrack.domain.model.TestUnit
import com.oppositrack.presentation.stats.ResultDelta
import com.oppositrack.presentation.stats.deltaBetween
import com.oppositrack.presentation.stats.formatStatDelta
import com.oppositrack.presentation.stats.formatStatValue
import com.oppositrack.presentation.stats.goalProgress
import com.oppositrack.presentation.stats.lowerIsBetter
import kotlin.math.abs

/**
 * Lógica pura de la tarjeta protagonista de "Registrar resultado" (V-12).
 *
 * Se apoya en las métricas ya probadas de Estadísticas para formatear marcas
 * y calcular el avance hacia el objetivo, pero las comparaciones directas
 * (mejor marca, récord, delta) se resuelven aquí para que la pantalla no tenga
 * que conocer el detalle de cada unidad.
 */
object RecordResultMetrics {
    /** Marca que se muestra cuando todavía no hay ningún resultado. */
    const val EMPTY_VALUE = "—"
}

/**
 * En las pruebas cronometradas un valor menor es mejor marca.
 */
fun isLowerBetter(unit: TestUnit): Boolean = unit.lowerIsBetter()

/**
 * Devuelve el mejor de los dos valores según la unidad de la prueba.
 */
fun betterValue(a: Double, b: Double, unit: TestUnit): Double =
    if (isLowerBetter(unit)) minOf(a, b) else maxOf(a, b)

/**
 * Mejor marca de una lista de resultados. Devuelve `null` si la lista está
 * vacía o solo contiene valores no válidos (0 o negativos).
 */
fun bestValueOf(values: List<Double>, unit: TestUnit): Double? {
    var best: Double? = null
    values.forEach { value ->
        if (value.isFinite() && value > 0.0) {
            best = best?.let { current -> betterValue(current, value, unit) } ?: value
        }
    }
    return best
}

/**
 * ¿El valor introducido batiría la mejor marca conocida?
 *
 * Sin mejor marca previa el primer registro válido siempre es récord. Un
 * empate no cuenta como récord: hay que superar la marca, no igualarla.
 */
fun isNewRecord(current: Double, best: Double?, unit: TestUnit): Boolean {
    if (!current.isFinite() || current <= 0.0) return false
    if (best == null) return true
    return if (isLowerBetter(unit)) current < best else current > best
}

/**
 * Diferencia entre la marca anterior y la que se está escribiendo.
 *
 * Devuelve `null` cuando no hay marca anterior o el valor actual todavía no
 * es válido. La tolerancia es cero: en esta pantalla el usuario está viendo su
 * cifra en vivo, así que cualquier cambio, por pequeño que sea, debe reflejarse
 * (y un empate exacto se muestra como "Sin cambios").
 */
fun resultDelta(previous: Double?, current: Double, unit: TestUnit): ResultDelta? {
    if (previous == null || !current.isFinite() || current <= 0.0) return null
    return deltaBetween(previous = previous, current = current, unit = unit, tolerance = 0.0)
}

/**
 * Avance (0..1) hacia el objetivo personal, o `null` si no hay objetivo.
 */
fun goalProgressFraction(current: Double, goal: Double?, unit: TestUnit): Float? {
    if (goal == null) return null
    return goalProgress(current = current, threshold = goal, unit = unit)
}

/**
 * Marca lista para mostrar con su unidad ("12 reps", "1:30", "—").
 */
fun formatResultValue(value: Double?, unit: TestUnit): String =
    if (value == null) RecordResultMetrics.EMPTY_VALUE else formatStatValue(value, unit)

/**
 * Delta con signo y unidad ("+2 reps", "-3s", "Sin cambios").
 */
fun formatDeltaValue(delta: ResultDelta, unit: TestUnit): String = formatStatDelta(delta, unit)

/**
 * Texto accesible del delta: "Mejoraste 2 reps respecto a tu última marca".
 */
fun describeDelta(delta: ResultDelta, unit: TestUnit): String {
    if (delta.isFlat) return "Misma marca que la anterior"

    val magnitude = formatResultValue(abs(delta.raw), unit)
    return if (delta.isImprovement) {
        "Mejoraste $magnitude respecto a tu última marca"
    } else {
        "Has empeorado $magnitude respecto a tu última marca"
    }
}
