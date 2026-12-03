package com.oppositrack.domain

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeAdjustmentRequestRepository
import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakeNotificationRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.AdjustmentReason
import com.oppositrack.domain.model.AdjustmentRequest
import com.oppositrack.domain.model.AdjustmentStatus
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.NotificationType
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.adjustment.CancelAdjustmentRequestUseCase
import com.oppositrack.domain.usecase.adjustment.CreateAdjustmentRequestUseCase
import com.oppositrack.domain.usecase.adjustment.GetAdjustmentsForClientUseCase
import com.oppositrack.domain.usecase.adjustment.GetPendingAdjustmentsForTrainerUseCase
import com.oppositrack.domain.usecase.adjustment.ResolveAdjustmentRequestUseCase
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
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
 * Tests de los casos de uso de solicitudes de ajuste (P-07) con fakes
 * in-memory: sin red ni Supabase.
 */
class AdjustmentRequestUseCaseTest {

    private lateinit var adjustmentRepository: FakeAdjustmentRequestRepository
    private lateinit var notificationRepository: FakeNotificationRepository
    private lateinit var userRepository: FakeUserRepository
    private lateinit var groupRepository: FakeGroupRepository

    private fun currentUser(userId: String?): GetCurrentUserUseCase =
        GetCurrentUserUseCase(
            authRepository = FakeAuthRepository(userId),
            userRepository = userRepository
        )

    private fun createUseCase(sessionUserId: String? = CLIENT_ID): CreateAdjustmentRequestUseCase =
        CreateAdjustmentRequestUseCase(
            getCurrentUserUseCase = currentUser(sessionUserId),
            adjustmentRequestRepository = adjustmentRepository,
            notificationRepository = notificationRepository,
            groupRepository = groupRepository
        )

    private fun pendingUseCase(
        sessionUserId: String? = TRAINER_ID
    ): GetPendingAdjustmentsForTrainerUseCase =
        GetPendingAdjustmentsForTrainerUseCase(
            getCurrentUserUseCase = currentUser(sessionUserId),
            adjustmentRequestRepository = adjustmentRepository
        )

    private fun clientUseCase(
        sessionUserId: String? = CLIENT_ID
    ): GetAdjustmentsForClientUseCase =
        GetAdjustmentsForClientUseCase(
            getCurrentUserUseCase = currentUser(sessionUserId),
            adjustmentRequestRepository = adjustmentRepository
        )

    private fun resolveUseCase(
        sessionUserId: String? = TRAINER_ID
    ): ResolveAdjustmentRequestUseCase =
        ResolveAdjustmentRequestUseCase(
            getCurrentUserUseCase = currentUser(sessionUserId),
            adjustmentRequestRepository = adjustmentRepository,
            notificationRepository = notificationRepository
        )

    private fun cancelUseCase(
        sessionUserId: String? = CLIENT_ID
    ): CancelAdjustmentRequestUseCase =
        CancelAdjustmentRequestUseCase(
            getCurrentUserUseCase = currentUser(sessionUserId),
            adjustmentRequestRepository = adjustmentRepository
        )

    @BeforeTest
    fun setup() {
        adjustmentRepository = FakeAdjustmentRequestRepository()
        notificationRepository = FakeNotificationRepository()
        userRepository = FakeUserRepository()
        groupRepository = FakeGroupRepository()

        userRepository.addUser(clientUser(CLIENT_ID, "Ana", TRAINER_ID))
        userRepository.addUser(clientUser(OTHER_CLIENT_ID, "Luis", TRAINER_ID))
        userRepository.addUser(clientUser(NO_TRAINER_ID, "Sin Entrenador", null))

        // fake-client-1 no tiene entrenador personal, pero sí el grupo
        // fake-group-1, cuyo entrenador es fake-trainer-1.
    }

    @AfterTest
    fun teardown() {
        adjustmentRepository.clear()
        notificationRepository.clear()
        userRepository.clear()
        groupRepository.clear()
    }

    // =========================================================================
    // CREAR
    // =========================================================================

    @Test
    fun createStoresTheRequestAndNotifiesTheTrainer() = runBlocking {
        adjustmentRepository.clientNames[CLIENT_ID] = "Ana"

        val result = createUseCase()(
            CreateAdjustmentRequestUseCase.Params(
                reason = "PAIN",
                message = "  Me duele la rodilla  ",
                trainingId = "training-1"
            )
        )

        assertTrue(result.isSuccess)
        val request = result.getOrNull()!!
        assertEquals(CLIENT_ID, request.clientId)
        assertEquals(TRAINER_ID, request.trainerId)
        assertEquals("training-1", request.trainingId)
        assertEquals(AdjustmentReason.PAIN, request.reason)
        assertEquals("Me duele la rodilla", request.message)
        assertEquals(AdjustmentStatus.PENDING, request.status)
        assertEquals("Ana", request.clientName)
        assertEquals(1, adjustmentRepository.getAll().size)

        val notification = notificationRepository.getAll().single()
        assertEquals(TRAINER_ID, notification.userId)
        assertEquals(NotificationType.ADJUSTMENT_REQUESTED, notification.type)
        assertEquals("Nueva solicitud de ajuste", notification.title)
        assertEquals(request.id, notification.relatedEntityId)
        assertTrue(notification.message.contains("Ana"))
        assertTrue(notification.message.contains("Me duele"))
        assertTrue(notification.message.contains("Me duele la rodilla"))
    }

    @Test
    fun createAcceptsEveryReason() = runBlocking {
        AdjustmentReason.entries.forEach { reason ->
            val result = createUseCase()(
                CreateAdjustmentRequestUseCase.Params(reason = reason.name)
            )
            assertTrue(result.isSuccess, "El motivo $reason debe ser válido")
        }

        assertEquals(AdjustmentReason.entries.size, adjustmentRepository.getAll().size)
    }

    @Test
    fun createRejectsAnUnknownReason() = runBlocking {
        val result = createUseCase()(
            CreateAdjustmentRequestUseCase.Params(reason = "TIRED")
        )

        assertTrue(result.isError)
        assertTrue(adjustmentRepository.getAll().isEmpty())
        assertTrue(notificationRepository.getAll().isEmpty())
    }

    @Test
    fun createRejectsAMessageLongerThan500Characters() = runBlocking {
        val result = createUseCase()(
            CreateAdjustmentRequestUseCase.Params(
                reason = "TOO_HARD",
                message = "x".repeat(CreateAdjustmentRequestUseCase.MAX_MESSAGE_LENGTH + 1)
            )
        )

        assertTrue(result.isError)
        assertTrue(adjustmentRepository.getAll().isEmpty())
    }

    @Test
    fun createTurnsABlankMessageIntoNull() = runBlocking {
        val request = createUseCase()(
            CreateAdjustmentRequestUseCase.Params(reason = "CANT_TODAY", message = "   ")
        ).getOrNull()!!

        assertNull(request.message)
    }

    @Test
    fun createRejectsAClientWithoutTrainer() = runBlocking {
        val result = createUseCase(sessionUserId = NO_TRAINER_ID)(
            CreateAdjustmentRequestUseCase.Params(reason = "PAIN")
        )

        assertTrue(result.isError)
        assertTrue((result as Result.Error).message?.contains("entrenador") == true)
        assertTrue(adjustmentRepository.getAll().isEmpty())
    }

    @Test
    fun createFallsBackToTheGroupTrainer() = runBlocking {
        val result = createUseCase(sessionUserId = GROUP_CLIENT_ID)(
            CreateAdjustmentRequestUseCase.Params(reason = "DATE_CHANGE")
        )

        assertTrue(result.isSuccess)
        assertEquals(TRAINER_ID, result.getOrNull()!!.trainerId)
    }

    @Test
    fun createUsesAnExplicitTrainerOverThePersonalOne() = runBlocking {
        val result = createUseCase()(
            CreateAdjustmentRequestUseCase.Params(
                reason = "INCREASE_LOAD",
                trainerId = OTHER_TRAINER_ID
            )
        )

        assertTrue(result.isSuccess)
        assertEquals(OTHER_TRAINER_ID, result.getOrNull()!!.trainerId)
    }

    @Test
    fun createRejectsATrainerSession() = runBlocking {
        val result = createUseCase(sessionUserId = TRAINER_ID)(
            CreateAdjustmentRequestUseCase.Params(reason = "PAIN")
        )

        assertTrue(result.isError)
        assertTrue(adjustmentRepository.getAll().isEmpty())
    }

    @Test
    fun createRejectsAMissingSession() = runBlocking {
        val result = createUseCase(sessionUserId = null)(
            CreateAdjustmentRequestUseCase.Params(reason = "PAIN")
        )

        assertTrue(result.isError)
        assertTrue(adjustmentRepository.getAll().isEmpty())
    }

    @Test
    fun createPropagatesRepositoryErrors() = runBlocking {
        adjustmentRepository.failCreate = IllegalStateException("fallo simulado")

        val result = createUseCase()(
            CreateAdjustmentRequestUseCase.Params(reason = "PAIN")
        )

        assertTrue(result.isError)
        assertTrue(notificationRepository.getAll().isEmpty())
    }

    // =========================================================================
    // COLA DEL ENTRENADOR
    // =========================================================================

    @Test
    fun pendingQueueContainsOnlyPendingRequestsForTheTrainerNewestFirst() = runBlocking {
        adjustmentRepository.seed(
            request(id = "older", createdAt = "2026-12-04T10:00:00Z")
        )
        adjustmentRepository.seed(
            request(id = "newer", createdAt = "2026-12-04T11:00:00Z")
        )
        adjustmentRepository.seed(
            request(id = "resolved", status = AdjustmentStatus.RESOLVED)
        )
        adjustmentRepository.seed(
            request(id = "other-trainer", trainerId = OTHER_TRAINER_ID)
        )
        adjustmentRepository.seed(
            request(id = "cancelled", status = AdjustmentStatus.CANCELLED)
        )

        val result = pendingUseCase()()

        assertTrue(result.isSuccess)
        val ids = result.getOrNull()!!.map { it.id }
        assertEquals(listOf("newer", "older"), ids)
        assertTrue(result.getOrNull()!!.all { it.status == AdjustmentStatus.PENDING })
    }

    @Test
    fun pendingQueueResolvesClientNames() = runBlocking {
        adjustmentRepository.clientNames[CLIENT_ID] = "Ana"
        adjustmentRepository.seed(request(id = "request-1"))

        val queue = pendingUseCase()().getOrNull()!!

        assertEquals("Ana", queue.single().clientName)
    }

    @Test
    fun pendingQueueRejectsAClientSession() = runBlocking {
        val result = pendingUseCase(sessionUserId = CLIENT_ID)()

        assertTrue(result.isError)
    }

    @Test
    fun pendingQueuePropagatesRepositoryErrors() = runBlocking {
        adjustmentRepository.failGetPending = IllegalStateException("fallo simulado")

        assertTrue(pendingUseCase()().isError)
    }

    // =========================================================================
    // CLIENTE VE SU ESTADO
    // =========================================================================

    @Test
    fun clientSeesOwnHistoryWithStatusAndNotes() = runBlocking {
        adjustmentRepository.seed(
            request(
                id = "oldest",
                status = AdjustmentStatus.DISMISSED,
                createdAt = "2026-12-04T09:00:00Z"
            )
        )
        adjustmentRepository.seed(
            request(
                id = "middle",
                status = AdjustmentStatus.RESOLVED,
                resolutionNote = "Subimos carga la próxima semana",
                createdAt = "2026-12-04T10:00:00Z"
            )
        )
        adjustmentRepository.seed(
            request(id = "newest", createdAt = "2026-12-04T11:00:00Z")
        )
        adjustmentRepository.seed(request(id = "other-client", clientId = OTHER_CLIENT_ID))

        val history = clientUseCase()(GetAdjustmentsForClientUseCase.Params()).getOrNull()!!

        assertEquals(listOf("newest", "middle", "oldest"), history.map { it.id })
        assertEquals(AdjustmentStatus.PENDING, history[0].status)
        assertEquals(AdjustmentStatus.RESOLVED, history[1].status)
        assertEquals("Subimos carga la próxima semana", history[1].resolutionNote)
        assertEquals(AdjustmentStatus.DISMISSED, history[2].status)
    }

    @Test
    fun clientHistoryRespectsTheLimit() = runBlocking {
        repeat(3) { index ->
            adjustmentRepository.seed(
                request(
                    id = "request-" + index,
                    createdAt = "2026-12-04T1" + index + ":00:00Z"
                )
            )
        }

        val history = clientUseCase()(GetAdjustmentsForClientUseCase.Params(limit = 2))
            .getOrNull()!!

        assertEquals(2, history.size)
        assertEquals(listOf("request-2", "request-1"), history.map { it.id })
    }

    @Test
    fun clientHistoryRejectsATrainerSession() = runBlocking {
        assertTrue(clientUseCase(sessionUserId = TRAINER_ID)(
            GetAdjustmentsForClientUseCase.Params()
        ).isError)
    }

    // =========================================================================
    // RESOLVER / DESCARTAR
    // =========================================================================

    @Test
    fun resolveUpdatesTheRequestAndNotifiesTheClient() = runBlocking {
        adjustmentRepository.clientNames[CLIENT_ID] = "Ana"
        adjustmentRepository.seed(request(id = "request-1"))

        val result = resolveUseCase()(
            ResolveAdjustmentRequestUseCase.Params(
                requestId = "request-1",
                status = AdjustmentStatus.RESOLVED,
                resolutionNote = "  Subimos carga  "
            )
        )

        assertTrue(result.isSuccess)
        val resolved = result.getOrNull()!!
        assertEquals(AdjustmentStatus.RESOLVED, resolved.status)
        assertEquals("Subimos carga", resolved.resolutionNote)
        assertNotNull(resolved.resolvedAt)

        val notification = notificationRepository.getAll().single()
        assertEquals(CLIENT_ID, notification.userId)
        assertEquals(NotificationType.ADJUSTMENT_RESOLVED, notification.type)
        assertEquals("Tu entrenador ha respondido a tu solicitud", notification.title)
        assertEquals("request-1", notification.relatedEntityId)
        assertEquals("Subimos carga", notification.message)
    }

    @Test
    fun dismissWithoutNoteUsesAGenericMessage() = runBlocking {
        adjustmentRepository.seed(request(id = "request-1"))

        val result = resolveUseCase()(
            ResolveAdjustmentRequestUseCase.Params(
                requestId = "request-1",
                status = AdjustmentStatus.DISMISSED
            )
        )

        assertTrue(result.isSuccess)
        assertEquals(AdjustmentStatus.DISMISSED, result.getOrNull()!!.status)
        assertNull(result.getOrNull()!!.resolutionNote)
        assertTrue(notificationRepository.getAll().single().message.contains("descartado"))
    }

    @Test
    fun resolveRejectsPendingOrCancelledStatus() = runBlocking {
        adjustmentRepository.seed(request(id = "request-1"))

        listOf(AdjustmentStatus.PENDING, AdjustmentStatus.CANCELLED).forEach { status ->
            val result = resolveUseCase()(
                ResolveAdjustmentRequestUseCase.Params(
                    requestId = "request-1",
                    status = status
                )
            )
            assertTrue(result.isError, "El estado $status no debe resolver")
        }

        assertEquals(AdjustmentStatus.PENDING, adjustmentRepository.getAll().single().status)
        assertTrue(notificationRepository.getAll().isEmpty())
    }

    @Test
    fun resolveRejectsANoteLongerThan500Characters() = runBlocking {
        adjustmentRepository.seed(request(id = "request-1"))

        val result = resolveUseCase()(
            ResolveAdjustmentRequestUseCase.Params(
                requestId = "request-1",
                status = AdjustmentStatus.RESOLVED,
                resolutionNote = "x".repeat(ResolveAdjustmentRequestUseCase.MAX_NOTE_LENGTH + 1)
            )
        )

        assertTrue(result.isError)
        assertEquals(AdjustmentStatus.PENDING, adjustmentRepository.getAll().single().status)
        assertTrue(notificationRepository.getAll().isEmpty())
    }

    @Test
    fun resolveRejectsAClientSession() = runBlocking {
        adjustmentRepository.seed(request(id = "request-1"))

        val result = resolveUseCase(sessionUserId = CLIENT_ID)(
            ResolveAdjustmentRequestUseCase.Params(
                requestId = "request-1",
                status = AdjustmentStatus.RESOLVED
            )
        )

        assertTrue(result.isError)
        assertTrue(notificationRepository.getAll().isEmpty())
    }

    @Test
    fun resolveRejectsABlankRequestId() = runBlocking {
        val result = resolveUseCase()(
            ResolveAdjustmentRequestUseCase.Params(
                requestId = "   ",
                status = AdjustmentStatus.RESOLVED
            )
        )

        assertTrue(result.isError)
    }

    @Test
    fun resolvePropagatesRepositoryErrors() = runBlocking {
        adjustmentRepository.seed(request(id = "request-1"))
        adjustmentRepository.failResolve = IllegalStateException("fallo simulado")

        assertTrue(resolveUseCase()(
            ResolveAdjustmentRequestUseCase.Params(
                requestId = "request-1",
                status = AdjustmentStatus.RESOLVED
            )
        ).isError)
        assertTrue(notificationRepository.getAll().isEmpty())
    }

    // =========================================================================
    // CANCELACIÓN
    // =========================================================================

    @Test
    fun clientCancelsOwnPendingRequest() = runBlocking {
        adjustmentRepository.seed(request(id = "request-1"))

        val result = cancelUseCase()(CancelAdjustmentRequestUseCase.Params("request-1"))

        assertTrue(result.isSuccess)
        assertEquals(AdjustmentStatus.CANCELLED, result.getOrNull()!!.status)
        assertNotNull(result.getOrNull()!!.resolvedAt)
        assertTrue(notificationRepository.getAll().isEmpty())
    }

    @Test
    fun clientCannotCancelAnotherClientsRequest() = runBlocking {
        adjustmentRepository.seed(request(id = "request-1", clientId = OTHER_CLIENT_ID))

        val result = cancelUseCase()(CancelAdjustmentRequestUseCase.Params("request-1"))

        assertTrue(result.isError)
        assertEquals(AdjustmentStatus.PENDING, adjustmentRepository.getAll().single().status)
    }

    @Test
    fun clientCannotCancelAnAlreadyResolvedRequest() = runBlocking {
        adjustmentRepository.seed(
            request(id = "request-1", status = AdjustmentStatus.RESOLVED)
        )

        val result = cancelUseCase()(CancelAdjustmentRequestUseCase.Params("request-1"))

        assertTrue(result.isError)
        assertEquals(AdjustmentStatus.RESOLVED, adjustmentRepository.getAll().single().status)
    }

    @Test
    fun cancelRejectsABlankRequestId() = runBlocking {
        assertTrue(cancelUseCase()(CancelAdjustmentRequestUseCase.Params(" ")).isError)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun request(
        id: String,
        clientId: String = CLIENT_ID,
        trainerId: String = TRAINER_ID,
        status: AdjustmentStatus = AdjustmentStatus.PENDING,
        createdAt: String = "2026-12-04T10:00:00Z",
        reason: AdjustmentReason = AdjustmentReason.PAIN,
        message: String? = null,
        resolutionNote: String? = null
    ): AdjustmentRequest = AdjustmentRequest(
        id = id,
        clientId = clientId,
        trainerId = trainerId,
        trainingId = null,
        clientName = adjustmentRepository.clientNames[clientId],
        reason = reason,
        message = message,
        status = status,
        resolutionNote = resolutionNote,
        createdAt = Instant.parse(createdAt),
        resolvedAt = if (status == AdjustmentStatus.PENDING) null else Instant.parse(createdAt)
    )

    private fun clientUser(id: String, name: String, trainerId: String?): User {
        val now = Clock.System.now()
        return User(
            id = id,
            email = id + "@test.com",
            name = name,
            role = UserRole.CLIENT,
            subscriptionType = SubscriptionType.FREE,
            gender = Gender.MALE,
            trainerId = trainerId,
            createdAt = now,
            updatedAt = now
        )
    }

    private companion object {
        const val CLIENT_ID = "adjust-client-1"
        const val OTHER_CLIENT_ID = "adjust-client-2"
        const val NO_TRAINER_ID = "adjust-client-no-trainer"
        const val GROUP_CLIENT_ID = "fake-client-1"
        const val TRAINER_ID = "fake-trainer-1"
        const val OTHER_TRAINER_ID = "other-trainer-1"
    }
}
