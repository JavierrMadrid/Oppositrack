package com.oppositrack.domain.usecase.template

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.repository.TrainingTemplateRepository
import kotlin.time.Instant

/**
 * Use case to create a training from a template
 */
class CreateTrainingFromTemplateUseCase(
    private val templateRepository: TrainingTemplateRepository
) : ParamsUseCase<CreateTrainingFromTemplateUseCase.Params, Training>() {

    data class Params(
        val templateId: String,
        val clientId: String,
        val scheduledDate: Instant,
        val notes: String? = null
    )

    override suspend fun execute(params: Params): Result<Training> {
        return templateRepository.createTrainingFromTemplate(
            templateId = params.templateId,
            clientId = params.clientId,
            scheduledDate = params.scheduledDate,
            notes = params.notes
        )
    }
}
