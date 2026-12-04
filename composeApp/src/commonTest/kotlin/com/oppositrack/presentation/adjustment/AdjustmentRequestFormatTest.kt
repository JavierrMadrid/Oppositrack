package com.oppositrack.presentation.adjustment

import com.oppositrack.domain.model.AdjustmentRequestContext
import com.oppositrack.domain.model.LastResultSummary
import com.oppositrack.domain.model.TestUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * P-11 · textos del contexto de una solicitud de ajuste. Son funciones puras:
 * se prueban sin Compose para fijar el formato exacto que ve el entrenador.
 */
class AdjustmentRequestFormatTest {

    // =========================================================================
    // ADHERENCIA Y RPE
    // =========================================================================

    @Test
    fun `adherence shows percentage and fraction`() {
        assertEquals("Adherencia 67% (2/3)", formatAdjustmentAdherence(67, 2, 3))
        assertEquals("Adherencia 0% (0/3)", formatAdjustmentAdherence(0, 0, 3))
        assertEquals("Adherencia 100% (5/5)", formatAdjustmentAdherence(100, 5, 5))
    }

    @Test
    fun `average rpe always keeps one decimal`() {
        assertEquals("RPE medio 7.5", formatAdjustmentAverageRpe(7.5))
        assertEquals("RPE medio 7.0", formatAdjustmentAverageRpe(7.0))
        assertEquals("RPE medio 7.8", formatAdjustmentAverageRpe(7.75))
        assertEquals("RPE medio 10.0", formatAdjustmentAverageRpe(10.0))
    }

    // =========================================================================
    // EXAMEN
    // =========================================================================

    @Test
    fun `exam countdown handles today future and past`() {
        assertEquals("Examen hoy", formatAdjustmentExamCountdown(0))
        assertEquals("Examen en 1 día", formatAdjustmentExamCountdown(1))
        assertEquals("Examen en 101 días", formatAdjustmentExamCountdown(101))
        assertEquals("Examen hace 1 día", formatAdjustmentExamCountdown(-1))
        assertEquals("Examen hace 4 días", formatAdjustmentExamCountdown(-4))
    }

    // =========================================================================
    // ÚLTIMA MARCA
    // =========================================================================

    @Test
    fun `last result joins value unit and verdict`() {
        assertEquals(
            "45 reps · Apto",
            formatAdjustmentResultValue(result(TestUnit.REPETITIONS, 45.0, passed = true))
        )
        assertEquals(
            "1:30 · No apto",
            formatAdjustmentResultValue(result(TestUnit.TIME, 90.0, passed = false))
        )
        assertEquals(
            "210 cm · Apto",
            formatAdjustmentResultValue(result(TestUnit.CENTIMETERS, 210.0, passed = true))
        )
    }

    @Test
    fun `last result date is shown in Madrid without time`() {
        assertEquals("2 dic 2026", formatAdjustmentResultDate(result()))
        // 2026-12-02 23:30 UTC ya es 3 de diciembre en Madrid.
        assertEquals(
            "3 dic 2026",
            formatAdjustmentResultDate(
                result(recordedDate = Instant.parse("2026-12-02T23:30:00Z"))
            )
        )
    }

    // =========================================================================
    // VISIBILIDAD DEL BLOQUE
    // =========================================================================

    @Test
    fun `context without data is not visible`() {
        assertFalse(AdjustmentRequestContext().hasVisibleContext())
    }

    @Test
    fun `exam today counts as visible context`() {
        assertTrue(AdjustmentRequestContext(daysToExam = 0).hasVisibleContext())
    }

    @Test
    fun `compact context hides when only the anchor session exists`() {
        val onlyAnchor = AdjustmentRequestContext(
            trainingTitle = "Series 400 m",
            trainingDate = Instant.parse("2026-12-02T17:00:00Z")
        )
        assertTrue(onlyAnchor.hasVisibleContext())
        assertFalse(onlyAnchor.hasCompactContext())
    }

    @Test
    fun `any progress metric makes the context visible`() {
        assertTrue(AdjustmentRequestContext(adherencePercent = 0).hasVisibleContext())
        assertTrue(AdjustmentRequestContext(averageRpe = 7.0).hasVisibleContext())
        assertTrue(AdjustmentRequestContext(lastResult = result()).hasVisibleContext())
        assertTrue(AdjustmentRequestContext(trainingTitle = "Series 400 m").hasVisibleContext())
    }

    private fun result(
        unit: TestUnit = TestUnit.REPETITIONS,
        value: Double = 45.0,
        passed: Boolean = true,
        recordedDate: Instant = Instant.parse("2026-12-02T10:00:00Z")
    ) = LastResultSummary(
        physicalTestName = "Flexiones",
        value = value,
        unit = unit,
        passed = passed,
        recordedDate = recordedDate
    )
}
