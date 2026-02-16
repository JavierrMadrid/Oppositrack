package com.oppositrack.domain.usecase.template

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TemplateAssignment
import com.oppositrack.domain.repository.TrainingTemplateRepository
import kotlin.time.Instant

/**
 * Use case to assign a template to clients or groups
 */
class AssignTemplateUseCase(
    private val templateRepository: TrainingTemplateRepository
) : ParamsUseCase<AssignTemplateUseCase.Params, List<TemplateAssignment>>() {

    data class Params(
        val templateId: String,
        val trainerId: String,
        val clientIds: List<String>? = null,
        val groupIds: List<String>? = null,
        val scheduledDate: Instant,
        val notes: String? = null
    )

    override suspend fun execute(params: Params): Result<List<TemplateAssignment>> {
        // Validate that at least one target is provided
        if (params.clientIds.isNullOrEmpty() && params.groupIds.isNullOrEmpty()) {
            return Result.error(
                IllegalArgumentException("Sin destinatarios"),
                "Debes seleccionar al menos un cliente o grupo"
            )
        }

        return templateRepository.assignTemplate(
            templateId = params.templateId,
            trainerId = params.trainerId,
            clientIds = params.clientIds,
            groupIds = params.groupIds,
            scheduledDate = params.scheduledDate,
            notes = params.notes
        )
    }
}
