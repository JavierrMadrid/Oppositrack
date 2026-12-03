package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingExercise
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.repository.TrainingRepository
import kotlin.time.Instant

/**
 * Use case to create a new training
 *
 * Supports two training types:
 * - FREE: Self-managed training with title + description (no exercises required)
 * - TEST_SIMULATION: Simulation of physical test (requires physicalTestId)
 */
class CreateTrainingUseCase(
    private val trainingRepository: TrainingRepository
) : ParamsUseCase<CreateTrainingUseCase.Params, Training>() {

    data class Params(
        val clientId: String,
        val trainerId: String?,
        val groupId: String?,
        val trainingType: TrainingType,
        val title: String,
        val description: String?,
        val physicalTestId: String?,
        val difficulty: TemplateDifficulty? = null,
        val category: TemplateCategory? = null,
        val estimatedDuration: Int? = null,
        val scheduledDate: Instant,
        val exercises: List<TrainingExercise> = emptyList(),
        val templateId: String? = null,
        val color: String? = null,
        // F-03 · simulacro completo: agrupa las pruebas del mismo simulacro
        val simulationGroupId: String? = null
    )

    override suspend fun execute(params: Params): Result<Training> {
        // Validate
        if (params.title.isBlank()) {
            return Result.error(
                IllegalArgumentException("Título vacío"),
                "El entrenamiento debe tener un título"
            )
        }

        // Validate TEST_SIMULATION specific requirements
        if (params.trainingType == TrainingType.TEST_SIMULATION) {
            if (params.physicalTestId == null) {
                return Result.error(
                    IllegalArgumentException("physicalTestId requerido"),
                    "Una simulación de prueba debe estar asociada a una prueba física"
                )
            }
        }

        // Validate FREE training specific requirements
        if (params.trainingType == TrainingType.FREE) {
            if (params.physicalTestId != null) {
                return Result.error(
                    IllegalArgumentException("physicalTestId debe ser null"),
                    "Un entrenamiento libre no puede tener prueba física asociada"
                )
            }
        }

        return trainingRepository.createTraining(
            clientId = params.clientId,
            trainerId = params.trainerId,
            groupId = params.groupId,
            trainingType = params.trainingType,
            title = params.title,
            description = params.description,
            physicalTestId = params.physicalTestId,
            templateId = params.templateId,
            difficulty = params.difficulty,
            category = params.category,
            estimatedDuration = params.estimatedDuration,
            scheduledDate = params.scheduledDate,
            exercises = params.exercises,
            color = params.color,
            simulationGroupId = params.simulationGroupId
        )
    }
}
