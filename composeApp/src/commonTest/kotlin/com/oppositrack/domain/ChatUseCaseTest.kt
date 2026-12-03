package com.oppositrack.domain

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeChatRepository
import com.oppositrack.domain.usecase.chat.GetChatMessagesUseCase
import com.oppositrack.domain.usecase.chat.GetChatUnreadCountUseCase
import com.oppositrack.domain.usecase.chat.MarkChatReadUseCase
import com.oppositrack.domain.usecase.chat.SendChatMessageUseCase
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Tests de validación de los casos de uso del chat (F-16).
 * Usan FakeChatRepository: sin red ni Supabase.
 */
class ChatUseCaseTest {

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

    // =========================================================================
    // SEND
    // =========================================================================

    @Test
    fun `SendChatMessageUseCase sends a valid message`() = runBlocking {
        val useCase = SendChatMessageUseCase(repository)

        val result = useCase(
            SendChatMessageUseCase.Params(trainerId, clientId, clientId, "Hola, profe")
        )

        assertTrue(result.isSuccess)
        val message = result.getOrNull()!!
        assertEquals("Hola, profe", message.content)
        assertEquals(clientId, message.senderId)
        assertEquals(1, repository.getAll().size)
    }

    @Test
    fun `SendChatMessageUseCase trims the content`() = runBlocking {
        val useCase = SendChatMessageUseCase(repository)

        val result = useCase(
            SendChatMessageUseCase.Params(trainerId, clientId, trainerId, "  mañana entrenamos  ")
        )

        assertTrue(result.isSuccess)
        assertEquals("mañana entrenamos", result.getOrNull()!!.content)
    }

    @Test
    fun `SendChatMessageUseCase rejects blank content`() = runBlocking {
        val useCase = SendChatMessageUseCase(repository)

        val result = useCase(
            SendChatMessageUseCase.Params(trainerId, clientId, clientId, "   ")
        )

        assertTrue(result.isError)
        assertNotNull((result as Result.Error).message)
        assertTrue(repository.getAll().isEmpty())
    }

    @Test
    fun `SendChatMessageUseCase rejects content over 2000 characters`() = runBlocking {
        val useCase = SendChatMessageUseCase(repository)

        val result = useCase(
            SendChatMessageUseCase.Params(trainerId, clientId, clientId, "a".repeat(2001))
        )

        assertTrue(result.isError)
        assertTrue(repository.getAll().isEmpty())
    }

    @Test
    fun `SendChatMessageUseCase accepts exactly 2000 characters`() = runBlocking {
        val useCase = SendChatMessageUseCase(repository)

        val result = useCase(
            SendChatMessageUseCase.Params(
                trainerId,
                clientId,
                clientId,
                "a".repeat(SendChatMessageUseCase.MAX_CONTENT_LENGTH)
            )
        )

        assertTrue(result.isSuccess)
        assertEquals(2000, result.getOrNull()!!.content.length)
    }

    @Test
    fun `SendChatMessageUseCase rejects blank conversation ids`() = runBlocking {
        val useCase = SendChatMessageUseCase(repository)

        val blankTrainer = useCase(SendChatMessageUseCase.Params("  ", clientId, clientId, "hola"))
        val blankClient = useCase(SendChatMessageUseCase.Params(trainerId, "  ", trainerId, "hola"))

        assertTrue(blankTrainer.isError)
        assertTrue(blankClient.isError)
        assertTrue(repository.getAll().isEmpty())
    }

    @Test
    fun `SendChatMessageUseCase rejects blank sender id`() = runBlocking {
        val useCase = SendChatMessageUseCase(repository)

        val result = useCase(SendChatMessageUseCase.Params(trainerId, clientId, " ", "hola"))

        assertTrue(result.isError)
        assertTrue(repository.getAll().isEmpty())
    }

    @Test
    fun `SendChatMessageUseCase rejects a sender outside the conversation`() = runBlocking {
        val useCase = SendChatMessageUseCase(repository)

        val result = useCase(SendChatMessageUseCase.Params(trainerId, clientId, "stranger-9", "hola"))

        assertTrue(result.isError)
        assertTrue(repository.getAll().isEmpty())
    }

    // =========================================================================
    // GET
    // =========================================================================

    @Test
    fun `GetChatMessagesUseCase returns the thread`() = runBlocking {
        SendChatMessageUseCase(repository)(SendChatMessageUseCase.Params(trainerId, clientId, trainerId, "uno"))
        SendChatMessageUseCase(repository)(SendChatMessageUseCase.Params(trainerId, clientId, clientId, "dos"))

        val result = GetChatMessagesUseCase(repository)(
            GetChatMessagesUseCase.Params(trainerId, clientId)
        )

        assertTrue(result.isSuccess)
        assertEquals(listOf("uno", "dos"), result.getOrNull()!!.map { it.content })
    }

    @Test
    fun `GetChatMessagesUseCase rejects blank ids`() = runBlocking {
        val useCase = GetChatMessagesUseCase(repository)

        val blankTrainer = useCase(GetChatMessagesUseCase.Params("", clientId))
        val blankClient = useCase(GetChatMessagesUseCase.Params(trainerId, ""))

        assertTrue(blankTrainer.isError)
        assertTrue(blankClient.isError)
    }

    @Test
    fun `GetChatMessagesUseCase rejects a non positive limit`() = runBlocking {
        val result = GetChatMessagesUseCase(repository)(
            GetChatMessagesUseCase.Params(trainerId, clientId, limit = 0)
        )

        assertTrue(result.isError)
    }

    // =========================================================================
    // MARK READ
    // =========================================================================

    @Test
    fun `MarkChatReadUseCase marks the other participant messages`() = runBlocking {
        SendChatMessageUseCase(repository)(SendChatMessageUseCase.Params(trainerId, clientId, trainerId, "del entrenador"))
        SendChatMessageUseCase(repository)(SendChatMessageUseCase.Params(trainerId, clientId, clientId, "del cliente"))

        val result = MarkChatReadUseCase(repository)(
            MarkChatReadUseCase.Params(trainerId, clientId, readerId = clientId)
        )

        assertTrue(result.isSuccess)
        val thread = repository.getAll()
        assertTrue(thread.first { it.senderId == trainerId }.isRead)
        assertTrue(!thread.first { it.senderId == clientId }.isRead)
    }

    @Test
    fun `MarkChatReadUseCase rejects blank ids`() = runBlocking {
        val useCase = MarkChatReadUseCase(repository)

        val blankConversation = useCase(MarkChatReadUseCase.Params("", clientId, clientId))
        val blankReader = useCase(MarkChatReadUseCase.Params(trainerId, clientId, ""))

        assertTrue(blankConversation.isError)
        assertTrue(blankReader.isError)
    }

    @Test
    fun `MarkChatReadUseCase rejects a reader outside the conversation`() = runBlocking {
        SendChatMessageUseCase(repository)(SendChatMessageUseCase.Params(trainerId, clientId, trainerId, "hola"))

        val result = MarkChatReadUseCase(repository)(
            MarkChatReadUseCase.Params(trainerId, clientId, readerId = "stranger-9")
        )

        assertTrue(result.isError)
        assertTrue(!repository.getAll().first().isRead)
    }

    // =========================================================================
    // UNREAD COUNT
    // =========================================================================

    @Test
    fun `GetChatUnreadCountUseCase returns the unread messages`() = runBlocking {
        SendChatMessageUseCase(repository)(SendChatMessageUseCase.Params(trainerId, clientId, trainerId, "a"))
        SendChatMessageUseCase(repository)(SendChatMessageUseCase.Params(trainerId, clientId, trainerId, "b"))
        SendChatMessageUseCase(repository)(SendChatMessageUseCase.Params(trainerId, clientId, clientId, "propio"))

        val result = GetChatUnreadCountUseCase(repository)(clientId)

        assertTrue(result.isSuccess)
        assertEquals(2, result.getOrNull())
    }

    @Test
    fun `GetChatUnreadCountUseCase rejects a blank user id`() = runBlocking {
        val result = GetChatUnreadCountUseCase(repository)("   ")

        assertTrue(result.isError)
    }
}
