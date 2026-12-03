package com.oppositrack.presentation.calls

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Tests puros del formato del calendario de convocatorias (F-05): rangos de
 * inscripción, días restantes, estado del plazo y fechas pasadas. No dependen
 * del reloj del sistema.
 */
class CallsFormattingTest {

    private val today = LocalDate(2027, 2, 10)

    // =========================================================================
    // RANGO DE INSCRIPCIÓN
    // =========================================================================

    @Test
    fun `formatRegistrationRange includes start and end when both exist`() {
        assertEquals(
            "Inscripción del 1 feb 2027 al 15 feb 2027",
            formatRegistrationRange(
                start = LocalDate(2027, 2, 1),
                end = LocalDate(2027, 2, 15)
            )
        )
    }

    @Test
    fun `formatRegistrationRange uses only the start when end is missing`() {
        assertEquals(
            "Inscripción desde el 1 mar 2027",
            formatRegistrationRange(start = LocalDate(2027, 3, 1), end = null)
        )
    }

    @Test
    fun `formatRegistrationRange uses only the end when start is missing`() {
        assertEquals(
            "Inscripción hasta el 30 abr 2027",
            formatRegistrationRange(start = null, end = LocalDate(2027, 4, 30))
        )
    }

    @Test
    fun `formatRegistrationRange explains when there is no deadline`() {
        assertEquals(
            "Sin plazo de inscripción publicado",
            formatRegistrationRange(start = null, end = null)
        )
    }

    // =========================================================================
    // FECHAS
    // =========================================================================

    @Test
    fun `formatCallDateLong writes the month in Spanish`() {
        assertEquals("1 de septiembre de 2027", formatCallDateLong(LocalDate(2027, 9, 1)))
    }

    @Test
    fun `formatCallDateShort uses the abbreviated month`() {
        assertEquals("31 dic 2026", formatCallDateShort(LocalDate(2026, 12, 31)))
    }

    // =========================================================================
    // DÍAS RESTANTES
    // =========================================================================

    @Test
    fun `daysUntil is positive for future dates`() {
        assertEquals(30, daysUntil(today, LocalDate(2027, 3, 12)))
    }

    @Test
    fun `daysUntil is zero for the same day`() {
        assertEquals(0, daysUntil(today, today))
    }

    @Test
    fun `daysUntil is negative for past dates`() {
        assertEquals(-6, daysUntil(today, LocalDate(2027, 2, 4)))
    }

    @Test
    fun `daysUntil crosses the year boundary`() {
        assertEquals(
            2,
            daysUntil(LocalDate(2026, 12, 30), LocalDate(2027, 1, 1))
        )
    }

    @Test
    fun `daysUntil counts february 29 in leap years`() {
        assertEquals(
            2,
            daysUntil(LocalDate(2028, 2, 28), LocalDate(2028, 3, 1))
        )
    }

    @Test
    fun `daysRemainingLabel uses plural for several days`() {
        assertEquals("Faltan 21 días", daysRemainingLabel(21))
        assertEquals("Faltan 2 días", daysRemainingLabel(2))
    }

    @Test
    fun `daysRemainingLabel uses singular for one day`() {
        assertEquals("Falta 1 día", daysRemainingLabel(1))
    }

    @Test
    fun `daysRemainingLabel handles today and past dates`() {
        assertEquals("Es hoy", daysRemainingLabel(0))
        assertEquals("Pasó ayer", daysRemainingLabel(-1))
        assertEquals("Pasó hace 4 días", daysRemainingLabel(-4))
    }

    // =========================================================================
    // ESTADO DE INSCRIPCIÓN
    // =========================================================================

    @Test
    fun `registrationStatus is upcoming before the start`() {
        assertEquals(
            RegistrationStatus.UPCOMING,
            registrationStatus(
                today = today,
                start = LocalDate(2027, 2, 15),
                end = LocalDate(2027, 2, 28)
            )
        )
    }

    @Test
    fun `registrationStatus is open from the start day`() {
        assertEquals(
            RegistrationStatus.OPEN,
            registrationStatus(
                today = today,
                start = today,
                end = LocalDate(2027, 2, 28)
            )
        )
    }

    @Test
    fun `registrationStatus is open inside the range`() {
        assertEquals(
            RegistrationStatus.OPEN,
            registrationStatus(
                today = today,
                start = LocalDate(2027, 2, 1),
                end = LocalDate(2027, 2, 28)
            )
        )
    }

    @Test
    fun `registrationStatus is open on the last day`() {
        assertEquals(
            RegistrationStatus.OPEN,
            registrationStatus(today = today, start = LocalDate(2027, 2, 1), end = today)
        )
    }

    @Test
    fun `registrationStatus is closed after the end`() {
        assertEquals(
            RegistrationStatus.CLOSED,
            registrationStatus(
                today = today,
                start = LocalDate(2027, 1, 1),
                end = LocalDate(2027, 2, 9)
            )
        )
    }

    @Test
    fun `registrationStatus with only a start is upcoming or open`() {
        assertEquals(
            RegistrationStatus.UPCOMING,
            registrationStatus(today = today, start = LocalDate(2027, 3, 1), end = null)
        )
        assertEquals(
            RegistrationStatus.OPEN,
            registrationStatus(today = today, start = LocalDate(2027, 1, 1), end = null)
        )
    }

    @Test
    fun `registrationStatus with only an end is open until the end`() {
        assertEquals(
            RegistrationStatus.OPEN,
            registrationStatus(today = today, start = null, end = LocalDate(2027, 2, 11))
        )
        assertEquals(
            RegistrationStatus.CLOSED,
            registrationStatus(today = today, start = null, end = LocalDate(2027, 2, 9))
        )
    }

    @Test
    fun `registrationStatus is not announced without dates`() {
        assertEquals(
            RegistrationStatus.NOT_ANNOUNCED,
            registrationStatus(today = today, start = null, end = null)
        )
    }

    @Test
    fun `registrationStatus ignores inverted ranges`() {
        assertEquals(
            RegistrationStatus.NOT_ANNOUNCED,
            registrationStatus(
                today = today,
                start = LocalDate(2027, 3, 1),
                end = LocalDate(2027, 2, 1)
            )
        )
    }

    @Test
    fun `registrationStatusLabel is explicit for every status`() {
        assertEquals("Inscripción abierta", registrationStatusLabel(RegistrationStatus.OPEN))
        assertEquals("Inscripción próximamente", registrationStatusLabel(RegistrationStatus.UPCOMING))
        assertEquals("Inscripción cerrada", registrationStatusLabel(RegistrationStatus.CLOSED))
        assertEquals("Sin plazo publicado", registrationStatusLabel(RegistrationStatus.NOT_ANNOUNCED))
    }

    // =========================================================================
    // FECHAS PASADAS
    // =========================================================================

    @Test
    fun `isPastCall is true only after the call date`() {
        assertTrue(isPastCall(today, LocalDate(2027, 2, 9)))
        assertFalse(isPastCall(today, today))
        assertFalse(isPastCall(today, LocalDate(2027, 2, 11)))
    }
}
