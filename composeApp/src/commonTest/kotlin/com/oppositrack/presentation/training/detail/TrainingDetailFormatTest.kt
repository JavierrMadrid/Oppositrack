package com.oppositrack.presentation.training.detail

import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingExercise
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * Tests puros del detalle del entrenamiento (F-08 temporizadores, F-09 RPE
 * y F-14 duplicado): formato del tiempo, progreso de ejercicios y combinación
 * de fecha + hora original.
 */
class TrainingDetailFormatTest {

    private val madrid = TimeZone.of("Europe/Madrid")

    // =====================================================================
    // F-08 · temporizadores
    // =====================================================================

    @Test
    fun `elapsed formats minutes and seconds`() {
        assertEquals("0:00", formatSessionElapsed(0))
        assertEquals("1:05", formatSessionElapsed(65))
        assertEquals("10:00", formatSessionElapsed(600))
        assertEquals("59:59", formatSessionElapsed(3599))
    }

    @Test
    fun `elapsed includes hours after one hour`() {
        assertEquals("1:00:00", formatSessionElapsed(3600))
        assertEquals("1:02:03", formatSessionElapsed(3723))
        assertEquals("12:00:00", formatSessionElapsed(43_200))
    }

    @Test
    fun `elapsed never goes negative`() {
        assertEquals("0:00", formatSessionElapsed(-30))
    }

    @Test
    fun `progress is zero when there are no exercises`() {
        assertEquals(0f, sessionProgress(0, 0))
        assertEquals(0f, sessionProgress(3, 0))
    }

    @Test
    fun `progress reports the completed fraction`() {
        assertEquals(0f, sessionProgress(0, 8))
        assertEquals(0.5f, sessionProgress(4, 8))
        assertEquals(1f, sessionProgress(8, 8))
    }

    @Test
    fun `progress clamps out of range values`() {
        assertEquals(1f, sessionProgress(12, 8))
        assertEquals(0f, sessionProgress(-2, 8))
    }

    // =====================================================================
    // F-09 · RPE
    // =====================================================================

    @Test
    fun `rpe labels follow the intensity bands`() {
        assertNull(rpeLabel(null))
        assertEquals("Suave", rpeLabel(1))
        assertEquals("Suave", rpeLabel(3))
        assertEquals("Moderado", rpeLabel(4))
        assertEquals("Moderado", rpeLabel(6))
        assertEquals("Duro", rpeLabel(7))
        assertEquals("Duro", rpeLabel(10))
        assertNull(rpeLabel(0))
        assertNull(rpeLabel(11))
    }

    // =====================================================================
    // F-14 · duplicado
    // =====================================================================

    @Test
    fun `combining a date keeps the source time in the device zone`() {
        val source = LocalDateTime(2025, 3, 10, 18, 30, 15).toInstant(madrid)

        val result = combineDateWithSourceTime(LocalDate(2025, 4, 2), source, madrid)
        val local = result.toLocalDateTime(madrid)

        assertEquals(LocalDate(2025, 4, 2), local.date)
        assertEquals(18, local.hour)
        assertEquals(30, local.minute)
        assertEquals(15, local.second)
    }

    @Test
    fun `default duplicate date is today for past or today trainings`() {
        val now = LocalDateTime(2025, 3, 10, 12, 0).toInstant(madrid)
        val past = LocalDateTime(2025, 3, 1, 9, 0).toInstant(madrid)
        val laterToday = LocalDateTime(2025, 3, 10, 20, 0).toInstant(madrid)

        assertEquals(LocalDate(2025, 3, 10), defaultDuplicateDate(past, now, madrid))
        assertEquals(LocalDate(2025, 3, 10), defaultDuplicateDate(laterToday, now, madrid))
        assertEquals(LocalDate(2025, 3, 10), defaultDuplicateDate(null, now, madrid))
    }

    @Test
    fun `default duplicate date skips to the next day for future trainings`() {
        val now = LocalDateTime(2025, 3, 10, 12, 0).toInstant(madrid)
        val future = LocalDateTime(2025, 3, 12, 8, 0).toInstant(madrid)

        assertEquals(LocalDate(2025, 3, 13), defaultDuplicateDate(future, now, madrid))
    }

    // =====================================================================
    // F-08 · estado derivado del detalle
    // =====================================================================

    @Test
    fun `session is only active when started and in progress`() {
        val scheduled = TrainingDetailState(
            currentUserId = "client",
            training = sampleTraining(status = TrainingStatus.SCHEDULED)
        )
        val started = TrainingDetailState(
            currentUserId = "client",
            training = sampleTraining(
                status = TrainingStatus.IN_PROGRESS,
                startedAt = Instant.fromEpochSeconds(1_700_000_000)
            )
        )

        assertFalse(scheduled.isSessionActive)
        assertTrue(started.isSessionActive)
        assertTrue(started.canShowSessionCard)
    }

    @Test
    fun `checks are only available for the client during an active session`() {
        val client = TrainingDetailState(
            currentUserId = "client",
            training = sampleTraining(
                status = TrainingStatus.IN_PROGRESS,
                startedAt = Instant.fromEpochSeconds(1_700_000_000)
            )
        )
        val trainer = client.copy(currentUserId = "trainer")

        assertTrue(client.canCheckExercises)
        assertFalse(trainer.canCheckExercises)
        assertFalse(trainer.canShowSessionCard)
    }

    @Test
    fun `completed training hides the session card and shows the feedback card`() {
        val completed = TrainingDetailState(
            currentUserId = "client",
            training = sampleTraining(status = TrainingStatus.COMPLETED)
        )
        val note = TrainingDetailState(
            currentUserId = "client",
            training = sampleTraining(
                status = TrainingStatus.COMPLETED,
                type = TrainingType.NOTE
            )
        )

        assertFalse(completed.canShowSessionCard)
        assertFalse(completed.canCheckExercises)
        assertTrue(completed.canShowFeedbackCard)
        assertFalse(note.canShowFeedbackCard)
    }

    @Test
    fun `notes cannot be duplicated`() {
        val note = TrainingDetailState(
            currentUserId = "client",
            training = sampleTraining(type = TrainingType.NOTE)
        )
        val free = note.copy(training = sampleTraining())

        assertFalse(note.canDuplicate)
        assertTrue(free.canDuplicate)
    }

    @Test
    fun `completed exercise count uses the flagged exercises`() {
        val state = TrainingDetailState(
            currentUserId = "client",
            training = sampleTraining(
                status = TrainingStatus.IN_PROGRESS,
                startedAt = Instant.fromEpochSeconds(1_700_000_000),
                exercises = listOf(
                    TrainingExercise(id = "e1", trainingId = "t1", exerciseName = "Press", isCompleted = true),
                    TrainingExercise(id = "e2", trainingId = "t1", exerciseName = "Sentadilla"),
                    TrainingExercise(id = "e3", trainingId = "t1", exerciseName = "Dominadas", isCompleted = true)
                )
            )
        )

        assertEquals(2, state.completedExerciseCount)
        assertEquals(3, state.totalExerciseCount)
        assertEquals(2f / 3f, sessionProgress(state.completedExerciseCount, state.totalExerciseCount))
    }

    // =====================================================================
    // Fixtures
    // =====================================================================

    private fun sampleTraining(
        status: TrainingStatus = TrainingStatus.SCHEDULED,
        type: TrainingType = TrainingType.FREE,
        startedAt: Instant? = null,
        exercises: List<TrainingExercise> = emptyList()
    ) = Training(
        id = "t1",
        clientId = "client",
        trainerId = null,
        trainingType = type,
        title = "Fuerza de tren superior",
        scheduledDate = Instant.fromEpochSeconds(1_700_000_000),
        status = status,
        exercises = exercises,
        createdAt = Instant.fromEpochSeconds(1_699_000_000),
        updatedAt = Instant.fromEpochSeconds(1_699_000_000),
        startedAt = startedAt
    )
}
