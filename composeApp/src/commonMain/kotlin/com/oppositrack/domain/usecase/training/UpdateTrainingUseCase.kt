package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingExercise
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.repository.TrainingRepository
import kotlin.time.Instant

/**
 * Use case to update training information
 * Allows trainers to modify training details, exercises, and status
 */
class UpdateTrainingUseCase(
    private val trainingRepository: TrainingRepository
) : ParamsUseCase<UpdateTrainingUseCase.Params, Training>() {

    data class Params(
        val trainingId: String,
        val title: String? = null,
        val description: String? = null,
        val scheduledDate: Instant? = null,
        val status: TrainingStatus? = null,
        val exercises: List<TrainingExercise>? = null,
        val difficulty: TemplateDifficulty? = null,
        val category: TemplateCategory? = null,
        val estimatedDuration: Int? = null,
        val color: String? = null
    )

    override suspend fun execute(params: Params): Result<Training> {
        // Validate at least one field is being updated
        if (params.title == null &&
            params.description == null &&
            params.scheduledDate == null &&
            params.status == null &&
            params.exercises == null &&
            params.difficulty == null &&
            params.category == null &&
            params.estimatedDuration == null &&
            params.color == null) {
            return Result.error(
                IllegalArgumentException("No fields to update"),
                "Debe especificar al menos un campo para actualizar"
            )
        }

        return trainingRepository.updateTraining(
            trainingId = params.trainingId,
            title = params.title,
            description = params.description,
            scheduledDate = params.scheduledDate,
            status = params.status,
            exercises = params.exercises,
            difficulty = params.difficulty,
            category = params.category,
            estimatedDuration = params.estimatedDuration,
            color = params.color
        )
    }
}
