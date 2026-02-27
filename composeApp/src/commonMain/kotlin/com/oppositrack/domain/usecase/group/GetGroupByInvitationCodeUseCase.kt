package com.oppositrack.domain.usecase.group

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.repository.GroupRepository

/**
 * Use case to retrieve a group by its 6-character invitation code.
 * Used to preview a group before joining it.
 */
class GetGroupByInvitationCodeUseCase(
    private val groupRepository: GroupRepository
) : ParamsUseCase<GetGroupByInvitationCodeUseCase.Params, TrainerGroup>() {

    data class Params(val invitationCode: String)

    override suspend fun execute(params: Params): Result<TrainerGroup> {
        if (params.invitationCode.isBlank() || params.invitationCode.length != 6) {
            return Result.error(
                IllegalArgumentException("Invalid invitation code"),
                "El código de invitación debe tener 6 caracteres"
            )
        }
        return groupRepository.getGroupByInvitationCode(params.invitationCode.uppercase())
    }
}
