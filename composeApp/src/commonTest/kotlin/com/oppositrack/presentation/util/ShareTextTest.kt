package com.oppositrack.presentation.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Tests del texto compartible del resumen de progreso (F-24).
 */
class ShareTextTest {

    @Test
    fun `falls back to the generic title and pluralises counters`() {
        val text = buildProgressShareText(
            oppositionName = null,
            testsWithData = 3,
            totalResults = 12,
            passRatePercent = 75,
            bestTestName = "Press banca",
            bestMark = "62 cm"
        )

        assertTrue(text.startsWith("Mi progreso en Oppositrack"))
        assertTrue(text.contains("• 3 pruebas con datos"))
        assertTrue(text.contains("• 12 resultados registrados"))
        assertTrue(text.contains("• 75 % de aprobados"))
        assertTrue(text.contains("• Mejor marca en Press banca: 62 cm"))
        assertTrue(text.endsWith("Entrenando para mi oposición con Oppositrack"))
    }

    @Test
    fun `uses the opposition name and singular forms when available`() {
        val text = buildProgressShareText(
            oppositionName = "Guardia Civil",
            testsWithData = 1,
            totalResults = 1,
            passRatePercent = 100,
            bestTestName = "Salto vertical",
            bestMark = "48 cm"
        )

        assertTrue(text.startsWith("Guardia Civil"))
        assertTrue(text.contains("• 1 prueba con datos"))
        assertTrue(text.contains("• 1 resultado registrado"))
    }

    @Test
    fun `omits the best mark line when there is no data`() {
        val text = buildProgressShareText(
            oppositionName = " ",
            testsWithData = 0,
            totalResults = 0,
            passRatePercent = 0,
            bestTestName = null,
            bestMark = null
        )

        assertTrue(text.startsWith("Mi progreso en Oppositrack"))
        assertFalse(text.contains("Mejor marca"))
        assertEquals(
            "Mi progreso en Oppositrack\n\n" +
                "• 0 pruebas con datos\n" +
                "• 0 resultados registrados\n" +
                "• 0 % de aprobados\n\n" +
                "Entrenando para mi oposición con Oppositrack",
            text
        )
    }
}
