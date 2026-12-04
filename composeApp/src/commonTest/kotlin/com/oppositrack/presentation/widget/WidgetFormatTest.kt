package com.oppositrack.presentation.widget

import com.oppositrack.core.widget.WidgetSnapshot
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class WidgetFormatTest {

    private val today = LocalDate(2026, 12, 4)

    @Test
    fun withoutCacheInvitesToOpenTheApp() {
        val text = buildHomeWidgetText(null, today)

        assertEquals("Abre Oppositrack", text.trainingTitle)
        assertEquals("Sin racha aún", text.streakLabel)
        assertEquals("", text.countdownLabel)
    }

    @Test
    fun paintsTomorrowSingularStreakAndCountdown() {
        val text = buildHomeWidgetText(
            WidgetSnapshot(
                nextTrainingTitle = "Press banca",
                nextTrainingAt = Instant.parse("2026-12-05T18:00:00Z"), // 19:00 Madrid
                currentStreak = 1,
                examDate = LocalDate(2026, 12, 16)
            ),
            today
        )

        assertEquals("Press banca", text.trainingTitle)
        assertEquals("Mañana · 19:00", text.trainingWhen)
        assertEquals("Racha: 1 día", text.streakLabel)
        assertEquals("Faltan 12 días para el examen", text.countdownLabel)
    }

    @Test
    fun paintsTodayAndExamDay() {
        val text = buildHomeWidgetText(
            WidgetSnapshot(
                nextTrainingTitle = "Series",
                nextTrainingAt = Instant.parse("2026-12-04T07:30:00Z"), // 08:30 Madrid
                currentStreak = 5,
                examDate = today
            ),
            today
        )

        assertEquals("Hoy · 08:30", text.trainingWhen)
        assertEquals("Racha: 5 días", text.streakLabel)
        assertEquals("¡Hoy es el examen!", text.countdownLabel)
    }

    @Test
    fun reminderForTomorrowCombinesTrainingAndExam() {
        val content = buildReminderContent(
            WidgetSnapshot(
                nextTrainingTitle = "Press banca",
                nextTrainingAt = Instant.parse("2026-12-05T18:00:00Z"),
                examDate = LocalDate(2026, 12, 16)
            ),
            today
        )!!

        assertEquals("Entrenamiento de mañana", content.title)
        assertEquals(
            "Mañana tienes Press banca. Te quedan 12 días para el examen.",
            content.body
        )
    }

    @Test
    fun reminderForTodayUsesTodayTitle() {
        val content = buildReminderContent(
            WidgetSnapshot(
                nextTrainingTitle = "Series",
                nextTrainingAt = Instant.parse("2026-12-04T07:30:00Z") // 08:30 Madrid
            ),
            today
        )!!

        assertEquals("Entrenamiento de hoy", content.title)
        assertEquals("Hoy tienes Series.", content.body)
    }

    @Test
    fun reminderForExamOnlyUsesSingular() {
        val content = buildReminderContent(
            WidgetSnapshot(examDate = LocalDate(2026, 12, 5)),
            today
        )!!

        assertEquals("Oppositrack", content.title)
        assertEquals("Te queda 1 día para el examen.", content.body)
    }

    @Test
    fun noUpcomingTrainingOrExamMeansNoReminder() {
        assertNull(buildReminderContent(null, today))
        assertNull(
            buildReminderContent(
                WidgetSnapshot(
                    nextTrainingTitle = "Ayer",
                    nextTrainingAt = Instant.parse("2026-12-03T18:00:00Z")
                ),
                today
            )
        )
    }

    @Test
    fun pastTrainingIsNotAnnouncedButCountdownIs() {
        val content = buildReminderContent(
            WidgetSnapshot(
                nextTrainingTitle = "Ayer",
                nextTrainingAt = Instant.parse("2026-12-03T18:00:00Z"),
                examDate = LocalDate(2026, 12, 16)
            ),
            today
        )!!

        assertEquals("Oppositrack", content.title)
        assertEquals("Te quedan 12 días para el examen.", content.body)
        assertTrue(content.body.contains("Te quedan"))
    }
}
