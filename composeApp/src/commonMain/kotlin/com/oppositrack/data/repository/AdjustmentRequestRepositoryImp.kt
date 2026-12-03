package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.AdjustmentReason
import com.oppositrack.domain.model.AdjustmentRequest
import com.oppositrack.domain.model.AdjustmentStatus
import com.oppositrack.domain.repository.AdjustmentRequestRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Implementación Supabase (PostgREST) de las solicitudes de ajuste (P-07).
 *
 * Tabla: public.adjustment_requests
 *   id, client_id, trainer_id, training_id, reason, message, status,
 *   resolution_note, created_at, updated_at, resolved_at
 *
 * RLS es la autorización real:
 *   - SELECT: el cliente propietario o el entrenador destinatario.
 *   - INSERT: el propio cliente hacia su entrenador personal o de grupo.
 *   - UPDATE: el entrenador resuelve/descarta; el cliente cancela su PENDING.
 *
 * Los listados resuelven [AdjustmentRequest.clientName] con una única consulta
 * batch a profiles (sin N+1). Si esa consulta falla, la lista sigue siendo
 * válida y el nombre queda null.
 */
class AdjustmentRequestRepositoryImp : AdjustmentRequestRepository {

    private val postgrest = SupabaseClientProvider.client.postgrest

    override suspend fun create(
        clientId: String,
        trainerId: String,
        trainingId: String?,
        reason: AdjustmentReason,
        message: String?
    ): Result<AdjustmentRequest> {
        return try {
            val row = postgrest
                .from(TABLE)
                .insert(
                    AdjustmentRequestInsertDto(
                        clientId = clientId,
                        trainerId = trainerId,
                        trainingId = trainingId,
                        reason = reason.name,
                        message = message
                    )
                ) {
                    select()
                }
                .decodeSingle<AdjustmentRequestDto>()

            val clientName = fetchClientNames(listOf(clientId))[clientId]
            Result.success(row.toDomain(clientName))
        } catch (e: Exception) {
            Result.error(e, "Error al crear la solicitud de ajuste")
        }
    }

    override suspend fun getPendingForTrainer(trainerId: String): Result<List<AdjustmentRequest>> {
        return try {
            val rows = postgrest
                .from(TABLE)
                .select {
                    filter {
                        eq("trainer_id", trainerId)
                        eq("status", AdjustmentStatus.PENDING.name)
                    }
                    order(column = "created_at", order = Order.DESCENDING)
                }
                .decodeList<AdjustmentRequestDto>()

            val names = fetchClientNames(rows.map { it.clientId }.distinct())
            Result.success(rows.map { it.toDomain(names[it.clientId]) })
        } catch (e: Exception) {
            Result.error(e, "Error al cargar las solicitudes de ajuste")
        }
    }

    override suspend fun getForClient(
        clientId: String,
        limit: Int
    ): Result<List<AdjustmentRequest>> {
        return try {
            val safeLimit = limit.coerceIn(1, 50)
            val rows = postgrest
                .from(TABLE)
                .select {
                    filter { eq("client_id", clientId) }
                    order(column = "created_at", order = Order.DESCENDING)
                    limit(safeLimit.toLong())
                }
                .decodeList<AdjustmentRequestDto>()

            val names = fetchClientNames(rows.map { it.clientId }.distinct())
            Result.success(rows.map { it.toDomain(names[it.clientId]) })
        } catch (e: Exception) {
            Result.error(e, "Error al cargar tus solicitudes de ajuste")
        }
    }

    override suspend fun resolve(
        requestId: String,
        status: AdjustmentStatus,
        resolutionNote: String?
    ): Result<AdjustmentRequest> {
        if (status != AdjustmentStatus.RESOLVED && status != AdjustmentStatus.DISMISSED) {
            return Result.error(
                IllegalArgumentException("Estado no válido para resolver: $status"),
                "Solo se puede resolver o descartar una solicitud"
            )
        }

        return try {
            val now = Clock.System.now().toString()
            val row = postgrest
                .from(TABLE)
                .update(
                    AdjustmentRequestResolutionDto(
                        status = status.name,
                        resolutionNote = resolutionNote,
                        resolvedAt = now,
                        updatedAt = now
                    )
                ) {
                    filter { eq("id", requestId) }
                    select()
                }
                .decodeSingle<AdjustmentRequestDto>()

            val clientName = fetchClientNames(listOf(row.clientId))[row.clientId]
            Result.success(row.toDomain(clientName))
        } catch (e: Exception) {
            Result.error(e, "Error al responder la solicitud de ajuste")
        }
    }

    override suspend fun cancel(requestId: String, clientId: String): Result<AdjustmentRequest> {
        return try {
            val now = Clock.System.now().toString()
            val row = postgrest
                .from(TABLE)
                .update(
                    AdjustmentRequestResolutionDto(
                        status = AdjustmentStatus.CANCELLED.name,
                        resolutionNote = null,
                        resolvedAt = now,
                        updatedAt = now
                    )
                ) {
                    filter {
                        eq("id", requestId)
                        eq("client_id", clientId)
                        eq("status", AdjustmentStatus.PENDING.name)
                    }
                    select()
                }
                .decodeSingle<AdjustmentRequestDto>()

            val clientName = fetchClientNames(listOf(row.clientId))[row.clientId]
            Result.success(row.toDomain(clientName))
        } catch (e: Exception) {
            Result.error(e, "Error al cancelar la solicitud de ajuste")
        }
    }

    /**
     * Nombres de cliente en una sola consulta. Un fallo no invalida la lista:
     * el nombre queda null y la UI puede mostrar un genérico.
     */
    private suspend fun fetchClientNames(clientIds: List<String>): Map<String, String> {
        if (clientIds.isEmpty()) return emptyMap()
        return try {
            postgrest
                .from("profiles")
                .select(columns = Columns.list("id", "name")) {
                    filter { isIn("id", clientIds) }
                }
                .decodeList<ProfileNameDto>()
                .mapNotNull { dto -> dto.name?.let { dto.id to it } }
                .toMap()
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private companion object {
        const val TABLE = "adjustment_requests"
    }

    // =========================================================================
    // DTOs (solo capa de datos)
    // =========================================================================

    @Serializable
    private data class AdjustmentRequestInsertDto(
        @SerialName("client_id") val clientId: String,
        @SerialName("trainer_id") val trainerId: String,
        @SerialName("training_id") val trainingId: String? = null,
        @SerialName("reason") val reason: String,
        @SerialName("message") val message: String? = null
    )

    @Serializable
    private data class AdjustmentRequestResolutionDto(
        @SerialName("status") val status: String,
        // Sin valor por defecto: así un update envía null explícito y limpia
        // la nota cuando hace falta.
        @SerialName("resolution_note") val resolutionNote: String?,
        @SerialName("resolved_at") val resolvedAt: String,
        @SerialName("updated_at") val updatedAt: String
    )

    @Serializable
    private data class AdjustmentRequestDto(
        @SerialName("id") val id: String,
        @SerialName("client_id") val clientId: String,
        @SerialName("trainer_id") val trainerId: String,
        @SerialName("training_id") val trainingId: String? = null,
        @SerialName("reason") val reason: String,
        @SerialName("message") val message: String? = null,
        @SerialName("status") val status: String,
        @SerialName("resolution_note") val resolutionNote: String? = null,
        @SerialName("created_at") val createdAt: String,
        @SerialName("resolved_at") val resolvedAt: String? = null
    ) {
        fun toDomain(clientName: String?): AdjustmentRequest = AdjustmentRequest(
            id = id,
            clientId = clientId,
            trainerId = trainerId,
            trainingId = trainingId,
            clientName = clientName,
            reason = AdjustmentReason.fromRaw(reason)
                ?: error("Motivo de ajuste desconocido: $reason"),
            message = message,
            status = AdjustmentStatus.fromRaw(status)
                ?: error("Estado de ajuste desconocido: $status"),
            resolutionNote = resolutionNote,
            createdAt = Instant.parse(createdAt),
            resolvedAt = resolvedAt?.let { Instant.parse(it) }
        )
    }

    @Serializable
    private data class ProfileNameDto(
        @SerialName("id") val id: String,
        @SerialName("name") val name: String? = null
    )
}
