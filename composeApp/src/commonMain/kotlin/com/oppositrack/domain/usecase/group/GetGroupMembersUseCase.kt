package com.oppositrack.domain.usecase.group

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.User
import com.oppositrack.domain.repository.GroupRepository

/**
 * Use case to get all members of a specific group
 *
 * Returns list of User objects (clients) that are members of the group
 */
class GetGroupMembersUseCase(
    private val groupRepository: GroupRepository
) : ParamsUseCase<String, List<User>>() {

    override suspend fun execute(params: String): Result<List<User>> {
        if (params.isBlank()) {
            return Result.error(
                IllegalArgumentException("Group ID cannot be blank"),
                "ID del grupo inválido"
            )
        }

        return groupRepository.getGroupMembers(groupId = params)
    }
}
