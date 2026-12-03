package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.repository.PinnedMessageRepository
import kotlin.time.Clock

/**
 * Fake in-memory de PinnedMessageRepository (P-08).
 *
 * Reproduce el contrato de la implementación real sin red:
 *   - un solo fijado por destino (cliente o grupo), reemplazado al volver a
 *     fijar;
 *   - getForClient devuelve el fijado directo más los grupos activos del
 *     cliente, resueltos con el [groupRepository] in-memory;
 *   - trainerName se rellena desde [trainerNames].
 *
 * La autorización (RLS) no se simula aquí: los casos de uso validan la sesión.
 */
class FakePinnedMessageRepository(
    private val groupRepository: GroupRepository
) : PinnedMessageRepository {

    private val messages = mutableListOf<PinnedMessage>()
    private var nextId = 1

    /** Entrenador de la "sesión" para los inserts del fake. */
    var currentTrainerId: String? = "fake-trainer-1"

    /** Nombres que devolverá la capa de datos al resolver trainerName. */
    val trainerNames = mutableMapOf<String, String>()

    var failGet: Throwable? = null
    var failPin: Throwable? = null
    var failUnpin: Throwable? = null

    override suspend fun getForClient(clientId: String): Result<List<PinnedMessage>> {
        failGet?.let {
            return Result.error(it, "Error simulado al cargar los mensajes fijados")
        }

        val groupIds = groupRepository
            .getGroupsForClient(clientId)
            .getOrNull()
            ?.map { it.id }
            .orEmpty()

        val visible = messages.filter { message ->
            message.clientId == clientId ||
                (message.groupId != null && message.groupId in groupIds)
        }

        return Result.success(
            visible
                .sortedByDescending { it.updatedAt }
                .map { it.withTrainerName() }
        )
    }

    override suspend fun getForTrainerClient(clientId: String): Result<List<PinnedMessage>> =
        getForClient(clientId)

    override suspend fun getForGroup(groupId: String): Result<PinnedMessage?> {
        failGet?.let {
            return Result.error(it, "Error simulado al cargar el mensaje fijado del grupo")
        }

        return Result.success(
            messages.firstOrNull { it.groupId == groupId }?.withTrainerName()
        )
    }

    override suspend fun pinForClient(
        clientId: String,
        content: String
    ): Result<PinnedMessage> = pin(
        clientId = clientId,
        groupId = null,
        content = content
    )

    override suspend fun pinForGroup(
        groupId: String,
        content: String
    ): Result<PinnedMessage> = pin(
        clientId = null,
        groupId = groupId,
        content = content
    )

    override suspend fun unpin(id: String): Result<Unit> {
        failUnpin?.let {
            return Result.error(it, "Error simulado al quitar el mensaje fijado")
        }

        val removed = messages.removeAll { it.id == id }
        return if (removed) {
            Result.success(Unit)
        } else {
            Result.error(IllegalStateException("Not found"), "Mensaje fijado no encontrado")
        }
    }

    private fun pin(
        clientId: String?,
        groupId: String?,
        content: String
    ): Result<PinnedMessage> {
        failPin?.let {
            return Result.error(it, "Error simulado al fijar el mensaje")
        }

        val trainerId = currentTrainerId
            ?: return Result.error(
                IllegalStateException("No session"),
                "No se pudo fijar el mensaje: inicia sesión de nuevo"
            )

        val now = Clock.System.now()
        val existingIndex = messages.indexOfFirst { message ->
            if (clientId != null) {
                message.clientId == clientId
            } else {
                message.groupId == groupId
            }
        }

        val pinned = if (existingIndex >= 0) {
            messages[existingIndex].copy(
                trainerId = trainerId,
                content = content,
                updatedAt = now,
                trainerName = trainerNames[trainerId]
            )
        } else {
            PinnedMessage(
                id = "fake-pinned-" + nextId++,
                trainerId = trainerId,
                clientId = clientId,
                groupId = groupId,
                content = content,
                createdAt = now,
                updatedAt = now,
                trainerName = trainerNames[trainerId]
            )
        }

        if (existingIndex >= 0) {
            messages[existingIndex] = pinned
        } else {
            messages.add(pinned)
        }
        return Result.success(pinned)
    }

    private fun PinnedMessage.withTrainerName(): PinnedMessage =
        copy(trainerName = trainerNames[trainerId])

    // =========================================================================
    // HELPERS DE TEST
    // =========================================================================

    fun seed(message: PinnedMessage) {
        messages.add(message)
    }

    fun getAll(): List<PinnedMessage> = messages.toList()

    fun clear() {
        messages.clear()
        trainerNames.clear()
        currentTrainerId = "fake-trainer-1"
        nextId = 1
        failGet = null
        failPin = null
        failUnpin = null
    }
}
