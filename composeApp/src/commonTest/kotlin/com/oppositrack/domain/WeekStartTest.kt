package com.oppositrack.domain

import com.oppositrack.domain.util.currentWeekStart
import com.oppositrack.domain.util.weekStartOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/**
 * Tests del helper puro de semana ISO (P-05): lunes como inicio, domingo al
 * final y cambios de año.
 */
class WeekStartTest {

    @Test
    fun mondayIsItsOwnWeekStart() {
        assertEquals(
            LocalDate(2026, 11, 30),
            weekStartOf(LocalDate(2026, 11, 30))
        )
    }

    @Test
    fun wednesdayResolvesToPreviousMonday() {
        assertEquals(
            LocalDate(2026, 11, 30),
            weekStartOf(LocalDate(2026, 12, 2))
        )
    }

    @Test
    fun sundayResolvesToPreviousMonday() {
        assertEquals(
            LocalDate(2026, 11, 30),
            weekStartOf(LocalDate(2026, 12, 6))
        )
    }

    @Test
    fun newYearResolvesAcrossPreviousYear() {
        // 2026-01-01 es jueves: la semana empieza el lunes 2025-12-29.
        assertEquals(
            LocalDate(2025, 12, 29),
            weekStartOf(LocalDate(2026, 1, 1))
        )
    }

    @Test
    fun fridayResolvesAcrossPreviousYear() {
        // 2027-01-01 es viernes: la semana empieza el lunes 2026-12-28.
        assertEquals(
            LocalDate(2026, 12, 28),
            weekStartOf(LocalDate(2027, 1, 1))
        )
    }

    @Test
    fun leapDayResolvesToMonday() {
        assertEquals(
            LocalDate(2028, 2, 28),
            weekStartOf(LocalDate(2028, 2, 29))
        )
    }

    @Test
    fun currentWeekStartUsesMadridLocalDate() {
        // Domingo 2026-12-06 a las 23:30 UTC = lunes 2026-12-07 a las 00:30 en
        // Madrid. La semana debe ser la nueva, no la del domingo en UTC.
        val clock = FixedClock(Instant.parse("2026-12-06T23:30:00Z"))

        assertEquals(
            LocalDate(2026, 12, 7),
            currentWeekStart(clock = clock, zone = TimeZone.of("Europe/Madrid"))
        )
    }

    @Test
    fun currentWeekStartIsAlwaysMonday() {
        assertEquals(DayOfWeek.MONDAY, currentWeekStart().dayOfWeek)
    }

    private class FixedClock(private val instant: Instant) : Clock {
        override fun now(): Instant = instant
    }
}
