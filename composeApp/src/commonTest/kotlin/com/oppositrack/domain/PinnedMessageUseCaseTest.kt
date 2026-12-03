package com.oppositrack.domain

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakePinnedMessageRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.pinned.GetPinnedMessageForGroupUseCase
import com.oppositrack.domain.usecase.pinned.GetPinnedMessagesForClientUseCase
import com.oppositrack.domain.usecase.pinned.GetPinnedMessagesForTrainerClientUseCase
import com.oppositrack.domain.usecase.pinned.PinClientMessageUseCase
import com.oppositrack.domain.usecase.pinned.PinGroupMessageUseCase
import com.oppositrack.domain.usecase.pinned.UnpinMessageUseCase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking

/**
 * Tests de los casos de uso del mensaje fijado (P-08) con fakes in-memory:
 * sin red ni Supabase. La autorización de RLS no es testeable aquí; se valida
 * la sesión y se comprueba el contrato de reemplazo y lectura.
 */
class PinnedMessageUseCaseTest {

    private lateinit var pinnedRepository: FakePinnedMessageRepository
    private lateinit var groupRepository: FakeGroupRepository
    private lateinit var userRepository: FakeUserRepository

    private fun currentUser(userId: String?): GetCurrentUserUseCase =
        GetCurrentUserUseCase(
            authRepository = FakeAuthRepository(userId),
            userRepository = userRepository
        )

    private fun getForClientUseCase(
        sessionUserId: String? = GROUP_CLIENT_ID
    ): GetPinnedMessagesForClientUseCase =
        GetPinnedMessagesForClientUseCase(
            getCurrentUserUseCase = currentUser(sessionUserId),
            pinnedMessageRepository = pinnedRepository
        )

    private fun getForTrainerClientUseCase(
        sessionUserId: String? = TRAINER_ID
    ): GetPinnedMessagesForTrainerClientUseCase =
        GetPinnedMessagesForTrainerClientUseCase(
            getCurrentUserUseCase = currentUser(sessionUserId),
            pinnedMessageRepository = pinnedRepository
        )

    private fun getForGroupUseCase(
        sessionUserId: String? = TRAINER_ID
    ): GetPinnedMessageForGroupUseCase =
        GetPinnedMessageForGroupUseCase(
            getCurrentUserUseCase = currentUser(sessionUserId),
            pinnedMessageRepository = pinnedRepository
        )

    private fun pinClientUseCase(
        sessionUserId: String? = TRAINER_ID
    ): PinClientMessageUseCase =
        PinClientMessageUseCase(
            getCurrentUserUseCase = currentUser(sessionUserId),
            pinnedMessageRepository = pinnedRepository
        )

    private fun pinGroupUseCase(
        sessionUserId: String? = TRAINER_ID
    ): PinGroupMessageUseCase =
        PinGroupMessageUseCase(
            getCurrentUserUseCase = currentUser(sessionUserId),
            pinnedMessageRepository = pinnedRepository
        )

    private fun unpinUseCase(
        sessionUserId: String? = TRAINER_ID
    ): UnpinMessageUseCase =
        UnpinMessageUseCase(
            getCurrentUserUseCase = currentUser(sessionUserId),
            pinnedMessageRepository = pinnedRepository
        )

    @BeforeTest
    fun setup() {
        groupRepository = FakeGroupRepository()
        pinnedRepository = FakePinnedMessageRepository(groupRepository)
        pinnedRepository.trainerNames[TRAINER_ID] = "Marta"
        userRepository = FakeUserRepository()
        userRepository.addUser(user(CLIENT_ID, "Ana", UserRole.CLIENT))
        userRepository.addUser(user(OTHER_CLIENT_ID, "Luis", UserRole.CLIENT))
        // fake-client-1 ya existe en FakeUserRepository y es miembro ACTIVE de
        // fake-group-1 (FakeGroupRepository); su entrenador es fake-trainer-1.
    }

    @AfterTest
    fun teardown() {
        pinnedRepository.clear()
        groupRepository.clear()
        userRepository.clear()
    }

    // =========================================================================
    // FIJAR CLIENTE
    // =========================================================================

    @Test
    fun pinClientStoresTrimmedContent() = runBlocking {
        val result = pinClientUseCase()(
            PinClientMessageUseCase.Params(
                clientId = CLIENT_ID,
                content = "  Entrena suave hoy  "
            )
        )

        assertTrue(result.isSuccess)
        val pinned = result.getOrNull()!!
        assertEquals(CLIENT_ID, pinned.clientId)
        assertNull(pinned.groupId)
        assertEquals(TRAINER_ID, pinned.trainerId)
        assertEquals("Entrena suave hoy", pinned.content)
        assertEquals("Marta", pinned.trainerName)
        assertEquals(1, pinnedRepository.getAll().size)
    }

    @Test
    fun pinClientReplacesThePreviousPinnedMessage() = runBlocking {
        val first = pinClientUseCase()(
            PinClientMessageUseCase.Params(CLIENT_ID, "Primer mensaje")
        ).getOrNull()!!

        val second = pinClientUseCase()(
            PinClientMessageUseCase.Params(CLIENT_ID, "Segundo mensaje")
        ).getOrNull()!!

        assertEquals(1, pinnedRepository.getAll().size)
        assertEquals(first.id, second.id)
        assertEquals("Segundo mensaje", pinnedRepository.getAll().single().content)
        assertEquals(first.createdAt, pinnedRepository.getAll().single().createdAt)
    }

    @Test
    fun pinClientRejectsABlankContent() = runBlocking {
        val result = pinClientUseCase()(
            PinClientMessageUseCase.Params(CLIENT_ID, "   ")
        )

        assertTrue(result.isError)
        assertTrue(pinnedRepository.getAll().isEmpty())
    }

    @Test
    fun pinClientRejectsTooLongContent() = runBlocking {
        val result = pinClientUseCase()(
            PinClientMessageUseCase.Params(
                CLIENT_ID,
                "x".repeat(PinnedMessage.MAX_CONTENT_LENGTH + 1)
            )
        )

        assertTrue(result.isError)
        assertTrue(pinnedRepository.getAll().isEmpty())
    }

    @Test
    fun pinClientRejectsAClientSession() = runBlocking {
        val result = pinClientUseCase(sessionUserId = CLIENT_ID)(
            PinClientMessageUseCase.Params(CLIENT_ID, "Mensaje")
        )

        assertTrue(result.isError)
        assertTrue(pinnedRepository.getAll().isEmpty())
    }

    @Test
    fun pinClientRejectsAnEmptyClientId() = runBlocking {
        val result = pinClientUseCase()(
            PinClientMessageUseCase.Params("   ", "Mensaje")
        )

        assertTrue(result.isError)
        assertTrue(pinnedRepository.getAll().isEmpty())
    }

    @Test
    fun pinClientRejectsPinningYourself() = runBlocking {
        val result = pinClientUseCase()(
            PinClientMessageUseCase.Params(TRAINER_ID, "Mensaje")
        )

        assertTrue(result.isError)
        assertTrue(pinnedRepository.getAll().isEmpty())
    }

    @Test
    fun pinClientRejectsAMissingSession() = runBlocking {
        val result = pinClientUseCase(sessionUserId = null)(
            PinClientMessageUseCase.Params(CLIENT_ID, "Mensaje")
        )

        assertTrue(result.isError)
        assertTrue(pinnedRepository.getAll().isEmpty())
    }

    @Test
    fun pinClientPropagatesRepositoryErrors() = runBlocking {
        pinnedRepository.failPin = IllegalStateException("fallo simulado")

        val result = pinClientUseCase()(
            PinClientMessageUseCase.Params(CLIENT_ID, "Mensaje")
        )

        assertTrue(result.isError)
        assertTrue(pinnedRepository.getAll().isEmpty())
    }

    // =========================================================================
    // FIJAR GRUPO
    // =========================================================================

    @Test
    fun pinGroupStoresTheMessage() = runBlocking {
        val result = pinGroupUseCase()(
            PinGroupMessageUseCase.Params(GROUP_ID, "Hoy entrenamos todos juntos")
        )

        assertTrue(result.isSuccess)
        val pinned = result.getOrNull()!!
        assertNull(pinned.clientId)
        assertEquals(GROUP_ID, pinned.groupId)
        assertEquals(TRAINER_ID, pinned.trainerId)
        assertEquals("Hoy entrenamos todos juntos", pinned.content)
    }

    @Test
    fun pinGroupReplacesThePreviousPinnedMessage() = runBlocking {
        val first = pinGroupUseCase()(
            PinGroupMessageUseCase.Params(GROUP_ID, "Primero")
        ).getOrNull()!!

        val second = pinGroupUseCase()(
            PinGroupMessageUseCase.Params(GROUP_ID, "Segundo")
        ).getOrNull()!!

        assertEquals(1, pinnedRepository.getAll().size)
        assertEquals(first.id, second.id)
        assertEquals("Segundo", pinnedRepository.getAll().single().content)
    }

    @Test
    fun pinGroupRejectsAnEmptyGroupId() = runBlocking {
        val result = pinGroupUseCase()(
            PinGroupMessageUseCase.Params("  ", "Mensaje")
        )

        assertTrue(result.isError)
        assertTrue(pinnedRepository.getAll().isEmpty())
    }

    @Test
    fun pinGroupRejectsAClientSession() = runBlocking {
        val result = pinGroupUseCase(sessionUserId = CLIENT_ID)(
            PinGroupMessageUseCase.Params(GROUP_ID, "Mensaje")
        )

        assertTrue(result.isError)
        assertTrue(pinnedRepository.getAll().isEmpty())
    }

    // =========================================================================
    // LEER COMO CLIENTE
    // =========================================================================

    @Test
    fun clientSeesDirectAndGroupMessagesNewestFirst() = runBlocking {
        pinnedRepository.seed(
            pinned(
                id = "direct",
                clientId = GROUP_CLIENT_ID,
                updatedAt = "2026-12-04T10:00:00Z"
            )
        )
        pinnedRepository.seed(
            pinned(
                id = "group",
                groupId = GROUP_ID,
                updatedAt = "2026-12-04T11:00:00Z"
            )
        )
        pinnedRepository.seed(
            pinned(
                id = "other-client",
                clientId = OTHER_CLIENT_ID,
                updatedAt = "2026-12-04T12:00:00Z"
            )
        )

        val result = getForClientUseCase()()

        assertTrue(result.isSuccess)
        val messages = result.getOrNull()!!
        assertEquals(listOf("group", "direct"), messages.map { it.id })
        assertTrue(messages.all { it.trainerName == "Marta" })
    }

    @Test
    fun clientSeesOnlyGroupMessagesWhenThereIsNoDirectPinned() = runBlocking {
        pinnedRepository.seed(pinned(id = "group", groupId = GROUP_ID))

        val messages = getForClientUseCase()().getOrNull()!!

        assertEquals(listOf("group"), messages.map { it.id })
    }

    @Test
    fun getForClientRejectsATrainerSession() = runBlocking {
        val result = getForClientUseCase(sessionUserId = TRAINER_ID)()

        assertTrue(result.isError)
    }

    @Test
    fun getForClientRejectsAMissingSession() = runBlocking {
        assertTrue(getForClientUseCase(sessionUserId = null)().isError)
    }

    @Test
    fun getForClientPropagatesRepositoryErrors() = runBlocking {
        pinnedRepository.failGet = IllegalStateException("fallo simulado")

        assertTrue(getForClientUseCase()().isError)
    }

    // =========================================================================
    // LEER COMO ENTRENADOR
    // =========================================================================

    @Test
    fun trainerSeesTheClientDirectAndGroupMessages() = runBlocking {
        pinnedRepository.seed(pinned(id = "direct", clientId = GROUP_CLIENT_ID))
        pinnedRepository.seed(pinned(id = "group", groupId = GROUP_ID))

        val result = getForTrainerClientUseCase()(
            GetPinnedMessagesForTrainerClientUseCase.Params(GROUP_CLIENT_ID)
        )

        assertTrue(result.isSuccess)
        assertEquals(listOf("direct", "group"), result.getOrNull()!!.map { it.id })
    }

    @Test
    fun getForTrainerClientRejectsABlankClientId() = runBlocking {
        val result = getForTrainerClientUseCase()(
            GetPinnedMessagesForTrainerClientUseCase.Params("  ")
        )

        assertTrue(result.isError)
    }

    @Test
    fun getForTrainerClientRejectsAClientSession() = runBlocking {
        val result = getForTrainerClientUseCase(sessionUserId = CLIENT_ID)(
            GetPinnedMessagesForTrainerClientUseCase.Params(CLIENT_ID)
        )

        assertTrue(result.isError)
    }

    // =========================================================================
    // DETALLE DE GRUPO
    // =========================================================================

    @Test
    fun groupPinnedMessageIsReturnedForTheTrainer() = runBlocking {
        pinnedRepository.seed(
            pinned(
                id = "group",
                groupId = GROUP_ID,
                content = "Mañana simulacro a las 9:00"
            )
        )

        val result = getForGroupUseCase()(
            GetPinnedMessageForGroupUseCase.Params(GROUP_ID)
        )

        assertTrue(result.isSuccess)
        val message = result.getOrNull()
        assertNotNull(message)
        assertEquals("group", message.id)
        assertEquals(GROUP_ID, message.groupId)
        assertNull(message.clientId)
        assertEquals("Mañana simulacro a las 9:00", message.content)
        assertEquals("Marta", message.trainerName)
    }

    @Test
    fun groupWithoutPinnedMessageReturnsNull() = runBlocking {
        pinnedRepository.seed(pinned(id = "direct", clientId = CLIENT_ID))

        val result = getForGroupUseCase()(
            GetPinnedMessageForGroupUseCase.Params(GROUP_ID)
        )

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull())
    }

    @Test
    fun getForGroupRejectsABlankGroupId() = runBlocking {
        val result = getForGroupUseCase()(
            GetPinnedMessageForGroupUseCase.Params("   ")
        )

        assertTrue(result.isError)
    }

    @Test
    fun getForGroupRejectsAClientSession() = runBlocking {
        val result = getForGroupUseCase(sessionUserId = CLIENT_ID)(
            GetPinnedMessageForGroupUseCase.Params(GROUP_ID)
        )

        assertTrue(result.isError)
    }

    @Test
    fun getForGroupRejectsAMissingSession() = runBlocking {
        val result = getForGroupUseCase(sessionUserId = null)(
            GetPinnedMessageForGroupUseCase.Params(GROUP_ID)
        )

        assertTrue(result.isError)
    }

    @Test
    fun getForGroupPropagatesRepositoryErrors() = runBlocking {
        pinnedRepository.failGet = IllegalStateException("fallo simulado")

        val result = getForGroupUseCase()(
            GetPinnedMessageForGroupUseCase.Params(GROUP_ID)
        )

        assertTrue(result.isError)
    }

    // =========================================================================
    // QUITAR
    // =========================================================================

    @Test
    fun unpinRemovesThePinnedMessage() = runBlocking {
        pinnedRepository.seed(pinned(id = "direct", clientId = CLIENT_ID))

        val result = unpinUseCase()(UnpinMessageUseCase.Params("direct"))

        assertTrue(result.isSuccess)
        assertTrue(pinnedRepository.getAll().isEmpty())
    }

    @Test
    fun unpinRejectsAClientSession() = runBlocking {
        pinnedRepository.seed(pinned(id = "direct", clientId = CLIENT_ID))

        val result = unpinUseCase(sessionUserId = CLIENT_ID)(
            UnpinMessageUseCase.Params("direct")
        )

        assertTrue(result.isError)
        assertEquals(1, pinnedRepository.getAll().size)
    }

    @Test
    fun unpinRejectsABlankId() = runBlocking {
        assertTrue(unpinUseCase()(UnpinMessageUseCase.Params(" ")).isError)
    }

    @Test
    fun unpinPropagatesRepositoryErrors() = runBlocking {
        pinnedRepository.seed(pinned(id = "direct", clientId = CLIENT_ID))
        pinnedRepository.failUnpin = IllegalStateException("fallo simulado")

        assertTrue(unpinUseCase()(UnpinMessageUseCase.Params("direct")).isError)
        assertEquals(1, pinnedRepository.getAll().size)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun pinned(
        id: String,
        clientId: String? = null,
        groupId: String? = null,
        trainerId: String = TRAINER_ID,
        content: String = "Mensaje fijado",
        updatedAt: String = "2026-12-04T10:00:00Z"
    ): PinnedMessage = PinnedMessage(
        id = id,
        trainerId = trainerId,
        clientId = clientId,
        groupId = groupId,
        content = content,
        createdAt = Instant.parse("2026-12-04T09:00:00Z"),
        updatedAt = Instant.parse(updatedAt)
    )

    private fun user(id: String, name: String, role: UserRole): User {
        val now = Clock.System.now()
        return User(
            id = id,
            email = id + "@test.com",
            name = name,
            role = role,
            subscriptionType = if (role == UserRole.TRAINER) {
                SubscriptionType.TRAINER_PRO
            } else {
                SubscriptionType.FREE
            },
            trainerId = if (role == UserRole.CLIENT) TRAINER_ID else null,
            createdAt = now,
            updatedAt = now
        )
    }

    private companion object {
        const val CLIENT_ID = "pinned-client-1"
        const val OTHER_CLIENT_ID = "pinned-client-2"
        const val GROUP_CLIENT_ID = "fake-client-1"
        const val GROUP_ID = "fake-group-1"
        const val TRAINER_ID = "fake-trainer-1"
    }
}
