package com.oppositrack.presentation.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * V-05 · umbral y anchura del maestro-detalle. Son funciones puras para que el
 * comportamiento en los límites no dependa de un dispositivo.
 */
class TwoPaneLayoutTest {

    @Test
    fun `below 840 dp keeps a single pane`() {
        assertFalse(shouldUseTwoPane(0f))
        assertFalse(shouldUseTwoPane(320f))
        assertFalse(shouldUseTwoPane(600f))
        assertFalse(shouldUseTwoPane(839f))
        assertFalse(shouldUseTwoPane(839.9f))
    }

    @Test
    fun `840 dp and above uses two panes`() {
        assertTrue(shouldUseTwoPane(840f))
        assertTrue(shouldUseTwoPane(840.1f))
        assertTrue(shouldUseTwoPane(1200f))
        assertTrue(shouldUseTwoPane(2000f))
    }

    @Test
    fun `master pane stays between 360 and 420 dp`() {
        // En el umbral la proporción daría menos de 360: se aplica el mínimo.
        assertEquals(360f, masterPaneWidthDp(840f))
        assertEquals(360f, masterPaneWidthDp(1000f))
        // En ventanas muy anchas nunca pasa del máximo.
        assertEquals(420f, masterPaneWidthDp(1400f))
        assertEquals(420f, masterPaneWidthDp(2400f))
        // En un punto intermedio crece con la ventana.
        assertTrue(masterPaneWidthDp(1200f) in 360f..420f)
        assertTrue(masterPaneWidthDp(1250f) > masterPaneWidthDp(1150f))
    }
}
