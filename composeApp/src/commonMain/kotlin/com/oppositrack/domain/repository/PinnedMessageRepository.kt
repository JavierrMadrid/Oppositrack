package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PinnedMessage

/**
 * Repositorio del mensaje fijado por un entrenador para un cliente o grupo
 * (P-08).
 *
 * La autorización real la impone RLS: solo el entrenador autor lee, fija,
 * reemplaza y quita el mensaje; el cliente destinatario y los miembros activos
 * del grupo destinatario lo leen.
 *
 * Fijar es idempotente por destino: si ya hay un mensaje fijado para ese
 * cliente o grupo, se reemplaza su contenido en lugar de crear un duplicado.
 */
interface PinnedMessageRepository {

    /**
     * Mensaje fijado directo de [clientId] más los fijados de los grupos a los
     * que pertenece, del más reciente al más antiguo y con
     * [PinnedMessage.trainerName] resuelto.
     *
     * Si falla la consulta de grupos, devuelve al menos el fijado directo.
     */
    suspend fun getForClient(clientId: String): Result<List<PinnedMessage>>

    /**
     * Mismo conjunto que [getForClient], para la ficha del cliente en la vista
     * del entrenador. RLS garantiza que solo el entrenador del cliente pueda
     * leerlo.
     */
    suspend fun getForTrainerClient(clientId: String): Result<List<PinnedMessage>>

    /**
     * Fijado vigente de [groupId], o null si el grupo no tiene ninguno.
     *
     * Para el detalle de grupo del entrenador: permite mostrarlo, editarlo o
     * desfijarlo sin traer los fijados de ningún cliente. La unicidad por
     * grupo la garantiza el índice único parcial de la tabla.
     */
    suspend fun getForGroup(groupId: String): Result<PinnedMessage?>

    /**
     * Fija [content] para [clientId], reemplazando el fijado anterior de ese
     * cliente si existe. El entrenador autor se resuelve con la sesión y RLS
     * comprueba que sea su entrenador.
     */
    suspend fun pinForClient(clientId: String, content: String): Result<PinnedMessage>

    /**
     * Fija [content] para [groupId], reemplazando el fijado anterior de ese
     * grupo si existe. RLS comprueba que el grupo pertenece al entrenador de la
     * sesión.
     */
    suspend fun pinForGroup(groupId: String, content: String): Result<PinnedMessage>

    /**
     * Quita el mensaje fijado [id]. Solo el entrenador autor puede hacerlo.
     */
    suspend fun unpin(id: String): Result<Unit>
}
