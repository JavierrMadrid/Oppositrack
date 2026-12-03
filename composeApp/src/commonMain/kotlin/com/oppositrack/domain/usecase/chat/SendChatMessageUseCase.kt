package com.oppositrack.domain.usecase.chat

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.ChatMessage
import com.oppositrack.domain.repository.ChatRepository

/**
 * Envía un mensaje en una conversación entrenador-cliente (F-16).
 *
 * El contenido se recorta antes de validar: un mensaje de solo espacios no es
 * válido. El límite de 2000 caracteres coincide con el check de la tabla.
 * El remitente debe ser uno de los dos participantes: es la misma regla que
 * impone la política RLS de INSERT.
 */
class SendChatMessageUseCase(
    private val chatRepository: ChatRepository
) : ParamsUseCase<SendChatMessageUseCase.Params, ChatMessage>() {

    data class Params(
        val trainerId: String,
        val clientId: String,
        val senderId: String,
        val content: String
    )

    override suspend fun execute(params: Params): Result<ChatMessage> {
        if (params.trainerId.isBlank() || params.clientId.isBlank()) {
            return Result.error(
                IllegalArgumentException("IDs de conversación vacíos"),
                "No se pudo enviar el mensaje: participantes no válidos"
            )
        }

        if (params.senderId.isBlank()) {
            return Result.error(
                IllegalArgumentException("senderId vacío"),
                "No se pudo enviar el mensaje: remitente no válido"
            )
        }

        if (params.senderId != params.trainerId && params.senderId != params.clientId) {
            return Result.error(
                IllegalArgumentException("El remitente no pertenece a la conversación"),
                "No se pudo enviar el mensaje: el remitente no participa en la conversación"
            )
        }

        val content = params.content.trim()

        if (content.isEmpty()) {
            return Result.error(
                IllegalArgumentException("Mensaje vacío"),
                "El mensaje no puede estar vacío"
            )
        }

        if (content.length > MAX_CONTENT_LENGTH) {
            return Result.error(
                IllegalArgumentException("Mensaje demasiado largo: ${content.length}"),
                "El mensaje no puede superar los $MAX_CONTENT_LENGTH caracteres"
            )
        }

        return chatRepository.sendMessage(
            trainerId = params.trainerId,
            clientId = params.clientId,
            senderId = params.senderId,
            content = content
        )
    }

    companion object {
        const val MAX_CONTENT_LENGTH = 2000
    }
}
