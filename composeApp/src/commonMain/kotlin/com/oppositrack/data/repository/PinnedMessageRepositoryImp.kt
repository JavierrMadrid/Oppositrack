package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.repository.PinnedMessageRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Implementación Supabase (PostgREST) del mensaje fijado (P-08).
 *
 * Tabla: public.pinned_messages
 *   id, trainer_id, client_id, group_id, content, created_at, updated_at
 *
 * Invariantes en base:
 *   - exactamente un destino (cliente o grupo);
 *   - como máximo un fijado por cliente y por grupo (índices únicos parciales).
 *
 * RLS:
 *   - SELECT: el entrenador autor, el cliente destinatario o un miembro activo
 *     del grupo destinatario.
 *   - INSERT/UPDATE/DELETE: solo el entrenador autor y solo sobre destinos
 *     válidos (cliente suyo o grupo suyo).
 *
 * Reemplazo: primero se actualiza la fila del destino y, solo si no existía,
 * se inserta. El índice único parcial es la última barrera ante una carrera;
 * si el insert choca, se reintenta la actualización una vez.
 *
 * El entrenador autor se lee de la sesión de Supabase: la fila debe llevar
 * trainer_id = auth.uid() para pasar RLS, y los casos de uso ya han validado
 * que la sesión es de entrenador.
 */
class PinnedMessageRepositoryImp(
    private val groupRepository: GroupRepository
) : PinnedMessageRepository {

    private val supabase = SupabaseClientProvider.client
    private val auth = supabase.auth
    private val postgrest = supabase.postgrest

    override suspend fun getForClient(clientId: String): Result<List<PinnedMessage>> {
        return try {
            val direct = postgrest
                .from(TABLE)
                .select { filter { eq("client_id", clientId) } }
                .decodeList<PinnedMessageDto>()

            // Los grupos son información secundaria: si falla su consulta, el
            // fijado directo sigue siendo útil y no se pierde la pantalla.
            val groupIds = groupRepository
                .getGroupsForClient(clientId)
                .getOrNull()
                ?.map { it.id }
                .orEmpty()

            val forGroups = if (groupIds.isEmpty()) {
                emptyList()
            } else {
                postgrest
                    .from(TABLE)
                    .select { filter { isIn("group_id", groupIds) } }
                    .decodeList<PinnedMessageDto>()
            }

            Result.success(assemble(direct + forGroups))
        } catch (e: Exception) {
            Result.error(e, "Error al cargar los mensajes fijados")
        }
    }

    override suspend fun getForTrainerClient(clientId: String): Result<List<PinnedMessage>> =
        getForClient(clientId)

    override suspend fun getForGroup(groupId: String): Result<PinnedMessage?> {
        return try {
            val row = postgrest
                .from(TABLE)
                .select { filter { eq("group_id", groupId) } }
                .decodeSingleOrNull<PinnedMessageDto>()

            val trainerName = row?.let {
                fetchTrainerNames(listOf(it.trainerId))[it.trainerId]
            }
            Result.success(row?.toDomain(trainerName))
        } catch (e: Exception) {
            Result.error(e, "Error al cargar el mensaje fijado del grupo")
        }
    }

    override suspend fun pinForClient(clientId: String, content: String): Result<PinnedMessage> =
        replacePinned(
            clientId = clientId,
            groupId = null,
            content = content,
            errorMessage = "Error al fijar el mensaje del cliente"
        )

    override suspend fun pinForGroup(groupId: String, content: String): Result<PinnedMessage> =
        replacePinned(
            clientId = null,
            groupId = groupId,
            content = content,
            errorMessage = "Error al fijar el mensaje del grupo"
        )

    override suspend fun unpin(id: String): Result<Unit> {
        return try {
            postgrest.from(TABLE).delete { filter { eq("id", id) } }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al quitar el mensaje fijado")
        }
    }

    // =========================================================================
    // INTERNOS
    // =========================================================================

    private suspend fun replacePinned(
        clientId: String?,
        groupId: String?,
        content: String,
        errorMessage: String
    ): Result<PinnedMessage> {
        val trainerId = auth.currentSessionOrNull()?.user?.id
            ?: return Result.error(
                IllegalStateException("No session"),
                "No se pudo fijar el mensaje: inicia sesión de nuevo"
            )

        return try {
            val now = Clock.System.now().toString()
            val updated = updatePinned(clientId, groupId, content, now)

            val row = updated ?: try {
                postgrest
                    .from(TABLE)
                    .insert(
                        PinnedMessageInsertDto(
                            trainerId = trainerId,
                            clientId = clientId,
                            groupId = groupId,
                            content = content
                        )
                    ) {
                        select()
                    }
                    .decodeSingle<PinnedMessageDto>()
            } catch (insertError: Exception) {
                // Carrera entre el update y el insert: el índice único parcial
                // impide el duplicado. Reintentamos el update una vez.
                updatePinned(clientId, groupId, content, now)
                    ?: throw insertError
            }

            val trainerName = fetchTrainerNames(listOf(row.trainerId))[row.trainerId]
            Result.success(row.toDomain(trainerName))
        } catch (e: Exception) {
            Result.error(e, errorMessage)
        }
    }

    private suspend fun updatePinned(
        clientId: String?,
        groupId: String?,
        content: String,
        now: String
    ): PinnedMessageDto? {
        return postgrest
            .from(TABLE)
            .update(PinnedMessageUpdateDto(content = content, updatedAt = now)) {
                filter {
                    if (clientId != null) {
                        eq("client_id", clientId)
                    } else {
                        eq("group_id", groupId!!)
                    }
                }
                select()
            }
            .decodeList<PinnedMessageDto>()
            .firstOrNull()
    }

    /** Ordena por fecha de actualización y resuelve los nombres en lote. */
    private suspend fun assemble(rows: List<PinnedMessageDto>): List<PinnedMessage> {
        if (rows.isEmpty()) return emptyList()
        val names = fetchTrainerNames(rows.map { it.trainerId }.distinct())
        return rows
            .sortedByDescending { Instant.parse(it.updatedAt) }
            .map { row -> row.toDomain(names[row.trainerId]) }
    }

    /**
     * Nombres de entrenador en una sola consulta. Un fallo no invalida la
     * lista: el nombre queda null y la UI puede mostrar un genérico.
     */
    private suspend fun fetchTrainerNames(trainerIds: List<String>): Map<String, String> {
        if (trainerIds.isEmpty()) return emptyMap()
        return try {
            postgrest
                .from("profiles")
                .select(columns = Columns.list("id", "name")) {
                    filter { isIn("id", trainerIds) }
                }
                .decodeList<ProfileNameDto>()
                .mapNotNull { dto -> dto.name?.let { dto.id to it } }
                .toMap()
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private companion object {
        const val TABLE = "pinned_messages"
    }

    // =========================================================================
    // DTOs (solo capa de datos)
    // =========================================================================

    @Serializable
    private data class PinnedMessageDto(
        @SerialName("id") val id: String,
        @SerialName("trainer_id") val trainerId: String,
        @SerialName("client_id") val clientId: String? = null,
        @SerialName("group_id") val groupId: String? = null,
        @SerialName("content") val content: String,
        @SerialName("created_at") val createdAt: String,
        @SerialName("updated_at") val updatedAt: String
    ) {
        fun toDomain(trainerName: String?): PinnedMessage = PinnedMessage(
            id = id,
            trainerId = trainerId,
            clientId = clientId,
            groupId = groupId,
            content = content,
            createdAt = Instant.parse(createdAt),
            updatedAt = Instant.parse(updatedAt),
            trainerName = trainerName
        )
    }

    @Serializable
    private data class PinnedMessageInsertDto(
        @SerialName("trainer_id") val trainerId: String,
        @SerialName("client_id") val clientId: String? = null,
        @SerialName("group_id") val groupId: String? = null,
        @SerialName("content") val content: String
    )

    @Serializable
    private data class PinnedMessageUpdateDto(
        @SerialName("content") val content: String,
        @SerialName("updated_at") val updatedAt: String
    )

    @Serializable
    private data class ProfileNameDto(
        @SerialName("id") val id: String,
        @SerialName("name") val name: String? = null
    )
}
