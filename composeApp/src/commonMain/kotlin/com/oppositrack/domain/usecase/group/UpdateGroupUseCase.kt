package com.oppositrack.domain.usecase.group

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.repository.GroupRepository

/**
 * Use case to update an existing trainer group
 *
 * Validations:
 * - Name must not be blank if provided
 * - Max members must be positive if provided
 */
class UpdateGroupUseCase(
    private val groupRepository: GroupRepository
) : ParamsUseCase<UpdateGroupUseCase.Params, TrainerGroup>() {

    data class Params(
        val groupId: String,
        val name: String? = null,
        val description: String? = null,
        val maxMembers: Int? = null,
        val isActive: Boolean? = null,
        val oppositionTypeId: String? = null,
        val clearOpposition: Boolean = false
    )

    override suspend fun execute(params: Params): Result<TrainerGroup> {
        // Validations
        if (params.name != null && params.name.isBlank()) {
            return Result.error(
                IllegalArgumentException("Name cannot be blank"),
                "El nombre del grupo no puede estar vacío"
            )
        }

        if (params.maxMembers != null && params.maxMembers <= 0) {
            return Result.error(
                IllegalArgumentException("Max members must be positive"),
                "El número máximo de miembros debe ser positivo"
            )
        }

        return groupRepository.updateGroup(
            groupId = params.groupId,
            name = params.name?.trim(),
            description = params.description?.trim(),
            maxMembers = params.maxMembers,
            isActive = params.isActive,
            oppositionTypeId = params.oppositionTypeId,
            clearOpposition = params.clearOpposition
        )
    }
}
