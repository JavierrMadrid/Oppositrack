package com.oppositrack.presentation.components

import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock

/**
 * P-04 · textos y resumen del check-in de 3 toques.
 */
class CheckInFormatTest {

    @Test
    fun `labels follow the direction of each scale`() {
        assertEquals("Muy malo", sleepQualityLabel(1))
        assertEquals("Muy bueno", sleepQualityLabel(5))
        assertEquals("Sin dolor", painLevelLabel(1))
        assertEquals("Mucho", painLevelLabel(5))
        assertEquals("Agotado", energyLevelLabel(1))
        assertEquals("A tope", energyLevelLabel(5))
    }

    @Test
    fun `labels are null for missing or out-of-range values`() {
        assertNull(sleepQualityLabel(null))
        assertNull(painLevelLabel(0))
        assertNull(energyLevelLabel(6))
    }

    @Test
    fun `summary only includes the registered values`() {
        val training = sampleTraining(sleep = 4, pain = null, energy = 2)

        assertTrue(training.hasCheckIn())
        assertEquals("Sueño 4/5 · Energía 2/5", training.checkInSummary())
    }

    @Test
    fun `summary is null without any value`() {
        val training = sampleTraining(sleep = null, pain = null, energy = null)

        assertFalse(training.hasCheckIn())
        assertNull(training.checkInSummary())
        assertFalse(isHighPain(null))
        assertTrue(isHighPain(4))
        assertFalse(isHighPain(3))
    }

    private fun sampleTraining(sleep: Int?, pain: Int?, energy: Int?): Training {
        val now = Clock.System.now()
        return Training(
            id = "training-1",
            clientId = "client-1",
            trainingType = TrainingType.FREE,
            title = "Entreno",
            scheduledDate = now,
            status = TrainingStatus.COMPLETED,
            createdAt = now,
            updatedAt = now,
            sleepQuality = sleep,
            painLevel = pain,
            energyLevel = energy
        )
    }
}
