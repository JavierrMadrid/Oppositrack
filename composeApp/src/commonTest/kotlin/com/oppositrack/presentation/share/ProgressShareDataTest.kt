package com.oppositrack.presentation.share

import com.oppositrack.domain.model.ProgressTrend
import com.oppositrack.domain.model.TestGoal
import com.oppositrack.domain.model.TestProgress
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.presentation.stats.StatsState
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * Datos puros de la tarjeta y del informe compartibles (P-22): título,
 * contadores, mejores marcas limitadas, filas del informe y nombres de archivo.
 */
class ProgressShareDataTest {

    private val utc = TimeZone.UTC
    private val generatedAt = Instant.parse("2026-12-04T10:30:00Z")

    // =========================================================================
    // TARJETA
    // =========================================================================

    @Test
    fun `uses a generic title when the opposition is unknown`() {
        val data = emptyState().toProgressShareData(
            oppositionName = "   ",
            generatedAt = generatedAt,
            zone = utc
        )

        assertEquals("Mi progreso", data.title)
        assertEquals("04/12/2026", data.generatedOn)
    }

    @Test
    fun `uses the opposition name and aggregates counters`() {
        val data = stateWithSample().toProgressShareData(
            oppositionName = "Guardia Civil",
            generatedAt = generatedAt,
            zone = utc
        )

        assertEquals("Guardia Civil", data.title)
        assertEquals(4, data.testsWithData)
        assertEquals(5, data.totalResults)
        assertEquals(60, data.passRatePercent)
        assertEquals(1, data.improvingCount)
        assertEquals(2, data.stableCount)
        assertEquals(1, data.decliningCount)
    }

    @Test
    fun `keeps at most three best tests sorted by attempts`() {
        val data = stateWithSample().toProgressShareData(
            oppositionName = null,
            generatedAt = generatedAt,
            zone = utc
        )

        assertEquals(3, data.bestTests.size)
        // La prueba con más intentos va primero.
        assertEquals("Salto vertical", data.bestTests.first().name)
        assertEquals("Flexibilidad", data.bestTests[1].name)
        assertTrue(data.bestTests.none { it.name == "Sprint 50 m" })
        assertEquals("62 cm", data.bestTests.first().bestMark)
    }

    @Test
    fun `card data never carries identifiers or personal fields`() {
        val data = stateWithSample().toProgressShareData(
            oppositionName = "Guardia Civil",
            generatedAt = generatedAt,
            zone = utc
        )

        val rendered = buildString {
            append(data.title)
            data.bestTests.forEach { append(it.name).append(it.bestMark) }
            append(data.generatedOn)
        }
        assertFalse(rendered.contains("client-1"))
        assertFalse(rendered.contains("fake-client"))
        assertFalse(rendered.contains("@"))
    }

    // =========================================================================
    // INFORME
    // =========================================================================

    @Test
    fun `report includes every test with best latest trend and goal`() {
        val report = stateWithSample().toProgressReportData(
            oppositionName = "Guardia Civil",
            generatedAt = generatedAt,
            zone = utc
        )

        assertEquals(4, report.tests.size)
        val jump = report.tests.first { it.name == "Salto vertical" }
        assertEquals("62 cm", jump.bestMark)
        assertEquals("62 cm", jump.latestMark)
        assertEquals(ProgressTrend.IMPROVING, jump.trend)
        assertEquals("65 cm", jump.goalMark)

        val plank = report.tests.first { it.name == "Plancha" }
        assertEquals(ProgressTrend.STABLE, plank.trend)
        assertEquals(null, plank.goalMark)
    }

    @Test
    fun `report limits recent results to twenty and sorts them newest first`() {
        val results = (1..25).map { index ->
            result(
                id = "r$index",
                testId = "test-jump",
                date = "2026-11-${index.toString().padStart(2, '0')}T10:00:00Z",
                value = index.toDouble(),
                passed = index % 2 == 0
            )
        }
        val state = StatsState(
            allProgress = listOf(progress("test-jump", "Salto vertical", TestUnit.CENTIMETERS, best = 25.0, current = 25.0, trend = ProgressTrend.IMPROVING, attempts = 25)),
            resultsByTestId = mapOf("test-jump" to results)
        )

        val report = state.toProgressReportData(
            oppositionName = null,
            generatedAt = generatedAt,
            zone = utc
        )

        assertEquals(PROGRESS_REPORT_MAX_RESULTS, report.recentResults.size)
        assertEquals("25/11/2026", report.recentResults.first().date)
        assertEquals("25 cm", report.recentResults.first().value)
        assertFalse(report.recentResults.first().passed)
        assertEquals("06/11/2026", report.recentResults.last().date)
    }

    @Test
    fun `report formats values with the unit of each test`() {
        val report = stateWithSample().toProgressReportData(
            oppositionName = null,
            generatedAt = generatedAt,
            zone = utc
        )

        val jumpResults = report.recentResults.filter { it.testName == "Salto vertical" }
        assertTrue(jumpResults.all { it.value.endsWith(" cm") })
        val plankResults = report.recentResults.filter { it.testName == "Plancha" }
        assertEquals("1:30", plankResults.single().value)
    }

    // =========================================================================
    // NOMBRES DE ARCHIVO
    // =========================================================================

    @Test
    fun `file names use the ISO date`() {
        val date = LocalDate(2026, 12, 4)

        assertEquals("progreso-oppositrack-2026-12-04.png", progressImageFileName(date))
        assertEquals("informe-progreso-oppositrack-2026-12-04.pdf", progressReportFileName(date))
    }

    @Test
    fun `share date pads day and month`() {
        assertEquals("04/12/2026", formatShareDate(LocalDate(2026, 12, 4)))
        assertEquals("2026-01-09", formatIsoDate(LocalDate(2026, 1, 9)))
    }

    // =========================================================================
    // FIXTURES
    // =========================================================================

    private fun emptyState() = StatsState()

    private fun stateWithSample(): StatsState {
        val jumpResults = listOf(
            result("r1", "test-jump", "2026-10-01T10:00:00Z", 58.0, passed = true),
            result("r2", "test-jump", "2026-11-01T10:00:00Z", 62.0, passed = true)
        )
        val plankResults = listOf(
            result("r3", "test-plank", "2026-10-15T10:00:00Z", 90.0, passed = true)
        )
        val sprintResults = listOf(
            result("r4", "test-sprint", "2026-10-20T10:00:00Z", 8.5, passed = false)
        )

        return StatsState(
            oppositionName = "Guardia Civil",
            allProgress = listOf(
                progress("test-jump", "Salto vertical", TestUnit.CENTIMETERS, best = 62.0, current = 62.0, trend = ProgressTrend.IMPROVING, attempts = 2),
                progress("test-plank", "Plancha", TestUnit.TIME, best = 90.0, current = 90.0, trend = ProgressTrend.STABLE, attempts = 1),
                progress("test-sprint", "Sprint 50 m", TestUnit.TIME, best = 8.5, current = 8.5, trend = ProgressTrend.DECLINING, attempts = 1),
                progress("test-flex", "Flexibilidad", TestUnit.CENTIMETERS, best = 30.0, current = 30.0, trend = ProgressTrend.STABLE, attempts = 1)
            ),
            resultsByTestId = mapOf(
                "test-jump" to jumpResults,
                "test-plank" to plankResults,
                "test-sprint" to sprintResults,
                "test-flex" to listOf(
                    result("r5", "test-flex", "2026-09-01T10:00:00Z", 30.0, passed = false)
                )
            ),
            goalsByTestId = mapOf(
                "test-jump" to TestGoal(
                    id = "goal-1",
                    clientId = "client-1",
                    physicalTestId = "test-jump",
                    targetValue = 65.0,
                    createdAt = generatedAt,
                    updatedAt = generatedAt
                )
            )
        )
    }

    private fun progress(
        id: String,
        name: String,
        unit: TestUnit,
        best: Double,
        current: Double,
        trend: ProgressTrend,
        attempts: Int
    ) = TestProgress(
        testId = id,
        testName = name,
        measurementUnit = unit,
        currentValue = current,
        bestValue = best,
        totalAttempts = attempts,
        trend = trend
    )

    private fun result(
        id: String,
        testId: String,
        date: String,
        value: Double,
        passed: Boolean
    ) = TestResult(
        id = id,
        clientId = "client-1",
        physicalTestId = testId,
        value = value,
        passed = passed,
        recordedDate = Instant.parse(date),
        createdAt = Instant.parse(date)
    )
}
