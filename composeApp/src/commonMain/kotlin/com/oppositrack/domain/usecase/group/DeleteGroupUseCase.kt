package com.oppositrack.domain.usecase.group

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.GroupRepository

/**
 * Use case to delete a trainer group
 *
 * When a group is deleted:
 * - All group memberships are automatically deleted (CASCADE in DB)
 * - Trainings associated with the group have group_id set to null
 * - Clients are not deleted, only their group membership
 *
 * Note: This is a soft delete in some implementations, setting isActive = false
 */
class DeleteGroupUseCase(
    private val groupRepository: GroupRepository
) : ParamsUseCase<String, Unit>() {

    override suspend fun execute(params: String): Result<Unit> {
        if (params.isBlank()) {
            return Result.error(
                IllegalArgumentException("Group ID cannot be blank"),
                "ID del grupo inválido"
            )
        }

        return groupRepository.deleteGroup(groupId = params)
    }
}
