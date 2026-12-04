package com.oppositrack.core.widget

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class WidgetCacheTest {

    private val now = Instant.parse("2026-12-04T10:00:00Z")
    private val store = InMemoryWidgetStore()
    private val cache = WidgetCache { store }

    @Test
    fun withoutPreviousWriteReturnsNull() {
        assertNull(cache.load())
    }

    @Test
    fun savesAndReadsEveryField() {
        val snapshot = WidgetSnapshot(
            nextTrainingTitle = "Press banca",
            nextTrainingAt = now + 1.days,
            currentStreak = 4,
            examDate = LocalDate(2027, 3, 12),
            updatedAt = now
        )

        assertTrue(cache.save(snapshot))
        val loaded = cache.load()!!

        assertEquals("Press banca", loaded.nextTrainingTitle)
        assertEquals(now + 1.days, loaded.nextTrainingAt)
        assertEquals(4, loaded.currentStreak)
        assertEquals(LocalDate(2027, 3, 12), loaded.examDate)
        assertEquals(now, loaded.updatedAt)
    }

    @Test
    fun doesNotRewriteWhenVisibleContentIsTheSame() {
        val snapshot = WidgetSnapshot(
            nextTrainingTitle = "Press banca",
            nextTrainingAt = now + 1.days,
            currentStreak = 4,
            examDate = LocalDate(2027, 3, 12),
            updatedAt = now
        )

        assertTrue(cache.save(snapshot))
        assertFalse(cache.save(snapshot.copy(updatedAt = now + 2.hours)))
        assertEquals(now, cache.load()!!.updatedAt)
    }

    @Test
    fun canRemoveTrainingAndExamDate() {
        assertTrue(
            cache.save(
                WidgetSnapshot(
                    nextTrainingTitle = "Press banca",
                    nextTrainingAt = now,
                    currentStreak = 2,
                    examDate = LocalDate(2027, 3, 12),
                    updatedAt = now
                )
            )
        )

        assertTrue(
            cache.save(
                WidgetSnapshot(
                    nextTrainingTitle = null,
                    nextTrainingAt = null,
                    currentStreak = 2,
                    examDate = null,
                    updatedAt = now + 1.days
                )
            )
        )

        val loaded = cache.load()!!
        assertNull(loaded.nextTrainingTitle)
        assertNull(loaded.nextTrainingAt)
        assertNull(loaded.examDate)
        assertEquals(2, loaded.currentStreak)
    }

    @Test
    fun clearRemovesTheCache() {
        cache.save(
            WidgetSnapshot(
                nextTrainingTitle = "Press banca",
                nextTrainingAt = now,
                updatedAt = now
            )
        )
        cache.clear()
        assertNull(cache.load())
    }
}
