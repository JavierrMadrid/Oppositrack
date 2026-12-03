package com.oppositrack.presentation.components

import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class TrainerSealTest {

    @Test
    fun trainerAssignedSeenByClientWithoutNameUsesGenericText() {
        val training = sampleTraining(TrainingType.TRAINER_ASSIGNED)

        assertEquals(
            "Preparado por tu entrenador",
            trainerSealText(training, isTrainerView = false)
        )
    }

    @Test
    fun trainerAssignedSeenByClientUsesTrainerNameWhenAvailable() {
        val training = sampleTraining(TrainingType.TRAINER_ASSIGNED)

        assertEquals(
            "Preparado por Ana López",
            trainerSealText(training, isTrainerView = false, trainerName = "Ana López")
        )
    }

    @Test
    fun blankTrainerNameFallsBackToGenericText() {
        val training = sampleTraining(TrainingType.TRAINER_ASSIGNED)

        assertEquals(
            "Preparado por tu entrenador",
            trainerSealText(training, isTrainerView = false, trainerName = "   ")
        )
    }

    @Test
    fun noSealOnTrainerAssignedViewedByTrainer() {
        val training = sampleTraining(TrainingType.TRAINER_ASSIGNED)

        assertNull(trainerSealText(training, isTrainerView = true, trainerName = "Ana López"))
    }

    @Test
    fun noSealForFreeTrainingSeenByClient() {
        val training = sampleTraining(TrainingType.FREE)

        assertNull(trainerSealText(training, isTrainerView = false))
    }

    @Test
    fun noSealForTestSimulationSeenByClient() {
        val training = sampleTraining(TrainingType.TEST_SIMULATION)

        assertNull(trainerSealText(training, isTrainerView = false))
    }

    @Test
    fun noSealForNoteSeenByClient() {
        val training = sampleTraining(TrainingType.NOTE)

        assertNull(trainerSealText(training, isTrainerView = false))
    }

    private fun sampleTraining(type: TrainingType) = Training(
        id = "training-1",
        clientId = "client-1",
        trainerId = "trainer-1",
        trainingType = type,
        title = "Fuerza de tren superior",
        scheduledDate = Instant.fromEpochSeconds(1_700_000_000),
        status = TrainingStatus.SCHEDULED,
        createdAt = Instant.fromEpochSeconds(1_699_000_000),
        updatedAt = Instant.fromEpochSeconds(1_699_000_000)
    )
}
