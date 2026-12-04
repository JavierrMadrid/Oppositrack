package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.GroupChallenge
import com.oppositrack.domain.model.GroupChallengeProgress
import com.oppositrack.domain.model.GroupPulseAggregate
import com.oppositrack.domain.repository.GroupChallengeRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Implementación Supabase (PostgREST) de los retos colectivos de grupo (P-18).
 *
 * Tabla: public.group_challenges
 *   id, group_id, title, description, target_trainings, start_date, end_date,
 *   created_by, created_at, updated_at
 *
 * RLS:
 *   - SELECT: el entrenador del grupo o un miembro ACTIVO.
 *   - INSERT/UPDATE/DELETE: solo el entrenador del grupo.
 *
 * Solo hay un reto vigente por consumo: si varios se solapan, el pulso usa el
 * creado más recientemente.
 */
class GroupChallengeRepositoryImp : GroupChallengeRepository {

    private val postgrest = SupabaseClientProvider.client.postgrest

    /**
     * Pulso en servidor (P-18). La RPC `get_group_pulse` corre con
     * SECURITY DEFINER y valida la pertenencia: el cliente recibe los
     * contadores de todo el grupo sin que la RLS le oculte a los demás.
     */
    override suspend fun getGroupPulse(groupId: String): Result<GroupPulseAggregate> {
        if (groupId.isBlank()) {
            return Result.error(
                IllegalArgumentException("groupId vacío"),
                "No se pudo cargar el pulso del grupo: grupo no válido"
            )
        }
        return try {
            val dto = postgrest
                .rpc(
                    function = RPC_GET_GROUP_PULSE,
                    parameters = buildJsonObject { put("p_group_id", groupId) }
                )
                .decodeAs<GroupPulseRpcDto>()

            Result.success(dto.toDomain(groupId))
        } catch (e: Exception) {
            val raw = e.message.orEmpty()
            val message = when {
                raw.contains("No perteneces a este grupo", ignoreCase = true) ->
                    "No perteneces a este grupo"
                raw.contains("No autenticado", ignoreCase = true) ->
                    "No se pudo cargar el pulso del grupo: inicia sesión de nuevo"
                else -> "No se pudo cargar el pulso del grupo"
            }
            Result.error(e, message)
        }
    }

    override suspend fun getActiveForGroup(
        groupId: String,
        onDate: LocalDate
    ): Result<GroupChallenge?> {
        if (groupId.isBlank()) return Result.success(null)
        return try {
            val rows = postgrest
                .from(TABLE)
                .select {
                    filter {
                        eq("group_id", groupId)
                        lte("start_date", onDate.toString())
                        gte("end_date", onDate.toString())
                    }
                    order(column = "created_at", order = Order.DESCENDING)
                }
                .decodeList<GroupChallengeDto>()

            Result.success(rows.firstOrNull()?.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al cargar el reto del grupo")
        }
    }

    override suspend fun getById(challengeId: String): Result<GroupChallenge?> {
        if (challengeId.isBlank()) return Result.success(null)
        return try {
            val row = postgrest
                .from(TABLE)
                .select { filter { eq("id", challengeId) } }
                .decodeSingleOrNull<GroupChallengeDto>()

            Result.success(row?.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al cargar el reto")
        }
    }

    override suspend fun create(
        groupId: String,
        title: String,
        description: String?,
        targetTrainings: Int,
        startDate: LocalDate,
        endDate: LocalDate,
        createdBy: String
    ): Result<GroupChallenge> {
        return try {
            val row = postgrest
                .from(TABLE)
                .insert(
                    GroupChallengeInsertDto(
                        groupId = groupId,
                        title = title,
                        description = description,
                        targetTrainings = targetTrainings,
                        startDate = startDate.toString(),
                        endDate = endDate.toString(),
                        createdBy = createdBy
                    )
                ) {
                    select()
                }
                .decodeSingle<GroupChallengeDto>()

            Result.success(row.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al crear el reto del grupo")
        }
    }

    override suspend fun delete(challengeId: String): Result<Unit> {
        return try {
            postgrest
                .from(TABLE)
                .delete { filter { eq("id", challengeId) } }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al borrar el reto del grupo")
        }
    }

    private companion object {
        const val TABLE = "group_challenges"
        const val RPC_GET_GROUP_PULSE = "get_group_pulse"
    }

    // =========================================================================
    // DTOs (solo capa de datos)
    // =========================================================================

    @Serializable
    private data class GroupChallengeDto(
        @SerialName("id") val id: String,
        @SerialName("group_id") val groupId: String,
        @SerialName("title") val title: String,
        @SerialName("description") val description: String? = null,
        @SerialName("target_trainings") val targetTrainings: Int,
        @SerialName("start_date") val startDate: String,
        @SerialName("end_date") val endDate: String,
        @SerialName("created_by") val createdBy: String,
        @SerialName("created_at") val createdAt: String,
        @SerialName("updated_at") val updatedAt: String
    ) {
        fun toDomain(): GroupChallenge = GroupChallenge(
            id = id,
            groupId = groupId,
            title = title,
            description = description,
            targetTrainings = targetTrainings,
            startDate = LocalDate.parse(startDate),
            endDate = LocalDate.parse(endDate),
            createdBy = createdBy,
            createdAt = Instant.parse(createdAt),
            updatedAt = Instant.parse(updatedAt)
        )
    }

    @Serializable
    private data class GroupPulseRpcDto(
        @SerialName("member_count") val memberCount: Int,
        @SerialName("training_today_count") val trainingTodayCount: Int,
        @SerialName("completed_today_count") val completedTodayCount: Int,
        @SerialName("active_challenge") val activeChallenge: ActiveChallengeRpcDto? = null
    ) {
        fun toDomain(groupId: String): GroupPulseAggregate = GroupPulseAggregate(
            memberCount = memberCount,
            trainingTodayCount = trainingTodayCount,
            completedTodayCount = completedTodayCount,
            activeChallenge = activeChallenge?.toDomain(groupId)
        )
    }

    @Serializable
    private data class ActiveChallengeRpcDto(
        @SerialName("id") val id: String,
        @SerialName("title") val title: String,
        @SerialName("description") val description: String? = null,
        @SerialName("target_trainings") val targetTrainings: Int,
        @SerialName("start_date") val startDate: String,
        @SerialName("end_date") val endDate: String,
        @SerialName("current_trainings") val currentTrainings: Int
    ) {
        fun toDomain(groupId: String): GroupChallengeProgress = GroupChallengeProgress(
            challenge = GroupChallenge.forPulse(
                id = id,
                groupId = groupId,
                title = title,
                description = description,
                targetTrainings = targetTrainings,
                startDate = LocalDate.parse(startDate),
                endDate = LocalDate.parse(endDate)
            ),
            currentTrainings = currentTrainings
        )
    }

    @Serializable
    private data class GroupChallengeInsertDto(
        @SerialName("group_id") val groupId: String,
        @SerialName("title") val title: String,
        @SerialName("description") val description: String? = null,
        @SerialName("target_trainings") val targetTrainings: Int,
        @SerialName("start_date") val startDate: String,
        @SerialName("end_date") val endDate: String,
        @SerialName("created_by") val createdBy: String
    )
}
