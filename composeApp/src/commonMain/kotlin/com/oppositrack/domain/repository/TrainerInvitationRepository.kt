package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.InvitationStatus
import com.oppositrack.domain.model.TrainerInvitation

/**
 * Repository for trainer invitation operations
 *
 * Handles invitation lifecycle:
 * 1. Trainer creates invitation → status PENDING
 * 2. Client accepts invitation → status ACCEPTED, user.trainerId updated
 * 3. System marks expired invitations → status EXPIRED (automated job)
 * 4. Trainer cancels invitation → status CANCELLED
 */
interface TrainerInvitationRepository {

    /**
     * Create a new invitation from trainer to client
     *
     * Generates unique invitation code and sets expiration (7 days from now)
     *
     * @param trainerId ID of the trainer sending the invitation
     * @param clientEmail Email of the client to invite
     * @param message Optional personalized message
     * @return Result with created invitation or error
     */
    suspend fun createInvitation(
        trainerId: String,
        clientEmail: String? = null,
        message: String? = null
    ): Result<TrainerInvitation>

    /**
     * Get invitation by ID
     *
     * @param invitationId Invitation ID
     * @return Result with invitation or error
     */
    suspend fun getInvitationById(invitationId: String): Result<TrainerInvitation>

    /**
     * Get invitation by unique code
     *
     * Used when client wants to accept invitation
     *
     * @param invitationCode Unique 8-character code
     * @return Result with invitation or error
     */
    suspend fun getInvitationByCode(invitationCode: String): Result<TrainerInvitation>

    /**
     * Get all invitations sent by a trainer
     *
     * @param trainerId Trainer ID
     * @param status Optional filter by status (null = all statuses)
     * @return Result with list of invitations or error
     */
    suspend fun getInvitationsByTrainer(
        trainerId: String,
        status: InvitationStatus? = null
    ): Result<List<TrainerInvitation>>

    /**
     * Get invitations for a specific client email
     *
     * Used to check if client has pending invitations
     *
     * @param clientEmail Client email
     * @param status Optional filter by status
     * @return Result with list of invitations or error
     */
    suspend fun getInvitationsByClientEmail(
        clientEmail: String,
        status: InvitationStatus? = null
    ): Result<List<TrainerInvitation>>

    /**
     * Update invitation status
     *
     * @param invitationId Invitation ID
     * @param status New status
     * @return Result with updated invitation or error
     */
    suspend fun updateInvitationStatus(
        invitationId: String,
        status: InvitationStatus
    ): Result<TrainerInvitation>

    /**
     * Accept invitation (client side)
     *
     * Updates status to ACCEPTED and sets clientId and acceptedAt
     *
     * @param invitationId Invitation ID
     * @param clientId ID of client accepting invitation
     * @return Result with updated invitation or error
     */
    suspend fun acceptInvitation(
        invitationId: String,
        clientId: String
    ): Result<TrainerInvitation>

    /**
     * Cancel invitation (trainer side)
     *
     * Updates status to CANCELLED
     *
     * @param invitationId Invitation ID
     * @return Result with updated invitation or error
     */
    suspend fun cancelInvitation(invitationId: String): Result<TrainerInvitation>

    /**
     * Mark expired invitations
     *
     * Background job that updates PENDING invitations past expiration date
     * Status: PENDING → EXPIRED
     *
     * @return Result with number of invitations marked as expired
     */
    suspend fun markExpiredInvitations(): Result<Int>
}
