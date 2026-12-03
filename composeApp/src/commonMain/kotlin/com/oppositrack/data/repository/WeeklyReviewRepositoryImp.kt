package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.WeeklyReview
import com.oppositrack.domain.repository.WeeklyReviewRepository
import io.github.jan.supabase.postgrest.postgrest
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Implementación Supabase (Postgrest) del estado de revisión semanal (P-05).
 *
 * Tabla: public.weekly_reviews
 *   id, client_id, trainer_id, week_start, reviewed_at, notes, created_at,
 *   updated_at
 *
 * RLS es la que autoriza de verdad:
 *   - SELECT: el cliente propietario o el entrenador autor.
 *   - INSERT/UPDATE: solo el entrenador del cliente (directo o de grupo).
 *   - DELETE: solo el entrenador autor.
 *
 * markReviewed es un upsert sobre (client_id, week_start): marcar dos veces la
 * misma semana refresca reviewed_at y notes sin crear filas duplicadas.
 */
class WeeklyReviewRepositoryImp : WeeklyReviewRepository {

    private val postgrest = SupabaseClientProvider.client.postgrest

    override suspend fun getReview(
        clientId: String,
        weekStart: LocalDate
    ): Result<WeeklyReview?> {
        return try {
            // La unicidad (client_id, week_start) garantiza como máximo una fila.
            val row = postgrest
                .from(TABLE)
                .select {
                    filter {
                        eq("client_id", clientId)
                        eq("week_start", weekStart.toString())
                    }
                }
                .decodeSingleOrNull<WeeklyReviewDto>()

            Result.success(row?.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al cargar la revisión de la semana")
        }
    }

    override suspend fun markReviewed(
        clientId: String,
        trainerId: String,
        weekStart: LocalDate,
        notes: String?
    ): Result<WeeklyReview> {
        return try {
            val now = Clock.System.now().toString()
            val payload = WeeklyReviewUpsertDto(
                clientId = clientId,
                trainerId = trainerId,
                weekStart = weekStart.toString(),
                reviewedAt = now,
                notes = notes,
                updatedAt = now
            )

            // id y created_at se omiten: la base los genera en el insert y
            // conserva el created_at original en el conflicto.
            val row = postgrest
                .from(TABLE)
                .upsert(payload) {
                    onConflict = "client_id,week_start"
                    select()
                }
                .decodeSingle<WeeklyReviewDto>()

            Result.success(row.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al marcar la semana como revisada")
        }
    }

    override suspend fun unmarkReviewed(
        clientId: String,
        weekStart: LocalDate
    ): Result<Unit> {
        return try {
            postgrest
                .from(TABLE)
                .delete {
                    filter {
                        eq("client_id", clientId)
                        eq("week_start", weekStart.toString())
                    }
                }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al desmarcar la revisión de la semana")
        }
    }

    private companion object {
        const val TABLE = "weekly_reviews"
    }

    // =========================================================================
    // DTOs (solo capa de datos)
    // =========================================================================

    @Serializable
    private data class WeeklyReviewDto(
        @SerialName("id") val id: String,
        @SerialName("client_id") val clientId: String,
        @SerialName("trainer_id") val trainerId: String,
        @SerialName("week_start") val weekStart: String,
        @SerialName("reviewed_at") val reviewedAt: String,
        @SerialName("notes") val notes: String? = null
    ) {
        fun toDomain(): WeeklyReview = WeeklyReview(
            id = id,
            clientId = clientId,
            trainerId = trainerId,
            weekStart = LocalDate.parse(weekStart),
            reviewedAt = Instant.parse(reviewedAt),
            notes = notes
        )
    }

    @Serializable
    private data class WeeklyReviewUpsertDto(
        @SerialName("client_id") val clientId: String,
        @SerialName("trainer_id") val trainerId: String,
        @SerialName("week_start") val weekStart: String,
        @SerialName("reviewed_at") val reviewedAt: String,
        // Sin valor por defecto a propósito: así kotlinx.serialization envía
        // "notes": null y un upsert puede limpiar las notas de una semana ya
        // marcada (con un default, el campo se omitiría y no se actualizaría).
        @SerialName("notes") val notes: String?,
        @SerialName("updated_at") val updatedAt: String
    )
}
