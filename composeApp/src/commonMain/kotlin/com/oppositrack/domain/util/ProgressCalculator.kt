package com.oppositrack.domain.util

import com.oppositrack.domain.model.ProgressStatistics
import com.oppositrack.domain.model.ProgressTrend
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TestUnit
import kotlin.time.Instant

/**
 * Cálculos puros de progreso para pruebas físicas.
 *
 * Centraliza las fórmulas que antes vivían dentro de
 * `TestResultRepositoryImp.calculateStatistics`. Al no depender de Supabase ni
 * de la plataforma se puede reutilizar desde repositorios, casos de uso y tests.
 *
 * La dirección de la mejora depende de la unidad:
 * - [TestUnit.TIME]: menos tiempo es mejor.
 * - Resto (repeticiones, distancia, centímetros, puntos): más es mejor.
 */
object ProgressCalculator {

    /** True cuando un valor menor indica mejor rendimiento (pruebas de tiempo). */
    fun isLowerBetter(measurementUnit: TestUnit): Boolean = when (measurementUnit) {
        TestUnit.TIME -> true
        TestUnit.REPETITIONS,
        TestUnit.DISTANCE,
        TestUnit.CENTIMETERS,
        TestUnit.POINTS -> false
    }

    /** Mejor valor de la serie según la unidad de medida. */
    fun bestValue(values: List<Double>, measurementUnit: TestUnit): Double {
        val lowerIsBetter = isLowerBetter(measurementUnit)
        return if (lowerIsBetter) {
            values.minOrNull() ?: 0.0
        } else {
            values.maxOrNull() ?: 0.0
        }
    }

    /** Peor valor de la serie según la unidad de medida. */
    fun worstValue(values: List<Double>, measurementUnit: TestUnit): Double {
        val lowerIsBetter = isLowerBetter(measurementUnit)
        return if (lowerIsBetter) {
            values.maxOrNull() ?: 0.0
        } else {
            values.minOrNull() ?: 0.0
        }
    }

    /**
     * Tendencia de una serie de valores ordenados del más antiguo al más reciente.
     * Con menos de 3 resultados no hay datos suficientes para estimar una recta.
     */
    fun calculateTrend(values: List<Double>, measurementUnit: TestUnit): ProgressTrend {
        if (values.size < 3) return ProgressTrend.INSUFFICIENT_DATA
        return calculateTrendWithRegression(values, isLowerBetter(measurementUnit))
    }

    /**
     * Estadísticas completas de una prueba a partir de sus resultados.
     *
     * [results] debe venir ordenado por `recordedDate` ascendente: el orden es
     * el eje temporal de la regresión.
     */
    fun calculateStatistics(
        results: List<TestResult>,
        measurementUnit: TestUnit,
        lastUpdated: Instant
    ): ProgressStatistics {
        val totalTests = results.size
        val passedTests = results.count { it.passed }
        val failedTests = totalTests - passedTests

        val values = results.map { it.value }
        val averageValue = values.average()

        return ProgressStatistics(
            totalTests = totalTests,
            passedTests = passedTests,
            failedTests = failedTests,
            averageValue = averageValue,
            bestValue = bestValue(values, measurementUnit),
            worstValue = worstValue(values, measurementUnit),
            trend = calculateTrend(values, measurementUnit),
            lastUpdated = lastUpdated
        )
    }

    /**
     * Regresión lineal (x = índice, y = valor). El cambio se considera
     * significativo cuando la pendiente supone más de un 2 % de la media por
     * resultado.
     */
    private fun calculateTrendWithRegression(
        values: List<Double>,
        lowerIsBetter: Boolean
    ): ProgressTrend {
        val n = values.size
        val xMean = List(n) { it.toDouble() }.average()
        val yMean = values.average()

        var numerator = 0.0
        var denominator = 0.0
        for (i in 0 until n) {
            val dx = i - xMean
            numerator += dx * (values[i] - yMean)
            denominator += dx * dx
        }

        val slope = if (denominator != 0.0) numerator / denominator else 0.0
        val percentageChangePerResult = if (yMean != 0.0) (slope / yMean) * 100 else 0.0
        val threshold = 2.0

        return if (lowerIsBetter) {
            when {
                percentageChangePerResult < -threshold -> ProgressTrend.IMPROVING
                percentageChangePerResult > threshold -> ProgressTrend.DECLINING
                else -> ProgressTrend.STABLE
            }
        } else {
            when {
                percentageChangePerResult > threshold -> ProgressTrend.IMPROVING
                percentageChangePerResult < -threshold -> ProgressTrend.DECLINING
                else -> ProgressTrend.STABLE
            }
        }
    }
}
