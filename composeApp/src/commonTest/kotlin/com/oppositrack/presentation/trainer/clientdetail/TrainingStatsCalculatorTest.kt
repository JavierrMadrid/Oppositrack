package com.oppositrack.presentation.trainer.clientdetail

import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.presentation.home.TrainingStatsFilter
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

/**
 * Tests puros de las gráficas de la ficha de cliente: mismas reglas que tenía
 * ClientStatsViewModel (solo COMPLETED, rango por filtro, sin notas).
 */
class TrainingStatsCalculatorTest {

    private val today = LocalDate(2026, 3, 15)
    private val now: Instant = Instant.parse("2026-03-15T10:00:00Z")

    private fun training(
        id: String,
        type: TrainingType,
        status: TrainingStatus,
        date: LocalDate,
        title: String = "Entrenamiento"
    ) = Training(
        id = id,
        clientId = "client-1",
        trainingType = type,
        title = title,
        scheduledDate = date.atStartOfDayIn(TimeZone.UTC),
        status = status,
        createdAt = now,
        updatedAt = now
    )

    @Test
    fun `last 7 days only counts completed trainings in range`() {
        val trainings = listOf(
            training("a", TrainingType.FREE, TrainingStatus.COMPLETED, today, "Hoy"),
            training("b", TrainingType.TEST_SIMULATION, TrainingStatus.COMPLETED, LocalDate(2026, 3, 2), "Salto"),
            training("c", TrainingType.NOTE, TrainingStatus.COMPLETED, today, "Nota"),
            training("d", TrainingType.TRAINER_ASSIGNED, TrainingStatus.SCHEDULED, today, "Pendiente")
        )

        val typeCounts = calculateTrainingTypeStats(
            trainings = trainings,
            filter = TrainingStatsFilter.LAST_7_DAYS,
            selectedMonth = 3,
            selectedYear = 2026,
            today = today
        )
        val testCounts = calculateTestTypeStats(
            trainings = trainings,
            filter = TrainingStatsFilter.LAST_7_DAYS,
            selectedMonth = 3,
            selectedYear = 2026,
            today = today
        )

        assertEquals(mapOf(TrainingType.FREE to 1), typeCounts)
        assertEquals(emptyMap(), testCounts)
    }

    @Test
    fun `monthly and yearly include the whole period and exclude notes`() {
        val trainings = listOf(
            training("a", TrainingType.FREE, TrainingStatus.COMPLETED, today, "Hoy"),
            training("b", TrainingType.TEST_SIMULATION, TrainingStatus.COMPLETED, LocalDate(2026, 3, 2), "Salto"),
            training("c", TrainingType.NOTE, TrainingStatus.COMPLETED, LocalDate(2026, 3, 10), "Nota"),
            training("e", TrainingType.TEST_SIMULATION, TrainingStatus.COMPLETED, LocalDate(2025, 12, 1), "Salto")
        )

        val monthlyTypes = calculateTrainingTypeStats(
            trainings, TrainingStatsFilter.MONTHLY, 3, 2026, today
        )
        val monthlyTests = calculateTestTypeStats(
            trainings, TrainingStatsFilter.MONTHLY, 3, 2026, today
        )
        val yearlyTypes = calculateTrainingTypeStats(
            trainings, TrainingStatsFilter.YEARLY, 3, 2026, today
        )
        val previousYearTests = calculateTestTypeStats(
            trainings, TrainingStatsFilter.YEARLY, 3, 2025, today
        )

        assertEquals(
            mapOf(TrainingType.FREE to 1, TrainingType.TEST_SIMULATION to 1),
            monthlyTypes
        )
        assertEquals(mapOf("Salto" to 1), monthlyTests)
        assertEquals(
            mapOf(TrainingType.FREE to 1, TrainingType.TEST_SIMULATION to 1),
            yearlyTypes
        )
        assertEquals(mapOf("Salto" to 1), previousYearTests)
    }
}
