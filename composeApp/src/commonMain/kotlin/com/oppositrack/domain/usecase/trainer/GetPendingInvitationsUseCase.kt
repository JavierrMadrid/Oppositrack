package com.oppositrack.domain.usecase.trainer

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.InvitationStatus
import com.oppositrack.domain.model.TrainerInvitation
import com.oppositrack.domain.repository.TrainerInvitationRepository

/**
 * Use case to get pending invitations for a trainer
 *
 * Returns all invitations with status PENDING
 */
class GetPendingInvitationsUseCase(
    private val invitationRepository: TrainerInvitationRepository
) : ParamsUseCase<String, List<TrainerInvitation>>() {

    override suspend fun execute(params: String): Result<List<TrainerInvitation>> {
        if (params.isBlank()) {
            return Result.error(
                IllegalArgumentException("Trainer ID cannot be blank"),
                "ID del entrenador inválido"
            )
        }

        return invitationRepository.getInvitationsByTrainer(
            trainerId = params,
            status = InvitationStatus.PENDING
        )
    }
}
