package com.oppositrack.domain.usecase.template

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.TemplateExercise
import com.oppositrack.domain.model.TrainingTemplate
import com.oppositrack.domain.repository.TrainingTemplateRepository

/**
 * Use case to update a training template
 */
class UpdateTemplateUseCase(
    private val templateRepository: TrainingTemplateRepository
) : ParamsUseCase<UpdateTemplateUseCase.Params, TrainingTemplate>() {

    data class Params(
        val templateId: String,
        val name: String? = null,
        val description: String? = null,
        val category: TemplateCategory? = null,
        val difficulty: TemplateDifficulty? = null,
        val estimatedDuration: Int? = null,
        val exercises: List<TemplateExercise>? = null,
        val tags: List<String>? = null
    )

    override suspend fun execute(params: Params): Result<TrainingTemplate> {
        // Validate name if provided
        if (params.name != null && params.name.isBlank()) {
            return Result.error(
                IllegalArgumentException("Nombre vacío"),
                "El nombre no puede estar vacío"
            )
        }

        // Validate duration if provided
        if (params.estimatedDuration != null && params.estimatedDuration <= 0) {
            return Result.error(
                IllegalArgumentException("Duración inválida"),
                "La duración debe ser mayor a 0 minutos"
            )
        }

        return templateRepository.updateTemplate(
            templateId = params.templateId,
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
