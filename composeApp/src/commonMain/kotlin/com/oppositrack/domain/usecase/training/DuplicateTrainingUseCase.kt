package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingExercise
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.user.GetUserByIdUseCase
import kotlin.time.Instant

/**
 * Use case to duplicate a training into a new date (F-14).
 *
 * Destination rules:
 * - Client duplicating TEST_SIMULATION -> TEST_SIMULATION (same physicalTestId).
 * - Client duplicating FREE / TRAINER_ASSIGNED -> FREE, no trainer, no physicalTest.
 * - Trainer duplicating TEST_SIMULATION -> TEST_SIMULATION, same client, trainer = user.
 * - Trainer duplicating FREE / TRAINER_ASSIGNED -> TRAINER_ASSIGNED, same client,
 *   trainer = user.
 *
 * NOTE entries cannot be duplicated. Comments, attachments, results and the
 * F-09/P-04 feedback (rpe, sessionNotes, sleepQuality, painLevel, energyLevel)
 * are never copied.
 */
class DuplicateTrainingUseCase(
    private val getTrainingDetailUseCase: GetTrainingDetailUseCase,
    private val getUserByIdUseCase: GetUserByIdUseCase,
    private val createTrainingUseCase: CreateTrainingUseCase
) : ParamsUseCase<DuplicateTrainingUseCase.Params, Training>() {

    data class Params(
        val trainingId: String,
        val currentUserId: String,
        val targetDate: Instant
    )

    override suspend fun execute(params: Params): Result<Training> {
        val trainingId = params.trainingId.trim()
        val currentUserId = params.currentUserId.trim()

        if (trainingId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("trainingId requerido"),
                "El ID del entrenamiento es requerido"
            )
        }
        if (currentUserId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("currentUserId requerido"),
                "El ID de usuario es requerido"
            )
        }

        val sourceResult = getTrainingDetailUseCase(
            GetTrainingDetailUseCase.Params(trainingId)
        )
        if (sourceResult is Result.Error) return sourceResult
        val source = (sourceResult as Result.Success).data

        if (source.isNote) {
            return Result.error(
                IllegalArgumentException("NOTE no se puede duplicar"),
                "Las notas no se pueden duplicar como entrenamiento"
            )
        }

        val userResult = getUserByIdUseCase(currentUserId)
        if (userResult is Result.Error) return userResult
        val user = (userResult as Result.Success).data

        val isOwnerClient = user.id == source.clientId
        val isAssignedTrainer = user.id == source.trainerId
        val isClientsTrainer = if (!isOwnerClient && !isAssignedTrainer) {
            val clientResult = getUserByIdUseCase(source.clientId)
            clientResult is Result.Success && clientResult.data.trainerId == user.id
        } else {
            false
        }

        if (!isOwnerClient && !isAssignedTrainer && !isClientsTrainer) {
            return Result.error(
                IllegalArgumentException("Sin permiso"),
                "No tienes permiso para duplicar este entrenamiento"
            )
        }

        val duplicatingAsTrainer = !isOwnerClient

        val isSimulation = source.trainingType == TrainingType.TEST_SIMULATION
        if (isSimulation && source.physicalTestId == null) {
            return Result.error(
                IllegalStateException("Simulación sin prueba física"),
                "La simulación original no tiene una prueba física asociada"
            )
        }

        val newType = when {
            isSimulation -> TrainingType.TEST_SIMULATION
            duplicatingAsTrainer -> TrainingType.TRAINER_ASSIGNED
            else -> TrainingType.FREE
        }

        val exercises = source.exercises
            .sortedBy { it.orderIndex }
            .map { exercise ->
                TrainingExercise(
                    id = "",
                    trainingId = "",
                    exerciseName = exercise.exerciseName,
                    physicalTestId = exercise.physicalTestId,
                    targetValue = exercise.targetValue,
                    sets = exercise.sets,
                    repetitions = exercise.repetitions,
                    notes = exercise.notes,
                    orderIndex = exercise.orderIndex
                )
            }

        return createTrainingUseCase(
            CreateTrainingUseCase.Params(
                clientId = if (duplicatingAsTrainer) source.clientId else user.id,
                trainerId = if (duplicatingAsTrainer) user.id else null,
                groupId = if (duplicatingAsTrainer) source.groupId else null,
                trainingType = newType,
                title = source.title,
                description = source.description,
                physicalTestId = if (isSimulation) source.physicalTestId else null,
                difficulty = source.difficulty,
                category = source.category,
                estimatedDuration = source.estimatedDuration,
                scheduledDate = params.targetDate,
                exercises = exercises,
                templateId = if (duplicatingAsTrainer) source.templateId else null,
                color = null
            )
        )
    }
}
