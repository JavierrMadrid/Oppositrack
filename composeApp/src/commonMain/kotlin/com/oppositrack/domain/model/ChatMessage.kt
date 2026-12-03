package com.oppositrack.domain.model

import kotlin.time.Instant
import kotlinx.serialization.Serializable

/**
 * Mensaje directo entre un entrenador y su cliente (F-16).
 *
 * [trainerId] y [clientId] identifican la conversación; [senderId] es siempre
 * uno de los dos. [readAt] lo escribe el destinatario al abrir el hilo
 * (null = todavía no leído).
 */
@Serializable
data class ChatMessage(
    val id: String,
    val trainerId: String,
    val clientId: String,
    val senderId: String,
    val content: String,
    val createdAt: Instant,
    val readAt: Instant? = null
) {
    /** El destinatario ya ha leído el mensaje. */
    val isRead: Boolean
        get() = readAt != null

    /** Lo envió el entrenador de la conversación. */
    val isFromTrainer: Boolean
        get() = senderId == trainerId

    /** Devuelve true si [userId] escribió este mensaje. */
    fun isMine(userId: String): Boolean = senderId == userId
}
