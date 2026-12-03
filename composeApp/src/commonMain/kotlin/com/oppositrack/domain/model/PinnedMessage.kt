package com.oppositrack.domain.model

import kotlin.time.Instant

/**
 * Mensaje fijado por un entrenador para un cliente o para uno de sus grupos
 * (P-08).
 *
 * Hay exactamente un destino: o [clientId] (ficha/mensaje directo) o
 * [groupId] (mensaje colectivo del grupo). La base impone la exclusividad con
 * un CHECK y un índice único parcial por destino, así que solo puede haber un
 * fijado vigente por cliente y por grupo.
 *
 * [trainerName] lo resuelve la capa de datos en lote para que Inicio y la ficha
 * del cliente puedan mostrar quién lo fijó sin consultas adicionales.
 */
data class PinnedMessage(
    val id: String,
    val trainerId: String,
    val clientId: String? = null,
    val groupId: String? = null,
    val content: String,
    val createdAt: Instant,
    val updatedAt: Instant,
    val trainerName: String? = null
) {
    /** true si el mensaje va dirigido a un grupo en lugar de a un cliente. */
    val isForGroup: Boolean
        get() = groupId != null

    companion object {
        /** Longitud máxima del contenido, alineada con el CHECK de la tabla. */
        const val MAX_CONTENT_LENGTH = 500
    }
}
