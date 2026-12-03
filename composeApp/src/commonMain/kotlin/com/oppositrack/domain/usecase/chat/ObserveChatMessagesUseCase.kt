package com.oppositrack.domain.usecase.chat

import com.oppositrack.domain.model.ChatMessage
import com.oppositrack.domain.repository.ChatRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Escucha los mensajes nuevos de una conversación entrenador-cliente (F-16).
 * Si los IDs no son válidos devuelve un flow vacío en lugar de abrir un canal
 * de Realtime sin sentido.
 */
class ObserveChatMessagesUseCase(
    private val chatRepository: ChatRepository
) {
    operator fun invoke(trainerId: String, clientId: String): Flow<ChatMessage> {
        if (trainerId.isBlank() || clientId.isBlank()) return emptyFlow()
        return chatRepository.observeMessages(trainerId, clientId)
    }
}
