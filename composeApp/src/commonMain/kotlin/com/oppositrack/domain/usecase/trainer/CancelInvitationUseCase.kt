package com.oppositrack.domain.usecase.trainer

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.InvitationStatus
import com.oppositrack.domain.repository.TrainerInvitationRepository

/**
 * Use case for trainer to cancel a pending invitation
 *
 * Cancels an invitation by changing its status to CANCELLED.
 * This is a trainer-only action.
 *
 * Validations:
 * - Invitation ID cannot be blank
 * - Repository handles invitation existence check
 */
class CancelInvitationUseCase(
    private val invitationRepository: TrainerInvitationRepository
) : ParamsUseCase<String, Unit>() {

    override suspend fun execute(params: String): Result<Unit> {
        // Validate input
        if (params.isBlank()) {
            return Result.error(
                IllegalArgumentException("Invitation ID cannot be blank"),
                "ID de invitación inválido"
            )
        }

        // Cancel invitation by updating status
        val result = invitationRepository.updateInvitationStatus(
            invitationId = params,
            status = InvitationStatus.CANCELLED
        )

        return if (result is Result.Success) {
            Result.success(Unit, "Invitación cancelada correctamente")
        } else {
            Result.error(
                (result as Result.Error).exception,
                "Error al cancelar invitación"
            )
        }
    }
}
