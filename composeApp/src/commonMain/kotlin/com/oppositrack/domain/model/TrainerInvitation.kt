package com.oppositrack.domain.model

import kotlin.time.Instant
import kotlinx.serialization.Serializable

/**
 * Represents an invitation from a trainer to a client.
 *
 * Invitations are generic (shareable): any client can accept a PENDING code
 * by entering it in the "Mi Entrenador" section. Each code is one-time use
 * and expires after 7 days.
 */
@Serializable
data class TrainerInvitation(
    val id: String,
    val trainerId: String,
    val clientEmail: String? = null,  // null for generic (shareable) invitations
    val invitationCode: String,      // Unique 8-character code (e.g., "AB12CD34")
    val status: InvitationStatus,
    val message: String? = null,      // Optional personalized message from trainer
    val expiresAt: Instant,           // Invitation expires after 7 days
    val createdAt: Instant,
    val acceptedAt: Instant? = null,
    val clientId: String? = null      // Set when invitation is accepted
) {
    /**
     * Check if invitation has expired
     */
    fun isExpired(): Boolean {
        return kotlin.time.Clock.System.now() > expiresAt
    }

    /**
     * Check if invitation is still pending and valid
     */
    fun isPendingAndValid(): Boolean {
        return status == InvitationStatus.PENDING && !isExpired()
    }

    /**
     * Check if invitation can be accepted
     */
    fun canBeAccepted(): Boolean {
        return isPendingAndValid()
    }
}

/**
 * Status of a trainer invitation
 */
@Serializable
enum class InvitationStatus {
    /**
     * Invitation sent, waiting for client response
     */
    PENDING,

    /**
     * Client accepted the invitation, trainer-client relationship created
     */
    ACCEPTED,

    /**
     * Invitation expired (7 days passed without acceptance)
     */
    EXPIRED,

    /**
     * Trainer cancelled the invitation before it was accepted
     */
    CANCELLED
}
