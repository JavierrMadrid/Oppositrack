package com.oppositrack.core.widget

import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class WidgetSnapshotTest {

    private val now = Instant.parse("2026-12-04T09:00:00Z") // 10:00 en Madrid

    @Test
    fun fromTrainingsPicksNextPendingTrainingAndSkipsNotes() {
        val todayLater = training("today", "Press banca", now + 8.hours)
        val snapshot = WidgetSnapshot.fromTrainings(
            trainings = listOf(
                training("note", "Nota", now, type = TrainingType.NOTE),
                training("done", "Ya hecho", now, status = TrainingStatus.COMPLETED),
                training("past", "Ayer", now - 1.days),
                training("tomorrow", "Series", now + 1.days),
                todayLater
            ),
            currentStreak = 3,
            examDate = LocalDate(2027, 3, 12),
            now = now
        )

        assertEquals("Press banca", snapshot.nextTrainingTitle)
        assertEquals(todayLater.scheduledDate, snapshot.nextTrainingAt)
        assertEquals(3, snapshot.currentStreak)
        assertEquals(LocalDate(2027, 3, 12), snapshot.examDate)
    }

    @Test
    fun fromTrainingsReturnsNoTrainingWhenEverythingIsCompletedOrPast() {
        val snapshot = WidgetSnapshot.fromTrainings(
            trainings = listOf(
                training("done", "Hecho", now, status = TrainingStatus.COMPLETED),
                training("past", "Ayer", now - 1.days)
            ),
            currentStreak = 0,
            examDate = null,
            now = now
        )

        assertNull(snapshot.nextTrainingTitle)
        assertNull(snapshot.nextTrainingAt)
    }

    @Test
    fun contentEqualsIgnoresUpdatedAt() {
        val snapshot = WidgetSnapshot(
            nextTrainingTitle = "Press banca",
            nextTrainingAt = now,
            currentStreak = 4,
            examDate = LocalDate(2027, 3, 12),
            updatedAt = now
        )

        assertEquals(true, snapshot.contentEquals(snapshot.copy(updatedAt = now + 1.days)))
        assertEquals(
            false,
            snapshot.contentEquals(snapshot.copy(currentStreak = 5, updatedAt = now + 1.days))
        )
    }

    @Test
    fun currentStreakCountsConsecutiveDaysAndKeepsStreakBeforeToday() {
        val date = LocalDate(2026, 12, 4)
        val trainings = listOf(
            completed("d4", now),
            completed("d3", now - 1.days),
            completed("d2", now - 2.days),
            completed("d0", now - 4.days)
        )

        assertEquals(3, currentStreakDays(trainings, date))
        assertEquals(2, currentStreakDays(trainings.drop(1), date))
    }

    @Test
    fun currentStreakDoesNotCountNotes() {
        val date = LocalDate(2026, 12, 4)
        val trainings = listOf(
            training(
                "note",
                "Nota",
                now,
                status = TrainingStatus.COMPLETED,
                type = TrainingType.NOTE
            )
        )

        assertEquals(0, currentStreakDays(trainings, date))
    }

    private fun training(
        id: String,
        title: String,
        at: Instant,
        status: TrainingStatus = TrainingStatus.SCHEDULED,
        type: TrainingType = TrainingType.FREE
    ) = Training(
        id = id,
        clientId = "client",
        trainingType = type,
        title = title,
        scheduledDate = at,
        status = status,
        createdAt = at,
        updatedAt = at
    )

    private fun completed(id: String, at: Instant) =
        training(id, "Entreno", at, status = TrainingStatus.COMPLETED)
}
