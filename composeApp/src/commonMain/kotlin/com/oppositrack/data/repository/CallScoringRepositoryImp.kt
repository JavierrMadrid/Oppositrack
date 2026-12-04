package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.CallScore
import com.oppositrack.domain.model.ScoreGender
import com.oppositrack.domain.repository.CallScoringRepository
import io.github.jan.supabase.postgrest.postgrest
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Implementacion Supabase (PostgREST) del baremo de una convocatoria (P-13).
 *
 * Tabla: public.opposition_call_scores
 *   id, call_id, physical_test_id, gender, age_min, age_max, cut_value,
 *   coefficient, max_points, source, source_date, created_at, updated_at
 *
 * RLS:
 *   - SELECT: cualquier autenticado.
 *   - INSERT/UPDATE/DELETE: solo el entrenador creador de la convocatoria
 *     (opposition_calls.created_by = auth.uid()).
 */
class CallScoringRepositoryImp : CallScoringRepository {

    private val postgrest = SupabaseClientProvider.client.postgrest

    override suspend fun getForCall(callId: String): Result<List<CallScore>> {
        return try {
            val rows = postgrest
                .from(TABLE)
                .select { filter { eq("call_id", callId) } }
                .decodeList<CallScoreDto>()

            Result.success(rows.map { it.toDomain() }.sortedWith(SCORE_ORDER))
        } catch (e: Exception) {
            Result.error(e, "Error al cargar el baremo de la convocatoria")
        }
    }

    override suspend fun replaceForCall(
        callId: String,
        scores: List<CallScore>
    ): Result<List<CallScore>> {
        return try {
            // Reemplazo completo: el baremo vigente es exactamente el que se
            // acaba de enviar. No hay transaccion entre delete e insert.
            postgrest
                .from(TABLE)
                .delete { filter { eq("call_id", callId) } }

            if (scores.isEmpty()) {
                return Result.success(emptyList())
            }

            val payload = scores.map { score ->
                CallScoreInsertDto(
                    callId = callId,
                    physicalTestId = score.physicalTestId,
                    gender = score.gender.name,
                    ageMin = score.ageMin,
                    ageMax = score.ageMax,
                    cutValue = score.cutValue,
                    coefficient = score.coefficient,
                    maxPoints = score.maxPoints,
                    source = score.source,
                    sourceDate = score.sourceDate?.toString()
                )
            }

            val inserted = postgrest
                .from(TABLE)
                .insert(payload) {
                    select()
                }
                .decodeList<CallScoreDto>()

            Result.success(inserted.map { it.toDomain() }.sortedWith(SCORE_ORDER))
        } catch (e: Exception) {
            Result.error(e, "Error al guardar el baremo de la convocatoria")
        }
    }

    override suspend fun getForCalls(
        callIds: List<String>
    ): Result<Map<String, List<CallScore>>> {
        val ids = callIds.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return Result.success(emptyMap())

        return try {
            val rows = postgrest
                .from(TABLE)
                .select { filter { isIn("call_id", ids) } }
                .decodeList<CallScoreDto>()

            val grouped = rows
                .map { it.toDomain() }
                .groupBy { it.callId }
                .mapValues { (_, scores) -> scores.sortedWith(SCORE_ORDER) }

            // Cada id solicitado aparece, aunque no tenga filas.
            Result.success(ids.associateWith { grouped[it].orEmpty() })
        } catch (e: Exception) {
            Result.error(e, "Error al cargar los baremos de las convocatorias")
        }
    }

    private companion object {
        const val TABLE = "opposition_call_scores"

        val SCORE_ORDER: Comparator<CallScore> = compareBy<CallScore> { it.physicalTestId }
            .thenBy { genderOrder(it.gender) }
            .thenBy { it.ageMin ?: Int.MIN_VALUE }
            .thenBy { it.ageMax ?: Int.MAX_VALUE }

        fun genderOrder(gender: ScoreGender): Int = when (gender) {
            ScoreGender.MALE -> 0
            ScoreGender.FEMALE -> 1
            ScoreGender.ALL -> 2
        }
    }

    // =========================================================================
    // DTOs (solo capa de datos)
    // =========================================================================

    @Serializable
    private data class CallScoreDto(
        @SerialName("id") val id: String,
        @SerialName("call_id") val callId: String,
        @SerialName("physical_test_id") val physicalTestId: String,
        @SerialName("gender") val gender: String,
        @SerialName("age_min") val ageMin: Int? = null,
        @SerialName("age_max") val ageMax: Int? = null,
        @SerialName("cut_value") val cutValue: Double,
        @SerialName("coefficient") val coefficient: Double,
        @SerialName("max_points") val maxPoints: Double? = null,
        @SerialName("source") val source: String? = null,
        @SerialName("source_date") val sourceDate: String? = null,
        @SerialName("created_at") val createdAt: String,
        @SerialName("updated_at") val updatedAt: String
    ) {
        fun toDomain(): CallScore = CallScore(
            id = id,
            callId = callId,
            physicalTestId = physicalTestId,
            gender = ScoreGender.entries.firstOrNull { it.name == gender } ?: ScoreGender.ALL,
            ageMin = ageMin,
            ageMax = ageMax,
            cutValue = cutValue,
            coefficient = coefficient,
            maxPoints = maxPoints,
            source = source,
            sourceDate = sourceDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            createdAt = Instant.parse(createdAt),
            updatedAt = Instant.parse(updatedAt)
        )
    }

    // id y timestamps se omiten a proposito: los genera la base de datos.
    @Serializable
    private data class CallScoreInsertDto(
        @SerialName("call_id") val callId: String,
        @SerialName("physical_test_id") val physicalTestId: String,
        @SerialName("gender") val gender: String,
        @SerialName("age_min") val ageMin: Int? = null,
        @SerialName("age_max") val ageMax: Int? = null,
        @SerialName("cut_value") val cutValue: Double,
        @SerialName("coefficient") val coefficient: Double,
        @SerialName("max_points") val maxPoints: Double? = null,
        @SerialName("source") val source: String? = null,
        @SerialName("source_date") val sourceDate: String? = null
    )
}
