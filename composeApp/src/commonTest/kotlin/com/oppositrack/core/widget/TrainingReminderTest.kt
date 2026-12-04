package com.oppositrack.core.widget

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

class TrainingReminderTest {

    @Test
    fun sanitizesHourAndMinuteOutOfRange() {
        val settings = TrainingReminderSettings(enabled = true, hour = 99, minute = -5)
            .sanitized()

        assertEquals(23, settings.hour)
        assertEquals(0, settings.minute)
        assertTrue(settings.enabled)
    }

    @Test
    fun formatsTimeWithTwoDigits() {
        assertEquals("07:05", TrainingReminderSettings(hour = 7, minute = 5).formattedTime)
        assertEquals("19:00", TrainingReminderSettings().formattedTime)
    }

    @Test
    fun savesSettingsInLocalStore() {
        val store = TrainingReminderStore { InMemoryWidgetStore() }
        store.save(TrainingReminderSettings(enabled = true, hour = 7, minute = 30))

        val loaded = store.load()
        assertTrue(loaded.enabled)
        assertEquals(7, loaded.hour)
        assertEquals(30, loaded.minute)
    }

    @Test
    fun storeSanitizesInvalidValuesOnReadAndWrite() {
        val store = TrainingReminderStore { InMemoryWidgetStore() }
        store.save(TrainingReminderSettings(enabled = true, hour = 42, minute = 90))

        assertEquals(23, store.load().hour)
        assertEquals(59, store.load().minute)
    }

    @Test
    fun managerSavesAndAsksThePlatformToReschedule() {
        var scheduled = 0
        val manager = TrainingReminderManager(
            store = TrainingReminderStore { InMemoryWidgetStore() },
            syncSchedule = { scheduled++ }
        )

        val saved = manager.save(TrainingReminderSettings(enabled = true, hour = 8, minute = 15))

        assertTrue(saved.enabled)
        assertEquals("08:15", saved.formattedTime)
        assertEquals(1, scheduled)
        assertEquals("08:15", manager.load().formattedTime)
    }

    @Test
    fun schedulesForTodayWhenTimeHasNotPassed() {
        // 10:00 UTC = 11:00 en Madrid (CET, diciembre).
        val now = Instant.parse("2026-12-04T10:00:00Z")
        val delay = delayUntilNextReminderMillis(
            TrainingReminderSettings(enabled = true, hour = 12, minute = 0),
            now = now
        )

        assertEquals(60 * 60 * 1000L, delay)
    }

    @Test
    fun schedulesForTomorrowWhenTimeHasPassed() {
        val now = Instant.parse("2026-12-04T10:00:00Z")
        val delay = delayUntilNextReminderMillis(
            TrainingReminderSettings(enabled = true, hour = 9, minute = 0),
            now = now
        )

        assertEquals(22 * 60 * 60 * 1000L, delay)
    }

    @Test
    fun schedulesForTomorrowWhenNowIsExactlyTheChosenTime() {
        val now = Instant.parse("2026-12-04T18:00:00Z") // 19:00 Madrid
        val delay = delayUntilNextReminderMillis(
            TrainingReminderSettings(enabled = true, hour = 19, minute = 0),
            now = now
        )

        assertEquals(24 * 60 * 60 * 1000L, delay)
    }
}
