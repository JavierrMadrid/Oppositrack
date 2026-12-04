package com.oppositrack.presentation.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * V-05 · el detalle maestro-detalle cambia de cliente sin salir de la
 * composición. Las claves deben ser estables para el mismo cliente y distintas
 * entre clientes (y entre el detalle y sus estadísticas).
 */
class ViewModelKeysTest {

    @Test
    fun `keys are stable for the same client`() {
        assertEquals(clientDetailViewModelKey("client-1"), clientDetailViewModelKey("client-1"))
        assertEquals(clientStatsViewModelKey("client-1"), clientStatsViewModelKey("client-1"))
    }

    @Test
    fun `different clients get different keys`() {
        assertNotEquals(clientDetailViewModelKey("client-1"), clientDetailViewModelKey("client-2"))
        assertNotEquals(clientStatsViewModelKey("client-1"), clientStatsViewModelKey("client-2"))
    }

    @Test
    fun `detail and stats keys do not collide`() {
        assertNotEquals(clientDetailViewModelKey("client-1"), clientStatsViewModelKey("client-1"))
    }
}
