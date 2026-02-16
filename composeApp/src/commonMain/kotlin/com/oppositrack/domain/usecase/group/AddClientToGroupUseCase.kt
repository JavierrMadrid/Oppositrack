package com.oppositrack.domain.usecase.group

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.GroupMembership
import com.oppositrack.domain.repository.GroupRepository

/**
 * Use case to add a client to a trainer group
 *
 * Validations:
 * - Group must exist
 * - Client must exist
 * - Client cannot already be a member of the group
 * - Group must not be at max capacity (if maxMembers is set)
 *
 * Note: This is a trainer action. For clients joining with invitation code, use JoinGroupByCodeUseCase
 */
class AddClientToGroupUseCase(
    private val groupRepository: GroupRepository
) : ParamsUseCase<AddClientToGroupUseCase.Params, GroupMembership>() {

    data class Params(
        val groupId: String,
        val clientId: String
    )

    override suspend fun execute(params: Params): Result<GroupMembership> {
        // Validations
        if (params.groupId.isBlank()) {
            return Result.error(
                IllegalArgumentException("Group ID cannot be blank"),
                "ID del grupo inválido"
            )
        }

        if (params.clientId.isBlank()) {
            return Result.error(
                IllegalArgumentException("Client ID cannot be blank"),
                "ID del cliente inválido"
            )
        }

        // Get group to check capacity
        val groupResult = groupRepository.getGroupById(params.groupId)
        if (groupResult is Result.Error) {
            return Result.error(groupResult.exception, groupResult.message)
        }

        val group = (groupResult as Result.Success).data

        // Check if group is at capacity
        val membersResult = groupRepository.getGroupMembers(params.groupId)
        if (membersResult is Result.Success) {
            val currentMemberCount = membersResult.data.size

            // Check if client is already a member
            if (membersResult.data.any { it.id == params.clientId }) {
                return Result.error(
                    IllegalStateException("Client is already a member"),
                    "El cliente ya es miembro de este grupo"
                )
            }

            // Check capacity
            if (!group.canAcceptMoreMembers(currentMemberCount)) {
                return Result.error(
                    IllegalStateException("Group is at max capacity"),
                    "El grupo ha alcanzado el número máximo de miembros"
                )
            }
        }

        // Add client to group
        return groupRepository.addMemberToGroup(
            groupId = params.groupId,
            clientId = params.clientId
        )
    }
}
