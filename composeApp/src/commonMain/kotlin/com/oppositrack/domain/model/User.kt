package com.oppositrack.domain.model

import kotlin.time.Instant
import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/**
 * User entity representing both trainers and clients
 */
@Serializable
data class User(
    val id: String,
    val email: String,
    val name: String,
    val role: UserRole,
    val subscriptionType: SubscriptionType,
    val oppositionId: String? = null,  // Opposition selected by CLIENT (null if not configured)
    val oppositionName: String? = null,  // Name of the opposition (loaded when needed)
    val gender: Gender? = null,  // Gender for physical test criteria (null if not configured)
    val age: Int? = null,          // Age in years for physical test criteria (null if not configured)
    val examDate: LocalDate? = null,  // Fecha de examen/convocatoria (F-01, null si no configurada)
    val trainerId: String? = null,  // Assigned trainer for CLIENT (null if not assigned)
    val profileImageUrl: String? = null,
    val phoneNumber: String? = null,
    // Extended profile fields
    val weight: Float? = null,           // CLIENT only (kg)
    val height: Float? = null,           // CLIENT only (cm)
    val location: String? = null,        // Both roles
    val description: String? = null,     // TRAINER only
    val additionalInfo: String? = null,  // Both roles — free-text additional information
    val socialLinks: List<String> = emptyList(),  // TRAINER only (URLs)
    val createdAt: Instant,
    val updatedAt: Instant,
    val subscriptionExpiresAt: Instant? = null
) {
    val isTrainer: Boolean
        get() = role == UserRole.TRAINER

    val isClient: Boolean
        get() = role == UserRole.CLIENT

    val hasActiveSubscription: Boolean
        get() = subscriptionExpiresAt?.let { it > Clock.System.now() } ?: false

    val canManageGroups: Boolean
        get() = isTrainer && subscriptionType != SubscriptionType.FREE

    val hasOppositionConfigured: Boolean
        get() = oppositionId != null

    val hasTrainerAssigned: Boolean
        get() = trainerId != null
}

@Serializable
enum class UserRole {
    TRAINER,
    CLIENT
}

@Serializable
enum class SubscriptionType {
    FREE,
    TRAINER_BASIC,
    TRAINER_PRO
}

@Serializable
enum class Gender {
    MALE,
    FEMALE
}
