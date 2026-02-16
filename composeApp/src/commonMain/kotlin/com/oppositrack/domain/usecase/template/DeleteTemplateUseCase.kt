package com.oppositrack.domain.usecase.template

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.TrainingTemplateRepository

/**
 * Use case to delete a training template
 */
class DeleteTemplateUseCase(
    private val templateRepository: TrainingTemplateRepository
) : ParamsUseCase<String, Unit>() {

    override suspend fun execute(params: String): Result<Unit> {
        return templateRepository.deleteTemplate(params)
    }
}
