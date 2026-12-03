package com.oppositrack.domain.usecase.chat

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.ChatRepository

/**
 * Número total de mensajes de chat no leídos de un usuario (F-16).
 * Sirve para el badge de la pantalla de conversaciones.
 */
class GetChatUnreadCountUseCase(
    private val chatRepository: ChatRepository
) : ParamsUseCase<String, Int>() {

    override suspend fun execute(params: String): Result<Int> {
        if (params.isBlank()) {
            return Result.error(
                IllegalArgumentException("userId vacío"),
                "No se pudo obtener el número de mensajes sin leer: usuario no válido"
            )
        }

        return chatRepository.getUnreadCount(params)
    }
}
