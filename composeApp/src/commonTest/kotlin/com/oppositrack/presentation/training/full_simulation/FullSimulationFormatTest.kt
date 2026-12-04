package com.oppositrack.presentation.training.full_simulation

import com.oppositrack.domain.model.FullSimulationSummary
import com.oppositrack.domain.model.FullSimulationTestSummary
import com.oppositrack.domain.model.SimulationReportStatus
import com.oppositrack.domain.model.TestScoreBreakdown
import com.oppositrack.domain.model.TestScoreStatus
import com.oppositrack.domain.model.TestUnit
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

/**
 * Tests puros de F-03 / F-04: fecha por defecto, formato de marcas, etiquetas de
 * estado y contadores globales. No necesitan Compose ni Supabase.
 */
class FullSimulationFormatTest {

    private val fixedDate = Instant.parse("2026-12-03T08:00:00Z")

    private fun summaryOf(tests: List<FullSimulationTestSummary>) = FullSimulationSummary(
        groupId = "group-1",
        title = "Simulacro completo",
        scheduledDate = fixedDate,
        tests = tests
    )

    private fun pending(name: String = "P") = FullSimulationTestSummary(
        testId = name,
        testName = name
    )

    private fun passed(name: String = "P") = FullSimulationTestSummary(
        testId = name,
        testName = name,
        resultValue = 10.0,
        passed = true,
        hasResult = true
    )

    private fun failed(name: String = "P") = FullSimulationTestSummary(
        testId = name,
        testName = name,
        resultValue = 5.0,
        passed = false,
        hasResult = true
    )

    @Test
    fun defaultDateIsTodayAtNineLocalTime() {
        val now = Instant.parse("2026-12-03T22:30:00Z")

        assertEquals(
            Instant.parse("2026-12-03T09:00:00Z"),
            defaultFullSimulationDate(now = now, zone = TimeZone.UTC)
        )
        assertEquals(
            Instant.parse("2026-12-03T08:00:00Z"),
            defaultFullSimulationDate(now = now, zone = TimeZone.of("Europe/Madrid"))
        )
    }

    @Test
    fun dateLabelUsesSpanishShortFormat() {
        assertEquals(
            "Jue, 3 dic 2026 · 08:00",
            simulationDateLabel(fixedDate, TimeZone.UTC)
        )
    }

    @Test
    fun marksAreFormattedWithTheirUnit() {
        assertEquals("1min 5s", formatSimulationMark(65.0, TestUnit.TIME))
        assertEquals("1h 2min 5.5s", formatSimulationMark(3725.5, TestUnit.TIME))
        assertEquals("12 reps", formatSimulationMark(12.0, TestUnit.REPETITIONS))
        assertEquals("100.5 m", formatSimulationMark(100.55, TestUnit.DISTANCE))
        assertEquals("78 cm", formatSimulationMark(78.0, TestUnit.CENTIMETERS))
        assertEquals("15 pts", formatSimulationMark(15.0, TestUnit.POINTS))
        assertEquals("12.3", formatSimulationMark(12.34, null))
    }

    @Test
    fun unitLabelsAreReadable() {
        assertEquals("Tiempo", testUnitLabel(TestUnit.TIME))
        assertEquals("Repeticiones", testUnitLabel(TestUnit.REPETITIONS))
        assertEquals("Distancia", testUnitLabel(TestUnit.DISTANCE))
        assertEquals("Puntos", testUnitLabel(TestUnit.POINTS))
        assertEquals("Centímetros", testUnitLabel(TestUnit.CENTIMETERS))
    }

    @Test
    fun globalStatusIsPendingWithoutResults() {
        val summary = summaryOf(listOf(pending("A"), pending("B")))

        assertEquals(SimulationGlobalStatus.PENDING, simulationGlobalStatus(summary))
        assertEquals("Simulacro pendiente", simulationGlobalLabel(summary))
    }

    @Test
    fun globalStatusIsPartialWhenSomePassAndSomeArePending() {
        val summary = summaryOf(listOf(passed("A"), pending("B"), pending("C")))

        assertEquals(SimulationGlobalStatus.PARTIAL, simulationGlobalStatus(summary))
        assertEquals("1 de 3 pruebas aptas", simulationGlobalLabel(summary))
    }

    @Test
    fun globalStatusWarnsAboutFailures() {
        val summary = summaryOf(listOf(passed("A"), failed("B"), pending("C")))

        assertEquals(SimulationGlobalStatus.FAILED, simulationGlobalStatus(summary))
        assertEquals("Revisa las pruebas suspensas", simulationGlobalLabel(summary))
    }

    @Test
    fun globalStatusIsPassedWhenEverythingPasses() {
        val summary = summaryOf(listOf(passed("A"), passed("B")))

        assertEquals(SimulationGlobalStatus.PASSED, simulationGlobalStatus(summary))
        assertEquals("Simulacro superado", simulationGlobalLabel(summary))
    }

    @Test
    fun perTestStatusLabels() {
        assertEquals("Pendiente", simulationTestStatusLabel(hasResult = false, passed = null))
        assertEquals("Apto", simulationTestStatusLabel(hasResult = true, passed = true))
        assertEquals("No apto", simulationTestStatusLabel(hasResult = true, passed = false))
    }

    @Test
    fun testCountLabelUsesSingularAndPlural() {
        assertEquals("1 prueba", simulationTestCountLabel(1))
        assertEquals("4 pruebas", simulationTestCountLabel(4))
    }

    // =========================================================================
    // P-14 · NOTA ESTIMADA
    // =========================================================================

    @Test
    fun gradeUsesOneDecimalAndSpanishComma() {
        assertEquals("9,0", formatSimulationGrade(9.0))
        assertEquals("7,5", formatSimulationGrade(7.46))
        assertEquals("10,0", formatSimulationGrade(10.0))
        assertEquals("0,0", formatSimulationGrade(0.0))
    }

    @Test
    fun pointsAndDeltaShowTheirSign() {
        assertEquals("+2", formatSignedPoints(2.0))
        assertEquals("-2,5", formatSignedPoints(-2.5))
        assertEquals("0", formatSignedPoints(0.0))

        assertEquals("36 de 40 puntos", simulationPointsLabel(36.0, 40.0))
        assertEquals("36 puntos", simulationPointsLabel(36.0, null))

        assertEquals("+2 puntos sobre el corte", simulationDeltaLabel(2.0))
        assertEquals("-1 punto bajo el corte", simulationDeltaLabel(-1.0))
        assertEquals("En el corte", simulationDeltaLabel(0.0))

        assertEquals("Te faltan 2,5 puntos para el corte", simulationMissingLabel(2.5))
        assertNull(simulationMissingLabel(0.0))
    }

    @Test
    fun distanceToCutSpeaksInTestUnits() {
        assertEquals(
            "10s más rápido que el corte",
            simulationDistanceToCutLabel(10.0, TestUnit.TIME)
        )
        assertEquals(
            "10s más lento que el corte",
            simulationDistanceToCutLabel(-10.0, TestUnit.TIME)
        )
        assertEquals(
            "4 reps por encima del corte",
            simulationDistanceToCutLabel(4.0, TestUnit.REPETITIONS)
        )
        assertEquals(
            "10 m por debajo del corte",
            simulationDistanceToCutLabel(-10.0, TestUnit.DISTANCE)
        )
        assertEquals("Justo en el corte", simulationDistanceToCutLabel(0.0, TestUnit.TIME))
        assertNull(simulationDistanceToCutLabel(null, TestUnit.TIME))
    }

    @Test
    fun scoredBreakdownShowsPointsAndDistance() {
        val scored = TestScoreBreakdown(
            physicalTestId = "test-time",
            testName = "1000 metros",
            unit = TestUnit.TIME,
            rawValue = 210.0,
            cutValue = 240.0,
            points = 30.0,
            maxPoints = 30.0,
            passed = true,
            rawDistanceToCut = 30.0,
            status = TestScoreStatus.SCORED
        )

        assertEquals(
            "Marca 3min 30s · Corte 4min 0s",
            simulationTestMarkLabel(scored)
        )
        assertEquals(
            "+30 pts de 30 · 30s más rápido que el corte",
            simulationTestResultLabel(scored)
        )
        assertEquals("Apto", simulationScoreStatusLabel(scored.status, scored.passed))
    }

    @Test
    fun unscoredBreakdownKeepsAptoWithoutPoints() {
        val unscored = TestScoreBreakdown(
            physicalTestId = "test-time",
            testName = "1000 metros",
            unit = TestUnit.TIME,
            rawValue = 250.0,
            cutValue = 240.0,
            rawDistanceToCut = -10.0,
            passed = false,
            status = TestScoreStatus.UNSCORED
        )

        assertEquals(
            "Marca 4min 10s · Corte 4min 0s",
            simulationTestMarkLabel(unscored)
        )
        assertEquals(
            "No apto · 10s más lento que el corte",
            simulationTestResultLabel(unscored)
        )
        assertEquals("Sin baremo", simulationScoreStatusLabel(unscored.status, unscored.passed))
    }

    @Test
    fun pendingBreakdownOnlyShowsTheKnownCut() {
        val pending = TestScoreBreakdown(
            physicalTestId = "test-reps",
            testName = "Flexiones",
            unit = TestUnit.REPETITIONS,
            cutValue = 10.0,
            status = TestScoreStatus.PENDING
        )

        assertEquals("Sin marca todavía · Corte 10 reps", simulationTestMarkLabel(pending))
        assertNull(simulationTestResultLabel(pending))
        assertEquals("Pendiente", simulationScoreStatusLabel(pending.status, pending.passed))
    }

    @Test
    fun aptitudeSummaryUsesSingularAndPlural() {
        assertEquals("2 aptas · 1 no apta · 1 pendiente", simulationAptitudeSummary(2, 1, 1))
        assertEquals("1 apta · 1 pendiente", simulationAptitudeSummary(1, 0, 1))
        assertEquals("", simulationAptitudeSummary(0, 0, 0))
    }

    // =========================================================================
    // P-15 · INFORME POST-SIMULACRO
    // =========================================================================

    @Test
    fun reportStatusUsesSpanishLabels() {
        assertEquals("Borrador", simulationReportStatusLabel(SimulationReportStatus.DRAFT))
        assertEquals("Firmado", simulationReportStatusLabel(SimulationReportStatus.SIGNED))
    }

    @Test
    fun priorityTargetKeepsTheTestUnit() {
        assertEquals("4min 0s", simulationPriorityTargetLabel(240.0, TestUnit.TIME))
        assertEquals("12 reps", simulationPriorityTargetLabel(12.0, TestUnit.REPETITIONS))
        assertEquals("78 cm", simulationPriorityTargetLabel(78.0, TestUnit.CENTIMETERS))
        // Sin unidad no se inventa ninguna.
        assertEquals("240", simulationPriorityTargetLabel(240.0, null))
    }

    @Test
    fun priorityPositionStartsAtOne() {
        assertEquals("Prioridad 1", simulationPriorityPositionLabel(0))
        assertEquals("Prioridad 2", simulationPriorityPositionLabel(1))
    }
}
