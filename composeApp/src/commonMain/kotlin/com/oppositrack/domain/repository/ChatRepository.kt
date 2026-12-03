package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.ChatMessage
import kotlinx.coroutines.flow.Flow

/**
 * Repositorio del chat directo entrenador-cliente (F-16).
 *
 * Una conversación queda identificada por el par (trainerId, clientId). Toda
 * la autorización real la impone RLS: solo los dos participantes pueden leer
 * el hilo, y solo el destinatario puede marcar los mensajes como leídos.
 */
interface ChatRepository {

    /**
     * Mensajes de la conversación en orden cronológico ascendente.
     *
     * [limit] acota el número de filas que devuelve Postgrest (por defecto 100,
     * las más antiguas primero). Para hilos largos hará falta paginación por
     * cursor en una fase posterior.
     */
    suspend fun getMessages(
        trainerId: String,
        clientId: String,
        limit: Int = 100
    ): Result<List<ChatMessage>>

    /**
     * Escucha en tiempo real los mensajes nuevos de la conversación.
     * La suscripción se cancela al dejar de recolectar el flow.
     */
    fun observeMessages(
        trainerId: String,
        clientId: String
    ): Flow<ChatMessage>

    /**
     * Inserta un mensaje de [senderId] en la conversación y devuelve la fila
     * creada (con id y created_at generados por la base de datos).
     */
    suspend fun sendMessage(
        trainerId: String,
        clientId: String,
        senderId: String,
        content: String
    ): Result<ChatMessage>

    /**
     * Marca como leídos los mensajes de la conversación enviados por el otro
     * participante. Nunca toca los mensajes escritos por [readerId].
     */
    suspend fun markConversationRead(
        trainerId: String,
        clientId: String,
        readerId: String
    ): Result<Unit>

    /**
     * Número de mensajes no leídos de [userId], contando las conversaciones en
     * las que participa como entrenador o como cliente.
     */
    suspend fun getUnreadCount(userId: String): Result<Int>
}
