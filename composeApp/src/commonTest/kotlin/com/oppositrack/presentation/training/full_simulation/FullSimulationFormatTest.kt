package com.oppositrack.presentation.training.full_simulation

import com.oppositrack.domain.model.FullSimulationSummary
import com.oppositrack.domain.model.FullSimulationTestSummary
import com.oppositrack.domain.model.TestUnit
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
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
}
