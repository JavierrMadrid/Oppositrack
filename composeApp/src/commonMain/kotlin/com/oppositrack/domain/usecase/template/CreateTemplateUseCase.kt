package com.oppositrack.domain.usecase.template

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.TemplateExercise
import com.oppositrack.domain.model.TrainingTemplate
import com.oppositrack.domain.repository.TrainingTemplateRepository

/**
 * Use case to create a new training template
 */
class CreateTemplateUseCase(
    private val templateRepository: TrainingTemplateRepository
) : ParamsUseCase<CreateTemplateUseCase.Params, TrainingTemplate>() {

    data class Params(
        val trainerId: String,
        val name: String,
        val description: String,
        val category: TemplateCategory,
        val difficulty: TemplateDifficulty,
        val estimatedDuration: Int,
        val exercises: List<TemplateExercise> = emptyList(),
        val tags: List<String> = emptyList()
    )

    override suspend fun execute(params: Params): Result<TrainingTemplate> {
        // Validate
        if (params.name.isBlank()) {
            return Result.error(
                IllegalArgumentException("Nombre vacío"),
                "La plantilla debe tener un nombre"
            )
        }

        if (params.estimatedDuration <= 0) {
            return Result.error(
                IllegalArgumentException("Duración inválida"),
                "La duración debe ser mayor a 0 minutos"
            )
        }

        return templateRepository.createTemplate(
            trainerId = params.trainerId,
            name = params.name,
            description = params.description,
            category = params.category,
            difficulty = params.difficulty,
            estimatedDuration = params.estimatedDuration,
            exercises = params.exercises,
            tags = params.tags
        )
    }
}
