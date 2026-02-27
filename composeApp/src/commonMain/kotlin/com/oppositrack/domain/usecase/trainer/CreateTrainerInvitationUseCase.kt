package com.oppositrack.domain.usecase.trainer

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TrainerInvitation
import com.oppositrack.domain.repository.TrainerInvitationRepository

/**
 * Use case for a trainer to generate a shareable, one-time invitation code.
 *
 * Creates a generic invitation (no email required) that can be shared via any
 * channel (WhatsApp, email, Telegram, etc.). The generated code expires after
 * 7 days and can only be used once.
 *
 * @param params Trainer user ID
 * @return The created [TrainerInvitation] containing the shareable code
 */
class CreateTrainerInvitationUseCase(
    private val invitationRepository: TrainerInvitationRepository
) : ParamsUseCase<String, TrainerInvitation>() {

    override suspend fun execute(params: String): Result<TrainerInvitation> {
        if (params.isBlank()) {
            return Result.error(
                IllegalArgumentException("Trainer ID cannot be blank"),
                "ID de entrenador inválido"
            )
        }
        return invitationRepository.createInvitation(trainerId = params, clientEmail = null)
    }
}
