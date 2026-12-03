package com.oppositrack.domain

import com.oppositrack.domain.model.ProgressTrend
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.util.ProgressCalculator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Tests de las fórmulas puras de progreso compartidas por el repositorio y el
 * caso de uso batch.
 */
class ProgressCalculatorTest {

    private val start: Instant = Instant.parse("2026-01-01T00:00:00Z")

    @Test
    fun `time series decreasing is improving and best is the lowest value`() {
        val values = listOf(100.0, 90.0, 80.0)

        assertEquals(ProgressTrend.IMPROVING, ProgressCalculator.calculateTrend(values, TestUnit.TIME))
        assertEquals(80.0, ProgressCalculator.bestValue(values, TestUnit.TIME))
        assertEquals(100.0, ProgressCalculator.worstValue(values, TestUnit.TIME))
    }

    @Test
    fun `repetitions series increasing is improving and best is the highest value`() {
        val values = listOf(10.0, 20.0, 30.0)

        assertEquals(
            ProgressTrend.IMPROVING,
            ProgressCalculator.calculateTrend(values, TestUnit.REPETITIONS)
        )
        assertEquals(30.0, ProgressCalculator.bestValue(values, TestUnit.REPETITIONS))
        assertEquals(10.0, ProgressCalculator.worstValue(values, TestUnit.REPETITIONS))
    }

    @Test
    fun `time series increasing is declining`() {
        val values = listOf(80.0, 90.0, 100.0)

        assertEquals(ProgressTrend.DECLINING, ProgressCalculator.calculateTrend(values, TestUnit.TIME))
    }

    @Test
    fun `flat series is stable`() {
        val values = listOf(100.0, 100.0, 100.0)

        assertEquals(ProgressTrend.STABLE, ProgressCalculator.calculateTrend(values, TestUnit.TIME))
    }

    @Test
    fun `less than three values is insufficient data`() {
        assertEquals(
            ProgressTrend.INSUFFICIENT_DATA,
            ProgressCalculator.calculateTrend(listOf(100.0, 90.0), TestUnit.TIME)
        )
    }

    @Test
    fun `statistics use the shared trend and count passed results`() {
        val results = listOf(
            result(value = 100.0, passed = false, daysAgo = 20),
            result(value = 90.0, passed = true, daysAgo = 10),
            result(value = 80.0, passed = true, daysAgo = 0)
        )

        val stats = ProgressCalculator.calculateStatistics(
            results = results,
            measurementUnit = TestUnit.TIME,
            lastUpdated = start
        )

        assertEquals(3, stats.totalTests)
        assertEquals(2, stats.passedTests)
        assertEquals(1, stats.failedTests)
        assertEquals(90.0, stats.averageValue)
        assertEquals(80.0, stats.bestValue)
        assertEquals(100.0, stats.worstValue)
        assertEquals(ProgressTrend.IMPROVING, stats.trend)
        assertEquals(start, stats.lastUpdated)
    }

    private fun result(value: Double, passed: Boolean, daysAgo: Int) = TestResult(
        id = "result-$daysAgo",
        clientId = "client-1",
        physicalTestId = "test-1",
        value = value,
        passed = passed,
        recordedDate = start - daysAgo.days,
        createdAt = start - daysAgo.days
    )
}
