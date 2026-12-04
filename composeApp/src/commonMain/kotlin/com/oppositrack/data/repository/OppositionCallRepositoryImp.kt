package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.OppositionCall
import com.oppositrack.domain.repository.OppositionCallRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/**
 * Implementación Supabase (Postgrest) del calendario de convocatorias (F-05).
 *
 * Tabla: public.opposition_calls
 *   id, opposition_id, title, call_date, registration_start, registration_end,
 *   source_url, notes, created_by, created_at, updated_at
 *
 * RLS es la que autoriza de verdad:
 *   - SELECT: cualquier usuario autenticado.
 *   - INSERT: solo entrenadores y con created_by = auth.uid().
 *   - UPDATE/DELETE: solo el entrenador creador.
 */
class OppositionCallRepositoryImp : OppositionCallRepository {

    private val postgrest = SupabaseClientProvider.client.postgrest

    override suspend fun getUpcomingCalls(
        oppositionId: String,
        from: LocalDate
    ): Result<List<OppositionCall>> {
        return try {
            val rows = postgrest
                .from(TABLE)
                .select {
                    filter {
                        eq("opposition_id", oppositionId)
                        gte("call_date", from.toString())
                    }
                    order(column = "call_date", order = Order.ASCENDING)
                }
                .decodeList<OppositionCallDto>()

            Result.success(rows.map { it.toDomain() })
        } catch (e: Exception) {
            Result.error(e, "Error al cargar las convocatorias")
        }
    }

    override suspend fun getCallById(callId: String): Result<OppositionCall?> {
        return try {
            val row = postgrest
                .from(TABLE)
                .select { filter { eq("id", callId) } }
                .decodeSingleOrNull<OppositionCallDto>()

            Result.success(row?.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al cargar la convocatoria")
        }
    }

    override suspend fun createCall(
        oppositionId: String,
        title: String,
        callDate: LocalDate,
        registrationStart: LocalDate?,
        registrationEnd: LocalDate?,
        sourceUrl: String?,
        notes: String?,
        createdBy: String
    ): Result<OppositionCall> {
        return try {
            val payload = OppositionCallInsertDto(
                oppositionId = oppositionId,
                title = title,
                callDate = callDate.toString(),
                registrationStart = registrationStart?.toString(),
                registrationEnd = registrationEnd?.toString(),
                sourceUrl = sourceUrl,
                notes = notes,
                createdBy = createdBy
            )

            // id, created_at y updated_at los pone la base de datos; select()
            // devuelve la fila insertada con esos valores ya resueltos.
            val row = postgrest
                .from(TABLE)
                .insert(payload) {
                    select()
                }
                .decodeSingle<OppositionCallDto>()

            Result.success(row.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al crear la convocatoria")
        }
    }

    override suspend fun deleteCall(callId: String): Result<Unit> {
        return try {
            postgrest
                .from(TABLE)
                .delete {
                    filter {
                        eq("id", callId)
                    }
                }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al eliminar la convocatoria")
        }
    }

    private companion object {
        const val TABLE = "opposition_calls"
    }

    // =========================================================================
    // DTOs (solo capa de datos)
    // =========================================================================

    @Serializable
    private data class OppositionCallDto(
        @SerialName("id") val id: String,
        @SerialName("opposition_id") val oppositionId: String,
        @SerialName("title") val title: String,
        @SerialName("call_date") val callDate: String,
        @SerialName("registration_start") val registrationStart: String? = null,
        @SerialName("registration_end") val registrationEnd: String? = null,
        @SerialName("source_url") val sourceUrl: String? = null,
        @SerialName("notes") val notes: String? = null,
        @SerialName("created_by") val createdBy: String,
        @SerialName("created_at") val createdAt: String,
        @SerialName("updated_at") val updatedAt: String
    ) {
        fun toDomain(): OppositionCall = OppositionCall(
            id = id,
            oppositionId = oppositionId,
            title = title,
            callDate = LocalDate.parse(callDate),
            registrationStart = registrationStart?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            registrationEnd = registrationEnd?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            sourceUrl = sourceUrl,
            notes = notes,
            createdBy = createdBy,
            createdAt = Instant.parse(createdAt),
            updatedAt = Instant.parse(updatedAt)
        )
    }

    // id y timestamps se omiten a propósito: los genera la base de datos.
    @Serializable
    private data class OppositionCallInsertDto(
        @SerialName("opposition_id") val oppositionId: String,
        @SerialName("title") val title: String,
        @SerialName("call_date") val callDate: String,
        @SerialName("registration_start") val registrationStart: String? = null,
        @SerialName("registration_end") val registrationEnd: String? = null,
        @SerialName("source_url") val sourceUrl: String? = null,
        @SerialName("notes") val notes: String? = null,
        @SerialName("created_by") val createdBy: String
    )
}
