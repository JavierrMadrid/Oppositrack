package com.oppositrack.domain.usecase.trainer

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.TrainerInvitationRepository
import com.oppositrack.domain.repository.UserRepository

/**
 * Use case for client to accept trainer invitation
 *
 * Workflow:
 * 1. Find invitation by code
 * 2. Validate invitation is PENDING and not expired
 * 3. Verify client email matches invitation email
 * 4. Update user.trainerId to link client with trainer
 * 5. Mark invitation as ACCEPTED
 *
 * Validations:
 * - Invitation code must exist
 * - Invitation must be PENDING
 * - Invitation must not be expired
 * - Client email must match invitation email
 */
class AcceptTrainerInvitationUseCase(
    private val invitationRepository: TrainerInvitationRepository,
    private val userRepository: UserRepository
) : ParamsUseCase<AcceptTrainerInvitationUseCase.Params, Unit>() {

    data class Params(
        val clientId: String,
        val invitationCode: String
    )

    override suspend fun execute(params: Params): Result<Unit> {
        // Validate input
        if (params.invitationCode.isBlank()) {
            return Result.error(
                IllegalArgumentException("Invitation code cannot be blank"),
                "El código de invitación no puede estar vacío"
            )
        }

        // Get invitation by code
        val invitationResult = invitationRepository.getInvitationByCode(
            params.invitationCode.uppercase().trim()
        )

        if (invitationResult is Result.Error) {
            return Result.error(
                invitationResult.exception,
                "Código de invitación no encontrado"
            )
        }

        val invitation = (invitationResult as Result.Success).data

        // Validate invitation can be accepted
        if (!invitation.canBeAccepted()) {
            val message = when {
                invitation.isExpired() -> "La invitación ha expirado"
                else -> "La invitación no está disponible"
            }
            return Result.error(
                IllegalStateException("Invitation cannot be accepted"),
                message
            )
        }

        // Get client user to verify email
        val clientResult = userRepository.getUserById(params.clientId)
        if (clientResult is Result.Error) {
            return Result.error(
                clientResult.exception,
                "Error al obtener datos del cliente"
            )
        }

        val client = (clientResult as Result.Success).data

        // Verify email matches
        if (client.email.lowercase() != invitation.clientEmail.lowercase()) {
            return Result.error(
                IllegalArgumentException("Email does not match invitation"),
                "Esta invitación fue enviada a otro email"
            )
        }

        // Check if client already has a trainer
        if (client.trainerId != null) {
            return Result.error(
                IllegalStateException("Client already has a trainer"),
                "Ya tienes un entrenador asignado. Contacta con él para cambiar."
            )
        }

        // Update user.trainerId to link client with trainer
        val updateTrainerResult = userRepository.updateTrainer(
            userId = params.clientId,
            trainerId = invitation.trainerId
        )

        if (updateTrainerResult is Result.Error) {
            return Result.error(
                updateTrainerResult.exception,
                "Error al asignar entrenador"
            )
        }

        // Accept invitation (sets clientId, acceptedAt, and status to ACCEPTED)
        val acceptResult = invitationRepository.acceptInvitation(
            invitationId = invitation.id,
            clientId = params.clientId
        )

        if (acceptResult is Result.Error) {
            // Rollback: remove trainer assignment if invitation acceptance fails
            userRepository.updateTrainer(params.clientId, null)
            return Result.error(
                acceptResult.exception,
                "Error al aceptar invitación"
            )
        }

        return Result.success(Unit, "Invitación aceptada correctamente")
    }
}
