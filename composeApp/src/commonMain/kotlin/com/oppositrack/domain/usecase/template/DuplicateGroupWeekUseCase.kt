package com.oppositrack.domain.usecase.template

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.NewTraining
import com.oppositrack.domain.model.TrainingExercise
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE
import com.oppositrack.domain.util.weekStartOf
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * Duplica una semana completa de un grupo en la semana siguiente (P-12).
 *
 * Reglas:
 * - el entrenador se resuelve con la sesión y el grupo debe ser suyo;
 * - se leen los entrenamientos del grupo en [Params.sourceWeekStart,
 *   sourceWeekStart + 7 días), con sus ejercicios;
 * - las copias se desplazan los días que haya entre la semana origen y la
 *   destino conservando la hora local de Europe/Madrid (no se suma un
 *   intervalo fijo de 24 h, para no romper el cambio de hora);
 * - se copian cliente, grupo, plantilla, título, descripción, dificultad,
 *   duración, notas y ejercicios; el estado pasa a SCHEDULED y se descartan
 *   RPE, notas de sesión, check-in, comentarios, adjuntos, resultados,
 *   simulación agrupada y color;
 * - las notas (TrainingType.NOTE) no se duplican, igual que en
 *   DuplicateTrainingUseCase;
 * - una semana vacía devuelve 0 (no es un error);
 * - la inserción es un único lote con [TrainingRepository.createTrainingsBatch]:
 *   si falla, no se duplica ninguna fila.
 */
class DuplicateGroupWeekUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val groupRepository: GroupRepository,
    private val trainingRepository: TrainingRepository
) : ParamsUseCase<DuplicateGroupWeekUseCase.Params, Int>() {

    data class Params(
        val groupId: String,
        val sourceWeekStart: LocalDate,
        val targetWeekStart: LocalDate = sourceWeekStart.plus(7, DateTimeUnit.DAY)
    )

    override suspend fun execute(params: Params): Result<Int> {
        val groupId = params.groupId.trim()
        if (groupId.isEmpty()) {
            return invalid("Grupo no válido")
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo duplicar la semana: inicia sesión de nuevo"
            )
        } ?: return invalid("No se pudo duplicar la semana: inicia sesión de nuevo")

        if (!user.isTrainer) {
            return invalid("Solo un entrenador puede duplicar la semana de un grupo")
        }

        val group = when (val groupResult = groupRepository.getGroupById(groupId)) {
            is Result.Success -> groupResult.data
            is Result.Error -> return Result.error(
                groupResult.exception,
                groupResult.message ?: "No se pudo cargar el grupo"
            )
        }

        if (group.trainerId != user.id) {
            return invalid("No puedes duplicar la semana de un grupo que no es tuyo")
        }

        val sourceWeekStart = weekStartOf(params.sourceWeekStart)
        val targetWeekStart = weekStartOf(params.targetWeekStart)
        val offsetDays = targetWeekStart.toEpochDays() - sourceWeekStart.toEpochDays()

        val rangeStart = sourceWeekStart.atStartOfDayIn(APP_TIME_ZONE)
        val rangeEnd = sourceWeekStart
            .plus(7, DateTimeUnit.DAY)
            .atStartOfDayIn(APP_TIME_ZONE)

        val sourceTrainings = when (
            val result = trainingRepository.getTrainingsForGroupInRange(
                groupId = groupId,
                start = rangeStart,
                endExclusive = rangeEnd
            )
        ) {
            is Result.Success -> result.data
            is Result.Error -> return Result.error(
                result.exception,
                result.message ?: "No se pudieron cargar los entrenamientos de la semana"
            )
        }

        val copies = sourceTrainings
            .filterNot { it.isNote }
            .map { training ->
                val local = training.scheduledDate.toLocalDateTime(APP_TIME_ZONE)
                val targetDate = LocalDate.fromEpochDays(
                    local.date.toEpochDays() + offsetDays
                )
                val targetInstant = LocalDateTime(targetDate, local.time)
                    .toInstant(APP_TIME_ZONE)
                // TRAINER_ASSIGNED exige trainer_id en la base; si el origen
                // lo perdió, se usa el entrenador de la sesión.
                val copyTrainerId = training.trainerId
                    ?: user.id.takeIf { training.isTrainerAssigned }

                NewTraining(
                    clientId = training.clientId,
                    trainerId = copyTrainerId,
                    groupId = training.groupId,
                    trainingType = training.trainingType,
                    title = training.title,
                    description = training.description,
                    physicalTestId = training.physicalTestId,
                    templateId = training.templateId,
                    difficulty = training.difficulty,
                    category = training.category,
                    estimatedDuration = training.estimatedDuration,
                    scheduledDate = targetInstant,
                    exercises = training.exercises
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
                        },
                    color = null,
                    simulationGroupId = null,
                    status = TrainingStatus.SCHEDULED
                )
            }

        if (copies.isEmpty()) {
            return Result.success(0)
        }

        return when (val result = trainingRepository.createTrainingsBatch(copies)) {
            is Result.Success -> Result.success(result.data.size)
            is Result.Error -> Result.error(
                result.exception,
                result.message ?: "No se pudo duplicar la semana del grupo"
            )
        }
    }

    private fun invalid(message: String): Result<Int> =
        Result.error(IllegalArgumentException(message), message)
}
