package com.oppositrack.domain.usecase.group

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.repository.GroupRepository

/**
 * Use case to get a specific group by its ID
 *
 * Returns TrainerGroup object with complete group information
 */
class GetGroupByIdUseCase(
    private val groupRepository: GroupRepository
) : ParamsUseCase<String, TrainerGroup>() {

    override suspend fun execute(params: String): Result<TrainerGroup> {
        if (params.isBlank()) {
            return Result.error(
                IllegalArgumentException("Group ID cannot be blank"),
                "ID del grupo inválido"
            )
        }

        return groupRepository.getGroupById(groupId = params)
    }
}
