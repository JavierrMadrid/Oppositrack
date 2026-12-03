package com.oppositrack.data.repository

import com.oppositrack.data.repository.fake.FakeChatRepository
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tests del contrato de FakeChatRepository (F-16).
 */
class ChatRepositoryFakeTest {

    private lateinit var repository: FakeChatRepository

    @BeforeTest
    fun setup() {
        repository = FakeChatRepository()
    }

    @AfterTest
    fun teardown() {
        repository.clear()
    }

    @Test
    fun `sendMessage stores the message in the conversation`() = runBlocking {
        val result = repository.sendMessage(
            trainerId = "trainer-1",
            clientId = "client-1",
            senderId = "client-1",
            content = "Hola, profe"
        )

        assertTrue(result.isSuccess)
        val message = result.getOrNull()!!
        assertEquals("trainer-1", message.trainerId)
        assertEquals("client-1", message.clientId)
        assertEquals("client-1", message.senderId)
        assertEquals("Hola, profe", message.content)
        assertEquals(null, message.readAt)
        assertEquals(1, repository.getAll().size)
    }

    @Test
    fun `getMessages returns only the thread in chronological order`() = runBlocking {
        repository.sendMessage("trainer-1", "client-1", "client-1", "primero")
        repository.sendMessage("trainer-1", "client-1", "trainer-1", "segundo")
        repository.sendMessage("trainer-2", "client-1", "trainer-2", "otra conversación")
        repository.sendMessage("trainer-1", "client-2", "client-2", "otro cliente")

        val thread = repository.getMessages("trainer-1", "client-1").getOrNull()!!

        assertEquals(listOf("primero", "segundo"), thread.map { it.content })
    }

    @Test
    fun `getMessages respects the limit`() = runBlocking {
        repeat(5) { index ->
            repository.sendMessage("trainer-1", "client-1", "client-1", "msg-$index")
        }

        val thread = repository.getMessages("trainer-1", "client-1", limit = 3).getOrNull()!!

        assertEquals(3, thread.size)
    }

    @Test
    fun `markConversationRead marks only the other participant messages`() = runBlocking {
        repository.sendMessage("trainer-1", "client-1", "trainer-1", "del entrenador")
        repository.sendMessage("trainer-1", "client-1", "client-1", "del cliente")

        repository.markConversationRead("trainer-1", "client-1", readerId = "client-1")

        val thread = repository.getMessages("trainer-1", "client-1").getOrNull()!!
        val fromTrainer = thread.first { it.senderId == "trainer-1" }
        val fromClient = thread.first { it.senderId == "client-1" }

        assertTrue(fromTrainer.isRead, "El cliente debe marcar como leído lo del entrenador")
        assertTrue(!fromClient.isRead, "El cliente no puede marcar sus propios mensajes")
    }

    @Test
    fun `markConversationRead does not touch other conversations`() = runBlocking {
        repository.sendMessage("trainer-1", "client-1", "trainer-1", "conversación propia")
        repository.sendMessage("trainer-1", "client-2", "trainer-1", "otro cliente")
        repository.sendMessage("trainer-2", "client-1", "trainer-2", "otro entrenador")

        repository.markConversationRead("trainer-1", "client-1", readerId = "client-1")

        val otherClient = repository.getMessages("trainer-1", "client-2").getOrNull()!!.first()
        val otherTrainer = repository.getMessages("trainer-2", "client-1").getOrNull()!!.first()

        assertTrue(!otherClient.isRead)
        assertTrue(!otherTrainer.isRead)
    }

    @Test
    fun `getUnreadCount counts both roles and ignores own or read messages`() = runBlocking {
        // El cliente recibe 2 del entrenador y escribe 1 propio.
        repository.sendMessage("trainer-1", "client-1", "trainer-1", "a")
        repository.sendMessage("trainer-1", "client-1", "trainer-1", "b")
        repository.sendMessage("trainer-1", "client-1", "client-1", "propio")
        // El entrenador recibe 2 del cliente en esta conversación.
        repository.sendMessage("trainer-1", "client-1", "client-1", "para el entrenador")
        // Y 1 más en otra conversación.
        repository.sendMessage("trainer-1", "client-2", "client-2", "otro cliente")

        assertEquals(3, repository.getUnreadCount("trainer-1").getOrNull())
        assertEquals(2, repository.getUnreadCount("client-1").getOrNull())

        repository.markConversationRead("trainer-1", "client-1", readerId = "client-1")

        // El entrenador sigue teniendo los mismos pendientes: el cliente solo
        // puede marcar los mensajes ajenos, no los que él mismo escribió.
        assertEquals(3, repository.getUnreadCount("trainer-1").getOrNull())
        assertEquals(0, repository.getUnreadCount("client-1").getOrNull())
    }

    @Test
    fun `getUnreadCount is zero for a user without conversations`() = runBlocking {
        repository.sendMessage("trainer-1", "client-1", "trainer-1", "hola")

        assertEquals(0, repository.getUnreadCount("client-9").getOrNull())
    }
}
