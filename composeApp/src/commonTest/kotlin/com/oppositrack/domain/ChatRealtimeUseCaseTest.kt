package com.oppositrack.domain

import com.oppositrack.data.repository.fake.FakeChatRepository
import com.oppositrack.domain.usecase.chat.ObserveChatMessagesUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tests de la suscripción Realtime del chat con el fake in-memory.
 */
class ChatRealtimeUseCaseTest {

    private lateinit var repository: FakeChatRepository

    private val trainerId = "trainer-1"
    private val clientId = "client-1"

    @BeforeTest
    fun setup() {
        repository = FakeChatRepository()
    }

    @AfterTest
    fun teardown() {
        repository.clear()
    }

    @Test
    fun `emits a new message for the conversation`() = runBlocking {
        val useCase = ObserveChatMessagesUseCase(repository)

        repository.sendMessage(
            trainerId = trainerId,
            clientId = clientId,
            senderId = clientId,
            content = "Hola, profe"
        )

        val message = withTimeout(1_000) {
            useCase(trainerId, clientId).first()
        }

        assertEquals("Hola, profe", message.content)
    }

    @Test
    fun `ignores messages from other conversations`() = runBlocking {
        val useCase = ObserveChatMessagesUseCase(repository)

        repository.sendMessage(
            trainerId = "otro-trainer",
            clientId = "otro-client",
            senderId = "otro-client",
            content = "No es este hilo"
        )
        repository.sendMessage(
            trainerId = trainerId,
            clientId = clientId,
            senderId = trainerId,
            content = "Mensaje correcto"
        )

        val message = withTimeout(1_000) {
            useCase(trainerId, clientId).first()
        }

        assertEquals("Mensaje correcto", message.content)
    }

    @Test
    fun `returns an empty flow when the participants are blank`() = runBlocking {
        val useCase = ObserveChatMessagesUseCase(repository)

        assertTrue(useCase("", clientId).toList().isEmpty())
        assertTrue(useCase(trainerId, "").toList().isEmpty())
    }
}
