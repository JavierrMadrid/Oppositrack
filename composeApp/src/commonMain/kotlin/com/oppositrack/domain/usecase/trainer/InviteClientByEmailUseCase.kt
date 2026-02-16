package com.oppositrack.domain.usecase.trainer

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.InvitationStatus
import com.oppositrack.domain.model.TrainerInvitation
import com.oppositrack.domain.repository.TrainerInvitationRepository
import com.oppositrack.domain.repository.UserRepository

/**
 * Use case to invite a client by email
 *
 * Workflow:
 * 1. Validate email format
 * 2. Check if email already has a pending invitation from this trainer
 * 3. Check if user with this email is already a client of this trainer
 * 4. Create invitation (repository generates unique code and sets expiration)
 * 5. TODO: Send email notification (future - Supabase Edge Functions)
 *
 * Validations:
 * - Email must be valid format
 * - Email must not have pending invitation
 * - Email must not be trainer's own email
 */
class InviteClientByEmailUseCase(
    private val invitationRepository: TrainerInvitationRepository,
    private val userRepository: UserRepository
) : ParamsUseCase<InviteClientByEmailUseCase.Params, TrainerInvitation>() {

    data class Params(
        val trainerId: String,
        val clientEmail: String,
        val message: String? = null
    )

    override suspend fun execute(params: Params): Result<TrainerInvitation> {
        // Validate email format
        val emailRegex = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\$".toRegex()
        if (!emailRegex.matches(params.clientEmail)) {
            return Result.error(
                IllegalArgumentException("Invalid email format"),
                "El formato del email no es válido"
            )
        }

        val normalizedEmail = params.clientEmail.lowercase().trim()

        // Check if trainer is trying to invite themselves
        val trainerResult = userRepository.getUserById(params.trainerId)
        if (trainerResult is Result.Success) {
            val trainer = trainerResult.data
            if (trainer.email.lowercase() == normalizedEmail) {
                return Result.error(
                    IllegalArgumentException("Cannot invite yourself"),
                    "No puedes invitarte a ti mismo"
                )
            }
        }

        // Check if email already has pending invitation from this trainer
        val existingInvitationsResult = invitationRepository.getInvitationsByTrainer(
            trainerId = params.trainerId,
            status = InvitationStatus.PENDING
        )

        if (existingInvitationsResult is Result.Success) {
            val hasPendingInvitation = existingInvitationsResult.data.any {
                it.clientEmail.lowercase() == normalizedEmail
            }

            if (hasPendingInvitation) {
                return Result.error(
                    IllegalStateException("Invitation already exists"),
                    "Ya existe una invitación pendiente para este email"
                )
            }
        }

        // TODO: Check if user with this email is already a client of this trainer
        // This would require querying users by email and checking trainerId
        // For MVP, we skip this check and handle it on invitation acceptance

        // Create invitation
        return invitationRepository.createInvitation(
            trainerId = params.trainerId,
            clientEmail = normalizedEmail,
            message = params.message
        )

        // TODO: Send email notification
        // This will be implemented in future using Supabase Edge Functions
        // For MVP, clients will need to enter the invitation code manually
    }
}
