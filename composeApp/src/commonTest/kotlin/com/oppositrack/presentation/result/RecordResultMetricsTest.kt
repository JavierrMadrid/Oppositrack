package com.oppositrack.presentation.result

import com.oppositrack.domain.model.TestUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests puros de la tarjeta protagonista de Registrar resultado (V-12):
 * mejor marca, récord, delta en vivo y formateo.
 */
class RecordResultMetricsTest {

    // =========================================================================
    // MEJOR MARCA
    // =========================================================================

    @Test
    fun `better value favours the lowest time`() {
        assertEquals(90.0, betterValue(90.0, 100.0, TestUnit.TIME))
        assertEquals(90.0, betterValue(100.0, 90.0, TestUnit.TIME))
    }

    @Test
    fun `better value favours the highest repetitions`() {
        assertEquals(12.0, betterValue(10.0, 12.0, TestUnit.REPETITIONS))
        assertEquals(12.0, betterValue(12.0, 10.0, TestUnit.REPETITIONS))
    }

    @Test
    fun `best value of empty history is null`() {
        assertNull(bestValueOf(emptyList(), TestUnit.TIME))
        assertNull(bestValueOf(listOf(0.0, -1.0), TestUnit.TIME))
    }

    @Test
    fun `best value picks the record of the history`() {
        assertEquals(
            88.0,
            bestValueOf(listOf(95.0, 88.0, 102.0), TestUnit.TIME)
        )
        assertEquals(
            15.0,
            bestValueOf(listOf(10.0, 15.0, 12.0), TestUnit.REPETITIONS)
        )
    }

    // =========================================================================
    // RÉCORD PERSONAL
    // =========================================================================

    @Test
    fun `lower time beats the record`() {
        assertTrue(isNewRecord(current = 89.0, best = 90.0, unit = TestUnit.TIME))
    }

    @Test
    fun `higher time does not beat the record`() {
        assertFalse(isNewRecord(current = 91.0, best = 90.0, unit = TestUnit.TIME))
    }

    @Test
    fun `more repetitions beat the record`() {
        assertTrue(isNewRecord(current = 11.0, best = 10.0, unit = TestUnit.REPETITIONS))
    }

    @Test
    fun `fewer repetitions do not beat the record`() {
        assertFalse(isNewRecord(current = 9.0, best = 10.0, unit = TestUnit.REPETITIONS))
    }

    @Test
    fun `a tie is not a new record`() {
        assertFalse(isNewRecord(current = 90.0, best = 90.0, unit = TestUnit.TIME))
        assertFalse(isNewRecord(current = 10.0, best = 10.0, unit = TestUnit.REPETITIONS))
    }

    @Test
    fun `first result without best mark is a record`() {
        assertTrue(isNewRecord(current = 90.0, best = null, unit = TestUnit.TIME))
        assertTrue(isNewRecord(current = 10.0, best = null, unit = TestUnit.REPETITIONS))
    }

    @Test
    fun `empty input is never a record`() {
        assertFalse(isNewRecord(current = 0.0, best = null, unit = TestUnit.TIME))
        assertFalse(isNewRecord(current = 0.0, best = 10.0, unit = TestUnit.REPETITIONS))
    }

    // =========================================================================
    // DELTA EN VIVO
    // =========================================================================

    @Test
    fun `delta for a faster time is an improvement`() {
        val delta = resultDelta(previous = 100.0, current = 95.0, unit = TestUnit.TIME)

        assertTrue(delta != null)
        assertEquals(-5.0, delta.raw, 0.0001)
        assertTrue(delta.isImprovement)
        assertFalse(delta.isFlat)
    }

    @Test
    fun `delta for a slower time is a regression`() {
        val delta = resultDelta(previous = 100.0, current = 104.0, unit = TestUnit.TIME)

        assertTrue(delta != null)
        assertEquals(4.0, delta.raw, 0.0001)
        assertFalse(delta.isImprovement)
    }

    @Test
    fun `delta for more repetitions is an improvement`() {
        val delta = resultDelta(previous = 10.0, current = 12.0, unit = TestUnit.REPETITIONS)

        assertTrue(delta != null)
        assertEquals(2.0, delta.raw, 0.0001)
        assertTrue(delta.isImprovement)
    }

    @Test
    fun `delta with the same mark is flat`() {
        val delta = resultDelta(previous = 10.0, current = 10.0, unit = TestUnit.REPETITIONS)

        assertTrue(delta != null)
        assertTrue(delta.isFlat)
        assertFalse(delta.isImprovement)
    }

    @Test
    fun `delta without previous mark or value is null`() {
        assertNull(resultDelta(previous = null, current = 10.0, unit = TestUnit.REPETITIONS))
        assertNull(resultDelta(previous = 10.0, current = 0.0, unit = TestUnit.REPETITIONS))
    }

    // =========================================================================
    // OBJETIVO Y FORMATO
    // =========================================================================

    @Test
    fun `goal progress grows as the mark approaches the goal`() {
        // Repeticiones: la marca actual avanza hacia arriba.
        assertEquals(
            0.5f,
            requireNotNull(goalProgressFraction(current = 5.0, goal = 10.0, unit = TestUnit.REPETITIONS)),
            0.0001f
        )
        // Tiempo: llegar al objetivo significa bajar el crono.
        assertEquals(
            0.5f,
            requireNotNull(goalProgressFraction(current = 120.0, goal = 60.0, unit = TestUnit.TIME)),
            0.0001f
        )
        assertNull(goalProgressFraction(current = 20.0, goal = null, unit = TestUnit.REPETITIONS))
    }

    @Test
    fun `values are formatted with their unit`() {
        assertEquals("12 reps", formatResultValue(12.0, TestUnit.REPETITIONS))
        assertEquals("5.5 m", formatResultValue(5.5, TestUnit.DISTANCE))
        assertEquals("1:30", formatResultValue(90.0, TestUnit.TIME))
        assertEquals(RecordResultMetrics.EMPTY_VALUE, formatResultValue(null, TestUnit.TIME))
    }

    @Test
    fun `delta text keeps the sign and the unit`() {
        val faster = resultDelta(previous = 100.0, current = 95.0, unit = TestUnit.TIME)
        val moreReps = resultDelta(previous = 10.0, current = 12.0, unit = TestUnit.REPETITIONS)

        assertEquals("-5s", formatDeltaValue(requireNotNull(faster), TestUnit.TIME))
        assertEquals("+2 reps", formatDeltaValue(requireNotNull(moreReps), TestUnit.REPETITIONS))
    }

    @Test
    fun `delta description is written for a person`() {
        val faster = resultDelta(previous = 100.0, current = 95.0, unit = TestUnit.TIME)
        val slower = resultDelta(previous = 100.0, current = 104.0, unit = TestUnit.TIME)

        assertEquals(
            "Mejoraste 5s respecto a tu última marca",
            describeDelta(requireNotNull(faster), TestUnit.TIME)
        )
        assertEquals(
            "Has empeorado 4s respecto a tu última marca",
            describeDelta(requireNotNull(slower), TestUnit.TIME)
        )
    }
}
