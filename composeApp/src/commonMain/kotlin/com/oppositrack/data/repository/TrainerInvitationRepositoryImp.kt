package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.InvitationStatus
import com.oppositrack.domain.model.TrainerInvitation
import com.oppositrack.domain.repository.TrainerInvitationRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Implementation of TrainerInvitationRepository using Supabase
 *
 * Manages trainer-to-client invitations with unique codes.
 * Invitations expire after 7 days if not accepted.
 */
class TrainerInvitationRepositoryImp : TrainerInvitationRepository {

    private val supabase = SupabaseClientProvider.client
    private val postgrest = supabase.postgrest

    // =========================================================================
    // CREATE OPERATIONS
    // =========================================================================

    override suspend fun createInvitation(
        trainerId: String,
        clientEmail: String?,
        message: String?
    ): Result<TrainerInvitation> {
        return try {
            // Generate unique invitation code
            val invitationCode = generateUniqueCode()

            // Set expiration to 7 days from now
            val now = Clock.System.now()
            val expiresAt = now + 7.days

            val invitationData = TrainerInvitationData(
                trainerId = trainerId,
                clientEmail = clientEmail?.lowercase()?.trim() ?: "",
                invitationCode = invitationCode,
                status = InvitationStatus.PENDING.name,
                message = message,
                expiresAt = expiresAt.toString(),
                createdAt = now.toString()
            )

            val created = postgrest
                .from("trainer_invitations")
                .insert(invitationData) {
                    select()
                }
                .decodeSingle<TrainerInvitationData>()

            Result.success(created.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al crear invitación: ${e.message}")
        }
    }

    // =========================================================================
    // READ OPERATIONS
    // =========================================================================

    override suspend fun getInvitationById(invitationId: String): Result<TrainerInvitation> {
        return try {
            val invitationData = postgrest
                .from("trainer_invitations")
                .select {
                    filter {
                        eq("id", invitationId)
                    }
                }
                .decodeSingle<TrainerInvitationData>()

            Result.success(invitationData.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al cargar invitación")
        }
    }

    override suspend fun getInvitationByCode(invitationCode: String): Result<TrainerInvitation> {
        return try {
            val invitationData = postgrest
                .from("trainer_invitations")
                .select {
                    filter {
                        eq("invitation_code", invitationCode.uppercase())
                    }
                }
                .decodeSingle<TrainerInvitationData>()

            Result.success(invitationData.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Código de invitación no encontrado")
        }
    }

    override suspend fun getInvitationsByTrainer(
        trainerId: String,
        status: InvitationStatus?
    ): Result<List<TrainerInvitation>> {
        return try {
            val invitationsData = if (status != null) {
                postgrest
                    .from("trainer_invitations")
                    .select {
                        filter {
                            eq("trainer_id", trainerId)
                            eq("status", status.name)
                        }
                        order(column = "created_at", order = Order.DESCENDING)
                    }
                    .decodeList<TrainerInvitationData>()
            } else {
                postgrest
                    .from("trainer_invitations")
                    .select {
                        filter {
                            eq("trainer_id", trainerId)
                        }
                        order(column = "created_at", order = Order.DESCENDING)
                    }
                    .decodeList<TrainerInvitationData>()
            }

            val invitations = invitationsData.map { it.toDomain() }
            Result.success(invitations)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar invitaciones del entrenador")
        }
    }

    override suspend fun getInvitationsByClientEmail(
        clientEmail: String,
        status: InvitationStatus?
    ): Result<List<TrainerInvitation>> {
        return try {
            val normalizedEmail = clientEmail.lowercase().trim()

            val invitationsData = if (status != null) {
                postgrest
                    .from("trainer_invitations")
                    .select {
                        filter {
                            eq("client_email", normalizedEmail)
                            eq("status", status.name)
                        }
                        order(column = "created_at", order = Order.DESCENDING)
                    }
                    .decodeList<TrainerInvitationData>()
            } else {
                postgrest
                    .from("trainer_invitations")
                    .select {
                        filter {
                            eq("client_email", normalizedEmail)
                        }
                        order(column = "created_at", order = Order.DESCENDING)
                    }
                    .decodeList<TrainerInvitationData>()
            }

            val invitations = invitationsData.map { it.toDomain() }
            Result.success(invitations)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar invitaciones del cliente")
        }
    }

    // =========================================================================
    // UPDATE OPERATIONS
    // =========================================================================

    override suspend fun updateInvitationStatus(
        invitationId: String,
        status: InvitationStatus
    ): Result<TrainerInvitation> {
        return try {
            val updates = mapOf("status" to status.name)

            val updated = postgrest
                .from("trainer_invitations")
                .update(updates) {
                    filter {
                        eq("id", invitationId)
                    }
                    select()
                }
                .decodeSingle<TrainerInvitationData>()

            Result.success(updated.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar estado de invitación")
        }
    }

    override suspend fun acceptInvitation(
        invitationId: String,
        clientId: String
    ): Result<TrainerInvitation> {
        return try {
            val now = Clock.System.now()
            val updates = mapOf(
                "status" to InvitationStatus.ACCEPTED.name,
                "client_id" to clientId,
                "accepted_at" to now.toString()
            )

            val updated = postgrest
                .from("trainer_invitations")
                .update(updates) {
                    filter {
                        eq("id", invitationId)
                    }
                    select()
                }
                .decodeSingle<TrainerInvitationData>()

            Result.success(updated.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al aceptar invitación")
        }
    }

    override suspend fun cancelInvitation(invitationId: String): Result<TrainerInvitation> {
        return updateInvitationStatus(invitationId, InvitationStatus.CANCELLED)
    }

    override suspend fun markExpiredInvitations(): Result<Int> {
        return try {
            val now = Clock.System.now()

            // Update all PENDING invitations where expires_at < now
            val updates = mapOf("status" to InvitationStatus.EXPIRED.name)

            // Note: Supabase doesn't return row count directly on update
            // We need to query first, then update
            val expiredInvitations = postgrest
                .from("trainer_invitations")
                .select {
                    filter {
                        eq("status", InvitationStatus.PENDING.name)
                        lt("expires_at", now.toString())
                    }
                }
                .decodeList<TrainerInvitationData>()

            // Update each expired invitation
            var count = 0
            for (invitation in expiredInvitations) {
                invitation.id?.let { invitationId ->
                    try {
                        postgrest
                            .from("trainer_invitations")
                            .update(updates) {
                                filter {
                                    eq("id", invitationId)
                                }
                            }
                        count++
                    } catch (e: Exception) {
                        // Log error but continue with other invitations
                        println("Error marking invitation $invitationId as expired: ${e.message}")
                    }
                }
            }

            Result.success(count)
        } catch (e: Exception) {
            Result.error(e, "Error al marcar invitaciones expiradas")
        }
    }

    // =========================================================================
    // HELPER FUNCTIONS
    // =========================================================================

    /**
     * Generate unique 8-character invitation code
     * Format: AB12CD34 (uppercase letters and numbers)
     *
     * Ensures uniqueness by checking database
     */
    private suspend fun generateUniqueCode(): String {
        var attempts = 0
        val maxAttempts = 10

        while (attempts < maxAttempts) {
            val code = generateRandomCode()

            // Check if code already exists
            val existsResult = try {
                postgrest
                    .from("trainer_invitations")
                    .select {
                        filter {
                            eq("invitation_code", code)
                        }
                    }
                    .decodeList<TrainerInvitationData>()
            } catch (e: Exception) {
                emptyList()
            }

            if (existsResult.isEmpty()) {
                return code
            }

            attempts++
        }

        // Fallback: add timestamp to guarantee uniqueness
        val baseCode = generateRandomCode()
        val timestamp = Clock.System.now().toEpochMilliseconds().toString().takeLast(2)
        return baseCode.take(6) + timestamp
    }

    /**
     * Generate random 8-character code
     * Format: AB12CD34
     */
    private fun generateRandomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // No 0, O, 1, I for clarity
        return buildString {
            repeat(8) {
                append(chars[Random.nextInt(chars.length)])
            }
        }
    }

    // =========================================================================
    // DATA TRANSFER OBJECTS (DTOs)
    // =========================================================================

    /**
     * Supabase DTO for trainer_invitations table
     */
    @Serializable
    private data class TrainerInvitationData(
        val id: String? = null,
        @SerialName("trainer_id")
        val trainerId: String,
        @SerialName("client_email")
        val clientEmail: String? = null,
        @SerialName("invitation_code")
        val invitationCode: String,
        val status: String,
        val message: String? = null,
        @SerialName("expires_at")
        val expiresAt: String,
        @SerialName("created_at")
        val createdAt: String,
        @SerialName("accepted_at")
        val acceptedAt: String? = null,
        @SerialName("client_id")
        val clientId: String? = null
    ) {
        fun toDomain(): TrainerInvitation {
            return TrainerInvitation(
                id = id ?: "",
                trainerId = trainerId,
                clientEmail = clientEmail,
                invitationCode = invitationCode,
                status = InvitationStatus.valueOf(status),
                message = message,
                expiresAt = Instant.parse(expiresAt),
                createdAt = Instant.parse(createdAt),
                acceptedAt = acceptedAt?.let { Instant.parse(it) },
                clientId = clientId
            )
        }
    }
}
