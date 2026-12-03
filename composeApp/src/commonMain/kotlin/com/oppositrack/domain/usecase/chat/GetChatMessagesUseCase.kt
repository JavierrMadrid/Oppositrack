package com.oppositrack.domain.usecase.chat

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.ChatMessage
import com.oppositrack.domain.repository.ChatRepository

/**
 * Carga los mensajes de una conversación entrenador-cliente (F-16).
 */
class GetChatMessagesUseCase(
    private val chatRepository: ChatRepository
) : ParamsUseCase<GetChatMessagesUseCase.Params, List<ChatMessage>>() {

    data class Params(
        val trainerId: String,
        val clientId: String,
        val limit: Int = DEFAULT_LIMIT
    ) {
        companion object {
            const val DEFAULT_LIMIT = 100
        }
    }

    override suspend fun execute(params: Params): Result<List<ChatMessage>> {
        if (params.trainerId.isBlank() || params.clientId.isBlank()) {
            return Result.error(
                IllegalArgumentException("IDs de conversación vacíos"),
                "No se pudo cargar la conversación: participantes no válidos"
            )
        }

        if (params.limit <= 0) {
            return Result.error(
                IllegalArgumentException("limit no válido: ${params.limit}"),
                "No se pudo cargar la conversación: límite no válido"
            )
        }

        return chatRepository.getMessages(
            trainerId = params.trainerId,
            clientId = params.clientId,
            limit = params.limit
        )
    }
}
