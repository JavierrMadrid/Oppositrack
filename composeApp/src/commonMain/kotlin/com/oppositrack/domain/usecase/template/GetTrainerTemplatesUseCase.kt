package com.oppositrack.domain.usecase.template

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TrainingTemplate
import com.oppositrack.domain.repository.TrainingTemplateRepository

/**
 * Use case to get all templates for a trainer
 */
class GetTrainerTemplatesUseCase(
    private val templateRepository: TrainingTemplateRepository
) : ParamsUseCase<String, List<TrainingTemplate>>() {

    override suspend fun execute(params: String): Result<List<TrainingTemplate>> {
        return templateRepository.getTemplatesForTrainer(params)
    }
}
