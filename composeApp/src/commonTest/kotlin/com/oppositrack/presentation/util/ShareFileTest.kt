package com.oppositrack.presentation.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * P-22 · saneado del nombre de archivo antes de escribirlo en la caché o en el
 * directorio temporal. Evita salir del directorio de exportación.
 */
class ShareFileTest {

    @Test
    fun `keeps a normal file name untouched`() {
        assertEquals(
            "progreso-oppositrack-2026-12-04.png",
            sanitizeShareFileName("progreso-oppositrack-2026-12-04.png")
        )
    }

    @Test
    fun `removes path separators`() {
        val cleaned = sanitizeShareFileName("../../etc/passwd")
        assertFalse(cleaned.contains('/'))
        assertFalse(cleaned.contains('\\'))
        assertFalse(cleaned.contains(".."))
    }

    @Test
    fun `falls back to a generic name when empty`() {
        assertEquals("oppositrack", sanitizeShareFileName("   "))
    }
}
