package com.oppositrack.domain.usecase.group

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.repository.GroupRepository

/**
 * Use case to create a new trainer group
 *
 * Validations:
 * - Name must not be blank
 * - Max members must be positive if specified
 */
class CreateGroupUseCase(
    private val groupRepository: GroupRepository
) : ParamsUseCase<CreateGroupUseCase.Params, TrainerGroup>() {

    data class Params(
        val trainerId: String,
        val name: String,
        val description: String? = null,
        val maxMembers: Int? = null,
        val oppositionTypeId: String? = null
    )

    override suspend fun execute(params: Params): Result<TrainerGroup> {
        // Validations
        if (params.name.isBlank()) {
            return Result.error(
                IllegalArgumentException("Name cannot be blank"),
                "El nombre del grupo es obligatorio"
            )
        }

        if (params.maxMembers != null && params.maxMembers <= 0) {
            return Result.error(
                IllegalArgumentException("Max members must be positive"),
                "El número máximo de miembros debe ser positivo"
            )
        }

        return groupRepository.createGroup(
            trainerId = params.trainerId,
            name = params.name.trim(),
            description = params.description?.trim(),
            maxMembers = params.maxMembers,
            oppositionTypeId = params.oppositionTypeId
        )
    }
}
