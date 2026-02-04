package com.oppositrack.domain.usecase.group

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.repository.GroupRepository

/**
 * Use case to get all groups for a user
 * Returns groups the client is a member of, or groups created by the trainer
 */
class GetMyGroupsUseCase(
    private val groupRepository: GroupRepository
) : ParamsUseCase<GetMyGroupsUseCase.Params, List<TrainerGroup>>() {

    data class Params(
        val userId: String,
        val isTrainer: Boolean
    )

    override suspend fun execute(params: Params): Result<List<TrainerGroup>> {
        return if (params.isTrainer) {
            groupRepository.getGroupsForTrainer(params.userId)
        } else {
            groupRepository.getGroupsForClient(params.userId)
        }
    }
}
