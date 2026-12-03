package com.oppositrack.domain.usecase.chat

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.ChatRepository

/**
 * Marca como leídos los mensajes pendientes de una conversación (F-16).
 *
 * [readerId] debe ser uno de los dos participantes; el repositorio nunca
 * modifica los mensajes que ese mismo usuario ha enviado.
 */
class MarkChatReadUseCase(
    private val chatRepository: ChatRepository
) : ParamsUseCase<MarkChatReadUseCase.Params, Unit>() {

    data class Params(
        val trainerId: String,
        val clientId: String,
        val readerId: String
    )

    override suspend fun execute(params: Params): Result<Unit> {
        if (params.trainerId.isBlank() || params.clientId.isBlank()) {
            return Result.error(
                IllegalArgumentException("IDs de conversación vacíos"),
                "No se pudo marcar la conversación como leída: participantes no válidos"
            )
        }

        if (params.readerId.isBlank()) {
            return Result.error(
                IllegalArgumentException("readerId vacío"),
                "No se pudo marcar la conversación como leída: lector no válido"
            )
        }

        if (params.readerId != params.trainerId && params.readerId != params.clientId) {
            return Result.error(
                IllegalArgumentException("El lector no pertenece a la conversación"),
                "No se pudo marcar la conversación como leída: el lector no participa en la conversación"
            )
        }

        return chatRepository.markConversationRead(
            trainerId = params.trainerId,
            clientId = params.clientId,
            readerId = params.readerId
        )
    }
}
