package com.oppositrack.presentation.stats

import com.oppositrack.domain.model.ProgressTrend
import com.oppositrack.domain.model.TestGoal
import com.oppositrack.domain.model.TestProgress
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.presentation.components.heatLevel
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * Tests puros de las métricas derivadas de Estadísticas: conteos, tasa de
 * aprobado, deltas (time vs. repeticiones) y avance hacia el objetivo.
 */
class StatsMetricsTest {

    // =========================================================================
    // RESUMEN DEL ESTADO
    // =========================================================================

    @Test
    fun `empty results produce zero summary metrics`() {
        val state = StatsState()

        assertEquals(0, state.testsWithData)
        assertEquals(0, state.totalResults)
        assertEquals(0, state.passedResults)
        assertEquals(0, state.passRatePercent)
    }

    @Test
    fun `summary counts tests with data and total results`() {
        val state = StatsState(
            resultsByTestId = mapOf(
                "test-1" to listOf(
                    result(id = "r1", testId = "test-1", value = 10.0, passed = true),
                    result(id = "r2", testId = "test-1", value = 12.0, passed = true),
                    result(id = "r3", testId = "test-1", value = 8.0, passed = false)
                ),
                "test-2" to listOf(
                    result(id = "r4", testId = "test-2", value = 60.0, passed = false)
                ),
                "test-3" to emptyList()
            )
        )

        assertEquals(2, state.testsWithData)
        assertEquals(4, state.totalResults)
        assertEquals(2, state.passedResults)
        assertEquals(50, state.passRatePercent)
    }

    @Test
    fun `pass rate rounds to the nearest percent`() {
        val state = StatsState(
            resultsByTestId = mapOf(
                "test-1" to listOf(
                    result(id = "r1", passed = true),
                    result(id = "r2", passed = true),
                    result(id = "r3", passed = false)
                )
            )
        )

        assertEquals(2, state.passedResults)
        assertEquals(67, state.passRatePercent)
    }

    // =========================================================================
    // DELTA VS. RESULTADO ANTERIOR
    // =========================================================================

    @Test
    fun `time test with a lower time is an improvement`() {
        val delta = deltaBetween(previous = 100.0, current = 95.0, unit = TestUnit.TIME)

        assertTrue(delta.isImprovement)
        assertFalse(delta.isFlat)
        assertEquals(-5.0, delta.raw)
    }

    @Test
    fun `time test with a higher time is a decline`() {
        val delta = deltaBetween(previous = 100.0, current = 105.0, unit = TestUnit.TIME)

        assertFalse(delta.isImprovement)
        assertFalse(delta.isFlat)
        assertEquals(5.0, delta.raw)
    }

    @Test
    fun `repetitions with more reps is an improvement`() {
        val delta = deltaBetween(previous = 10.0, current = 12.0, unit = TestUnit.REPETITIONS)

        assertTrue(delta.isImprovement)
        assertFalse(delta.isFlat)
        assertEquals(2.0, delta.raw)
    }

    @Test
    fun `repetitions with fewer reps is a decline`() {
        val delta = deltaBetween(previous = 10.0, current = 8.0, unit = TestUnit.REPETITIONS)

        assertFalse(delta.isImprovement)
        assertEquals(-2.0, delta.raw)
    }

    @Test
    fun `distance and centimeters follow the higher is better rule`() {
        assertTrue(deltaBetween(5.0, 6.0, TestUnit.DISTANCE).isImprovement)
        assertTrue(deltaBetween(5.0, 6.0, TestUnit.CENTIMETERS).isImprovement)
        assertTrue(deltaBetween(5.0, 6.0, TestUnit.POINTS).isImprovement)
    }

    @Test
    fun `changes under the tolerance are flat`() {
        // En tiempo la tolerancia es 0,5 %: 0,5 s sobre 100 s sigue siendo ruido.
        val flat = deltaBetween(previous = 100.0, current = 100.5, unit = TestUnit.TIME)
        assertTrue(flat.isFlat)
        assertEquals(0.0, flat.raw)

        val same = deltaBetween(previous = 10.0, current = 10.0, unit = TestUnit.REPETITIONS)
        assertTrue(same.isFlat)

        // 1,5 s sobre 100 s ya supera el 0,5 % y es un empeoramiento real.
        val aboveTimeTolerance = deltaBetween(previous = 100.0, current = 101.5, unit = TestUnit.TIME)
        assertFalse(aboveTimeTolerance.isFlat)
        assertFalse(aboveTimeTolerance.isImprovement)
    }

    @Test
    fun `ten seconds off a long time trial is an improvement`() {
        // 14:08 (848 s) → 13:58 (838 s): el 2 % antiguo lo ocultaba como plano.
        val delta = deltaBetween(previous = 848.0, current = 838.0, unit = TestUnit.TIME)

        assertFalse(delta.isFlat)
        assertTrue(delta.isImprovement)
        assertEquals(-10.0, delta.raw)
    }

    @Test
    fun `signed delta text uses the right unit`() {
        val time = deltaBetween(previous = 100.0, current = 95.0, unit = TestUnit.TIME)
        assertEquals("-5s", formatStatDelta(time, TestUnit.TIME))

        val reps = deltaBetween(previous = 10.0, current = 12.0, unit = TestUnit.REPETITIONS)
        assertEquals("+2 reps", formatStatDelta(reps, TestUnit.REPETITIONS))

        val flat = deltaBetween(previous = 10.0, current = 10.0, unit = TestUnit.REPETITIONS)
        assertEquals("Sin cambios", formatStatDelta(flat, TestUnit.REPETITIONS))
    }

    // =========================================================================
    // OBJETIVO
    // =========================================================================

    @Test
    fun `goal progress for a time test compares threshold against current mark`() {
        assertEquals(0.9166f, goalProgress(current = 60.0, threshold = 55.0, unit = TestUnit.TIME), 0.001f)
    }

    @Test
    fun `goal progress clamps when the objective is already beaten`() {
        assertEquals(1f, goalProgress(current = 50.0, threshold = 55.0, unit = TestUnit.TIME))
        assertEquals(1f, goalProgress(current = 12.0, threshold = 10.0, unit = TestUnit.REPETITIONS))
    }

    @Test
    fun `goal progress for reps and zero values`() {
        assertEquals(0.8f, goalProgress(current = 8.0, threshold = 10.0, unit = TestUnit.REPETITIONS), 0.001f)
        assertEquals(0f, goalProgress(current = 0.0, threshold = 10.0, unit = TestUnit.REPETITIONS))
    }

    // =========================================================================
    // OBJETIVO PERSONAL (F-02)
    // =========================================================================

    @Test
    fun `time goal accepts mm ss and plain seconds`() {
        assertEquals(90.0, parseGoalInput("1:30", TestUnit.TIME))
        assertEquals(90.0, parseGoalInput("90", TestUnit.TIME))
        assertEquals(3730.0, parseGoalInput("1:02:10", TestUnit.TIME))
        assertEquals(90.5, parseGoalInput("1:30.5", TestUnit.TIME))
    }

    @Test
    fun `time goal rejects malformed values`() {
        assertNull(parseGoalInput("1:2:3", TestUnit.TIME))
        assertNull(parseGoalInput("1:60", TestUnit.TIME))
        assertNull(parseGoalInput("1:60:00", TestUnit.TIME))
        assertNull(parseGoalInput("1:2:60", TestUnit.TIME))
        assertNull(parseGoalInput(":30", TestUnit.TIME))
        assertNull(parseGoalInput("1,5", TestUnit.TIME))
    }

    @Test
    fun `numeric goal accepts integers and comma decimals`() {
        assertEquals(12.0, parseGoalInput("12", TestUnit.REPETITIONS))
        assertEquals(3.5, parseGoalInput("3.5", TestUnit.DISTANCE))
        assertEquals(1.5, parseGoalInput("1,5", TestUnit.DISTANCE))
        assertEquals(210.0, parseGoalInput(" 210 ", TestUnit.CENTIMETERS))
    }

    @Test
    fun `goal rejects empty zero negative and non finite input`() {
        assertNull(parseGoalInput("", TestUnit.REPETITIONS))
        assertNull(parseGoalInput("   ", TestUnit.REPETITIONS))
        assertNull(parseGoalInput("0", TestUnit.REPETITIONS))
        assertNull(parseGoalInput("-5", TestUnit.REPETITIONS))
        assertNull(parseGoalInput("NaN", TestUnit.REPETITIONS))
        assertNull(parseGoalInput("Infinity", TestUnit.DISTANCE))
        assertNull(parseGoalInput("abc", TestUnit.POINTS))
    }

    @Test
    fun `goal is formatted back to an editable time`() {
        assertEquals("1:30", formatGoalInput(90.0, TestUnit.TIME))
        assertEquals("1:30.5", formatGoalInput(90.5, TestUnit.TIME))
        assertEquals("1:02:10.5", formatGoalInput(3730.5, TestUnit.TIME))
        assertEquals("12", formatGoalInput(12.0, TestUnit.REPETITIONS))
        assertEquals("mm:ss", goalUnitLabel(TestUnit.TIME))
        assertEquals("reps", goalUnitLabel(TestUnit.REPETITIONS))
    }

    @Test
    fun `goal dialog progress resolves the selected test`() {
        val progress = progress(testId = "test-1")
        val state = StatsState(
            allProgress = listOf(progress),
            goalDialogTestId = "test-1"
        )

        assertEquals(progress, state.goalDialogProgress)
    }

    @Test
    fun `goal dialog progress is null without a selection`() {
        val state = StatsState(allProgress = listOf(progress(testId = "test-1")))

        assertNull(state.goalDialogProgress)
    }

    @Test
    fun `goals are looked up by physical test id`() {
        val createdAt = Instant.parse("2026-01-05T09:00:00Z")
        val goal = TestGoal(
            id = "goal-1",
            clientId = "client-1",
            physicalTestId = "test-1",
            targetValue = 12.0,
            createdAt = createdAt,
            updatedAt = createdAt
        )
        val state = StatsState(goalsByTestId = mapOf("test-1" to goal))

        assertEquals(goal, state.goalsByTestId.goalForTest("test-1"))
        assertNull(state.goalsByTestId.goalForTest("test-2"))
    }

    // =========================================================================
    // FORMATO Y CONSTANCIA
    // =========================================================================

    @Test
    fun `values are formatted with their unit`() {
        assertEquals("1:30", formatStatValue(90.0, TestUnit.TIME))
        assertEquals("24 reps", formatStatValue(24.0, TestUnit.REPETITIONS))
        assertEquals("5.5 m", formatStatValue(5.5, TestUnit.DISTANCE))
        assertEquals("210 cm", formatStatValue(210.0, TestUnit.CENTIMETERS))
        assertEquals("12.5 pts", formatStatValue(12.5, TestUnit.POINTS))
        assertEquals("12.5", formatStatValue(12.5, null))
    }

    @Test
    fun `results are grouped by day`() {
        val results = listOf(
            result(id = "r1", recordedDate = Instant.parse("2026-01-05T09:00:00Z")),
            result(id = "r2", recordedDate = Instant.parse("2026-01-05T18:00:00Z")),
            result(id = "r3", recordedDate = Instant.parse("2026-01-06T09:00:00Z"))
        )

        val counts = countResultsPerDay(results, TimeZone.UTC)

        assertEquals(2, counts.size)
        assertEquals(2, counts.getValue(kotlinx.datetime.LocalDate(2026, 1, 5)))
        assertEquals(1, counts.getValue(kotlinx.datetime.LocalDate(2026, 1, 6)))
    }

    @Test
    fun `heat level maps counts to four intensity levels`() {
        assertEquals(0, heatLevel(count = 0, maxCount = 4))
        assertEquals(0, heatLevel(count = 3, maxCount = 0))
        assertEquals(1, heatLevel(count = 1, maxCount = 4))
        assertEquals(2, heatLevel(count = 2, maxCount = 4))
        assertEquals(3, heatLevel(count = 3, maxCount = 4))
        assertEquals(4, heatLevel(count = 4, maxCount = 4))
        assertEquals(4, heatLevel(count = 6, maxCount = 4))
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun progress(
        testId: String,
        testName: String = "Prueba",
        unit: TestUnit = TestUnit.REPETITIONS
    ) = TestProgress(
        testId = testId,
        testName = testName,
        measurementUnit = unit,
        currentValue = 10.0,
        bestValue = 12.0,
        totalAttempts = 2,
        trend = ProgressTrend.IMPROVING,
        passingThreshold = null
    )

    private fun result(
        id: String,
        testId: String = "test-1",
        value: Double = 10.0,
        passed: Boolean = true,
        recordedDate: Instant = Instant.parse("2026-01-05T09:00:00Z")
    ) = TestResult(
        id = id,
        clientId = "client-1",
        physicalTestId = testId,
        trainingId = null,
        value = value,
        passed = passed,
        recordedDate = recordedDate,
        notes = null,
        createdAt = recordedDate
    )
}
