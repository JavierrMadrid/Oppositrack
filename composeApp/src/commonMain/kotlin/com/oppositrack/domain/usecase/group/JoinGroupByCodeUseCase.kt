package com.oppositrack.domain.usecase.group

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.GroupMembership
import com.oppositrack.domain.repository.GroupRepository

/**
 * Use case for a client to join a trainer's group using an invitation code
 * Validates the code, checks max members limit, and prevents duplicates
 */
class JoinGroupByCodeUseCase(
    private val groupRepository: GroupRepository
) : ParamsUseCase<JoinGroupByCodeUseCase.Params, GroupMembership>() {

    data class Params(
        val clientId: String,
        val invitationCode: String
    )

    override suspend fun execute(params: Params): Result<GroupMembership> {
        // Validate invitation code format
        if (params.invitationCode.isBlank() || params.invitationCode.length != 6) {
            return Result.error(
                IllegalArgumentException("Invalid invitation code"),
                "El código de invitación debe tener 6 caracteres"
            )
        }

        return groupRepository.joinGroup(
            clientId = params.clientId,
            invitationCode = params.invitationCode.uppercase()
        )
    }
}
