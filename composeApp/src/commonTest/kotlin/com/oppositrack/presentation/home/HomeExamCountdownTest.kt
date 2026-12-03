package com.oppositrack.presentation.home

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Tests puros de la cuenta atrás del examen (F-01): días restantes y texto
 * con singular/plural correcto. No dependen del reloj del sistema.
 */
class HomeExamCountdownTest {

    // =========================================================================
    // DÍAS RESTANTES
    // =========================================================================

    @Test
    fun `future exam date returns positive days`() {
        val today = LocalDate(2027, 1, 1)
        val exam = LocalDate(2027, 1, 31)

        assertEquals(30, daysUntilExam(today, exam))
    }

    @Test
    fun `exam today returns zero`() {
        val date = LocalDate(2027, 6, 15)

        assertEquals(0, daysUntilExam(date, date))
    }

    @Test
    fun `past exam date returns negative days`() {
        val today = LocalDate(2027, 3, 15)
        val exam = LocalDate(2027, 3, 10)

        assertEquals(-5, daysUntilExam(today, exam))
    }

    @Test
    fun `countdown crosses the year boundary`() {
        val today = LocalDate(2026, 12, 30)
        val exam = LocalDate(2027, 1, 1)

        assertEquals(2, daysUntilExam(today, exam))
    }

    @Test
    fun `leap year counts february 29`() {
        val today = LocalDate(2028, 2, 28)
        val exam = LocalDate(2028, 3, 1)

        assertEquals(2, daysUntilExam(today, exam))
    }

    @Test
    fun `non leap year skips february 29`() {
        val today = LocalDate(2027, 2, 28)
        val exam = LocalDate(2027, 3, 1)

        assertEquals(1, daysUntilExam(today, exam))
    }

    @Test
    fun `long countdown matches the exam date shown in the card`() {
        val today = LocalDate(2026, 12, 2)
        val exam = LocalDate(2027, 2, 24)

        // Del 2 dic al 31 dic: 29 días; enero: 31; hasta el 24 feb: 24.
        assertEquals(84, daysUntilExam(today, exam))
    }

    // =========================================================================
    // TEXTO CON SINGULAR Y PLURAL
    // =========================================================================

    @Test
    fun `countdown label uses plural for several days`() {
        assertEquals("Quedan 84 días", examCountdownLabel(84))
        assertEquals("Quedan 2 días", examCountdownLabel(2))
    }

    @Test
    fun `countdown label uses singular for one day`() {
        assertEquals("Queda 1 día", examCountdownLabel(1))
        assertEquals("Hace 1 día", examCountdownLabel(-1))
    }

    @Test
    fun `countdown label handles today and past dates`() {
        assertEquals("Es hoy", examCountdownLabel(0))
        assertEquals("Hace 3 días", examCountdownLabel(-3))
    }
}
