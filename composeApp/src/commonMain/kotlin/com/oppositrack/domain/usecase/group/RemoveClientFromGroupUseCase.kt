package com.oppositrack.domain.usecase.group

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.GroupRepository

/**
 * Use case to remove a client from a trainer group
 *
 * This removes the membership, but does not delete the client.
 */
class RemoveClientFromGroupUseCase(
    private val groupRepository: GroupRepository
) : ParamsUseCase<RemoveClientFromGroupUseCase.Params, Unit>() {

    data class Params(
        val groupId: String,
        val clientId: String
    )

    override suspend fun execute(params: Params): Result<Unit> {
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

        return groupRepository.removeMember(
            groupId = params.groupId,
            clientId = params.clientId
        )
    }
}
