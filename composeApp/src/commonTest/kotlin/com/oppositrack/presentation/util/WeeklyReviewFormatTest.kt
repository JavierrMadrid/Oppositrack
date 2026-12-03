package com.oppositrack.presentation.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/**
 * P-05 · formatos de fecha de la revisión semanal: se escribe el día de la
 * zona de producto (Europe/Madrid), no el de UTC.
 */
class WeeklyReviewFormatTest {

    @Test
    fun `formats the review date in the product time zone`() {
        // 2 dic 2026 a las 23:30 UTC ya es 3 dic en Madrid (UTC+1 en invierno).
        val reviewedAt = Instant.parse("2026-12-02T23:30:00Z")

        assertEquals("3 dic 2026", formatReviewDate(reviewedAt))
    }

    @Test
    fun `respects the zone passed by the caller`() {
        val reviewedAt = Instant.parse("2026-12-02T23:30:00Z")

        assertEquals("2 dic 2026", formatReviewDate(reviewedAt, TimeZone.UTC))
    }

    @Test
    fun `labels the week with its monday`() {
        assertEquals("Semana del 30 nov 2026", formatReviewWeekLabel(LocalDate(2026, 11, 30)))
    }
}
