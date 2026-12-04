package com.oppositrack.domain.usecase.simulation

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.repository.SimulationReportRepository
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.CreateTrainingUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE
import com.oppositrack.domain.util.nextMonday
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toInstant

/**
 * P-15 · Convierte una prioridad del informe en un entrenamiento.
 *
 * Reglas:
 *  - la sesión debe ser de un entrenador y el informe debe ser suyo;
 *  - crea un TRAINER_ASSIGNED para el cliente del informe con el título y la
 *    descripción de la prioridad, su prueba física y el entrenador autor;
 *  - por defecto se programa el próximo lunes a las 18:00 en Europe/Madrid;
 *  - después marca la prioridad con converted_training_id. Si el guardado del
 *    id falla, borra el entrenamiento recién creado para no dejarlo huérfano;
 *  - si la prioridad ya estaba convertida devuelve el entrenamiento existente
 *    sin crear otro (idempotente, no duplica).
 */
class ConvertPriorityToTrainingUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val simulationReportRepository: SimulationReportRepository,
    private val trainingRepository: TrainingRepository,
    private val createTrainingUseCase: CreateTrainingUseCase
) : ParamsUseCase<ConvertPriorityToTrainingUseCase.Params, Training>() {

    data class Params(
        val priorityId: String,
        val scheduledDate: LocalDate = nextMonday(),
        val hour: Int = 18
    )

    override suspend fun execute(params: Params): Result<Training> {
        val priorityId = params.priorityId.trim()
        if (priorityId.isEmpty()) {
            return invalid("La prioridad no es válida")
        }
        if (params.hour !in 0..23) {
            return invalid("La hora debe estar entre 0 y 23")
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo convertir la prioridad: inicia sesión de nuevo"
            )
        } ?: return invalid("No se pudo convertir la prioridad: inicia sesión de nuevo")

        if (!user.isTrainer) {
            return invalid("Solo un entrenador puede convertir una prioridad en entrenamiento")
        }

        val priority = when (
            val priorityResult = simulationReportRepository.getPriorityById(priorityId)
        ) {
            is Result.Success -> priorityResult.data
                ?: return invalid("No se encontró la prioridad")
            is Result.Error -> return Result.error(
                priorityResult.exception,
                priorityResult.message ?: "No se pudo cargar la prioridad"
            )
        }

        val report = when (
            val reportResult = simulationReportRepository.getById(priority.reportId)
        ) {
            is Result.Success -> reportResult.data
                ?: return invalid("No se encontró el informe de la prioridad")
            is Result.Error -> return Result.error(
                reportResult.exception,
                reportResult.message ?: "No se pudo cargar el informe"
            )
        }

        if (report.trainerId != user.id) {
            return invalid("Solo el entrenador autor puede convertir una prioridad")
        }

        /* Ya convertida: devolver el entrenamiento existente sin duplicar. */
        priority.convertedTrainingId?.let { existingId ->
            return when (val existing = trainingRepository.getTrainingById(existingId)) {
                is Result.Success -> Result.success(existing.data)
                is Result.Error -> invalid(
                    "La prioridad ya está convertida en un entrenamiento"
                )
            }
        }

        val scheduledInstant = LocalDateTime(
            date = params.scheduledDate,
            time = LocalTime(params.hour, 0)
        ).toInstant(APP_TIME_ZONE)

        val description = listOf(priority.reason, priority.suggestedAction)
            .filter { it.isNotBlank() }
            .joinToString("\n")

        val created = when (
            val trainingResult = createTrainingUseCase(
                CreateTrainingUseCase.Params(
                    clientId = report.clientId,
                    trainerId = user.id,
                    groupId = null,
                    trainingType = TrainingType.TRAINER_ASSIGNED,
                    title = priority.title,
                    description = description,
                    physicalTestId = priority.physicalTestId,
                    scheduledDate = scheduledInstant,
                    exercises = emptyList()
                )
            )
        ) {
            is Result.Success -> trainingResult.data
            is Result.Error -> return Result.error(
                trainingResult.exception,
                trainingResult.message ?: "No se pudo crear el entrenamiento de la prioridad"
            )
        }

        return when (
            val markResult = simulationReportRepository.markPriorityConverted(
                priorityId = priority.id,
                trainingId = created.id
            )
        ) {
            is Result.Success -> Result.success(created)
            is Result.Error -> {
                // Best-effort: el entrenamiento no debe quedar sin prioridad.
                trainingRepository.deleteTraining(created.id)
                Result.error(
                    markResult.exception,
                    markResult.message
                        ?: "No se pudo marcar la prioridad como convertida"
                )
            }
        }
    }

    private fun invalid(message: String): Result<Training> =
        Result.error(IllegalArgumentException(message), message)
}
