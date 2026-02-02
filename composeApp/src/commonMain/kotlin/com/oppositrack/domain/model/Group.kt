package com.oppositrack.domain.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/**
 * Represents a training group managed by a trainer
 */
@Serializable
data class TrainerGroup(
    val id: String,
    val trainerId: String,
    val name: String,
    val description: String? = null,
    val invitationCode: String,  // Unique code for clients to join
    val maxMembers: Int? = null,
    val oppositionTypeId: String? = null,  // Optional: group focused on specific opposition
    val isActive: Boolean = true,
    val createdAt: Instant,
    val updatedAt: Instant
) {
    fun canAcceptMoreMembers(currentMemberCount: Int): Boolean {
        return maxMembers?.let { currentMemberCount < it } ?: true
    }
}

/**
 * Represents a client's membership in a training group
 */
@Serializable
data class GroupMembership(
    val id: String,
    val groupId: String,
    val clientId: String,
    val role: GroupRole = GroupRole.MEMBER,
    val joinedAt: Instant,
    val status: MembershipStatus = MembershipStatus.ACTIVE
)

@Serializable
enum class GroupRole {
    MEMBER,
    CO_TRAINER  // Future feature: allow assistants
}

@Serializable
enum class MembershipStatus {
    ACTIVE,
    INACTIVE,
    REMOVED
}

/**
 * Notification for important events
 */
@Serializable
data class Notification(
    val id: String,
    val userId: String,
    val type: NotificationType,
    val title: String,
    val message: String,
    val read: Boolean = false,
    val relatedEntityId: String? = null,  // ID of training, group, etc.
    val createdAt: Instant
)

@Serializable
enum class NotificationType {
    TRAINING_ASSIGNED,
    TRAINING_REMINDER,
    COMMENT_ADDED,
    GROUP_INVITATION,
    PROGRESS_MILESTONE,
    SUBSCRIPTION_EXPIRING,
    GENERAL
}
