package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.ChatMessage
import com.oppositrack.domain.repository.ChatRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
import kotlin.time.Clock

/**
 * Fake in-memory de ChatRepository (F-16).
 *
 * Reproduce el contrato de ChatRepositoryImp: hilo ordenado por created_at
 * ascendente, limit aplicado sobre el resultado ordenado y marcado de leídos
 * únicamente sobre los mensajes del otro participante. Las validaciones de
 * entrada viven en los casos de uso.
 */
class FakeChatRepository : ChatRepository {

    private val messages = mutableListOf<ChatMessage>()
    private val realtimeMessages = MutableSharedFlow<ChatMessage>(
        replay = 16,
        extraBufferCapacity = 16
    )
    private var nextId = 1

    override suspend fun getMessages(
        trainerId: String,
        clientId: String,
        limit: Int
    ): Result<List<ChatMessage>> {
        val thread = messages
            .filter { it.trainerId == trainerId && it.clientId == clientId }
            .sortedBy { it.createdAt }
            .take(limit)

        return Result.success(thread)
    }

    override suspend fun sendMessage(
        trainerId: String,
        clientId: String,
        senderId: String,
        content: String
    ): Result<ChatMessage> {
        val message = ChatMessage(
            id = "fake-message-${nextId++}",
            trainerId = trainerId,
            clientId = clientId,
            senderId = senderId,
            content = content,
            createdAt = Clock.System.now(),
            readAt = null
        )

        messages.add(message)
        realtimeMessages.tryEmit(message)
        return Result.success(message)
    }

    override fun observeMessages(
        trainerId: String,
        clientId: String
    ): Flow<ChatMessage> = realtimeMessages
        .asSharedFlow()
        .filter { it.trainerId == trainerId && it.clientId == clientId }

    override suspend fun markConversationRead(
        trainerId: String,
        clientId: String,
        readerId: String
    ): Result<Unit> {
        val now = Clock.System.now()

        for (index in messages.indices) {
            val message = messages[index]
            val isPendingForReader = message.trainerId == trainerId &&
                message.clientId == clientId &&
                message.senderId != readerId &&
                message.readAt == null

            if (isPendingForReader) {
                messages[index] = message.copy(readAt = now)
            }
        }

        return Result.success(Unit)
    }

    override suspend fun getUnreadCount(userId: String): Result<Int> {
        val unread = messages.count { message ->
            (message.trainerId == userId || message.clientId == userId) &&
                message.senderId != userId &&
                message.readAt == null
        }

        return Result.success(unread)
    }

    // =========================================================================
    // HELPERS DE TEST
    // =========================================================================

    fun getAll(): List<ChatMessage> = messages.toList()

    fun clear() {
        messages.clear()
        nextId = 1
    }
}
