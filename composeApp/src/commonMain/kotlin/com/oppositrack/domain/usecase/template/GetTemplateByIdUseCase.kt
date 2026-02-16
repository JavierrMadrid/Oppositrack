package com.oppositrack.domain.usecase.template

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TrainingTemplate
import com.oppositrack.domain.repository.TrainingTemplateRepository

/**
 * Use case to get a template by ID
 */
class GetTemplateByIdUseCase(
    private val templateRepository: TrainingTemplateRepository
) : ParamsUseCase<String, TrainingTemplate>() {

    override suspend fun execute(params: String): Result<TrainingTemplate> {
        return templateRepository.getTemplateById(params)
    }
}
