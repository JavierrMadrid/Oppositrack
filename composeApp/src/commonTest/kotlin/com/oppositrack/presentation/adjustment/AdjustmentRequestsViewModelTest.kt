package com.oppositrack.presentation.adjustment

import com.oppositrack.data.repository.fake.FakeAdjustmentRequestRepository
import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeNotificationRepository
import com.oppositrack.data.repository.fake.FakeOppositionRepository
import com.oppositrack.data.repository.fake.FakeTestResultRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.AdjustmentReason
import com.oppositrack.domain.model.AdjustmentRequest
import com.oppositrack.domain.model.AdjustmentStatus
import com.oppositrack.domain.model.NotificationType
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.adjustment.CancelAdjustmentRequestUseCase
import com.oppositrack.domain.usecase.adjustment.GetAdjustmentsForClientUseCase
import com.oppositrack.domain.usecase.adjustment.GetPendingAdjustmentsWithContextUseCase
import com.oppositrack.domain.usecase.adjustment.ResolveAdjustmentRequestUseCase
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * P-07 · pantalla de solicitudes de ajuste.
 *
 * Cubre la cola del entrenador, el historial del cliente, resolver/descartar
 * con nota, cancelar y los errores de carga y de acción. Todo con fakes
 * in-memory: sin red ni Supabase.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AdjustmentRequestsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var adjustmentRepository: FakeAdjustmentRequestRepository
    private lateinit var notificationRepository: FakeNotificationRepository
    private lateinit var userRepository: FakeUserRepository
    private lateinit var trainingRepository: FakeTrainingRepository
    private lateinit var testResultRepository: FakeTestResultRepository
    private lateinit var oppositionRepository: FakeOppositionRepository

    /** P-11 · reloj fijo: la ventana de 14 días y el examen son deterministas. */
    private val now: Instant = Instant.parse("2026-12-04T12:00:00Z")

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)
        adjustmentRepository = FakeAdjustmentRequestRepository()
        notificationRepository = FakeNotificationRepository()
        userRepository = FakeUserRepository()
        trainingRepository = FakeTrainingRepository()
        testResultRepository = FakeTestResultRepository()
        oppositionRepository = FakeOppositionRepository()

        // Aislar los datos de ejemplo de los fakes usados por el contexto.
        trainingRepository.clear()
        testResultRepository.clear()
        oppositionRepository.reset()
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        adjustmentRepository.clear()
        notificationRepository.clear()
        userRepository.clear()
        trainingRepository.clear()
        testResultRepository.clear()
        oppositionRepository.clear()
    }

    // =========================================================================
    // CARGA
    // =========================================================================

    @Test
    fun `trainer loads only the pending requests addressed to them`() = runTest(dispatcher) {
        seedRequest(id = "req-1", createdAt = now - 1.days)
        seedRequest(id = "req-2", reason = AdjustmentReason.CANT_TODAY, createdAt = now - 2.days)
        seedRequest(id = "req-3", status = AdjustmentStatus.RESOLVED)
        seedRequest(id = "req-4", trainerId = "otro-entrenador")

        val viewModel = createViewModel(TRAINER_ID)
        val state = awaitState(viewModel) { !it.isLoading }

        assertNull(state.error)
        assertEquals(UserRole.TRAINER, state.role)
        assertTrue(state.isTrainer)
        assertFalse(state.isClient)
        assertEquals(listOf("req-1", "req-2"), state.pending.map { it.request.id })
        assertEquals(2, state.pendingCount)
        assertTrue(state.history.isEmpty())
    }

    @Test
    fun `trainer queue carries each client's progress context`() = runTest(dispatcher) {
        // Cliente con examen, entrenamientos y una marca reciente.
        userRepository.addUser(
            userRepository.getAllUsers().first { it.id == CLIENT_ID }
                .copy(examDate = LocalDate(2026, 12, 10))
        )
        seedRequest(id = "req-new", trainingId = "anchor", createdAt = now)
        // Cliente sin examen, entrenamientos ni marcas: contexto todo null.
        seedRequest(
            id = "req-old",
            clientId = "fake-client-1",
            trainingId = null,
            createdAt = now - 1.days
        )

        seedTraining(
            id = "anchor",
            scheduledDate = now,
            status = TrainingStatus.SCHEDULED,
            title = "Series 400 m"
        )
        seedTraining(
            id = "t2",
            scheduledDate = now - 1.days,
            status = TrainingStatus.COMPLETED,
            rpe = 7
        )
        seedTraining(
            id = "t3",
            scheduledDate = now - 2.days,
            status = TrainingStatus.COMPLETED,
            rpe = 8
        )
        seedResult()

        val viewModel = createViewModel(TRAINER_ID)
        val state = awaitState(viewModel) { !it.isLoading }

        assertNull(state.error)
        assertEquals(listOf("req-new", "req-old"), state.pending.map { it.request.id })

        val full = state.pending.first { it.request.id == "req-new" }.context
        assertEquals(67, full.adherencePercent)
        assertEquals(2, full.completedTrainings14d)
        assertEquals(3, full.scheduledTrainings14d)
        assertEquals(7.5, full.averageRpe)
        assertEquals("Flexiones", assertNotNull(full.lastResult).physicalTestName)
        assertEquals(6, full.daysToExam)
        assertEquals("Series 400 m", full.trainingTitle)
        assertEquals(now, full.trainingDate)

        val empty = state.pending.first { it.request.id == "req-old" }.context
        assertNull(empty.adherencePercent)
        assertNull(empty.averageRpe)
        assertNull(empty.lastResult)
        assertNull(empty.daysToExam)
        assertNull(empty.trainingTitle)
        assertNull(empty.trainingDate)
    }

    @Test
    fun `resolve dialog receives the context of the selected request`() = runTest(dispatcher) {
        userRepository.addUser(
            userRepository.getAllUsers().first { it.id == CLIENT_ID }
                .copy(examDate = LocalDate(2026, 12, 10))
        )
        seedRequest(id = "req-1")
        seedTraining(id = "t1", status = TrainingStatus.COMPLETED, rpe = 7)

        val viewModel = createViewModel(TRAINER_ID)
        val loaded = awaitState(viewModel) { !it.isLoading && it.pending.size == 1 }

        viewModel.onEvent(
            AdjustmentRequestsEvent.StartResolve(
                loaded.pending.single(),
                AdjustmentStatus.RESOLVED
            )
        )

        val dialog = assertNotNull(viewModel.state.value.resolveRequest)
        assertEquals(100, dialog.context.adherencePercent)
        assertEquals(7.0, dialog.context.averageRpe)
        assertEquals(6, dialog.context.daysToExam)
    }

    @Test
    fun `client loads their own history in descending order`() = runTest(dispatcher) {
        seedRequest(id = "req-1", clientId = CLIENT_ID, createdAt = now)
        seedRequest(
            id = "req-2",
            clientId = CLIENT_ID,
            status = AdjustmentStatus.RESOLVED,
            resolutionNote = "Lo pasamos al jueves",
            createdAt = now - 1.days,
            resolvedAt = now
        )
        seedRequest(id = "req-3", clientId = "otro-cliente")

        val viewModel = createViewModel(CLIENT_ID)
        val state = awaitState(viewModel) { !it.isLoading }

        assertNull(state.error)
        assertEquals(UserRole.CLIENT, state.role)
        assertTrue(state.isClient)
        assertTrue(state.pending.isEmpty())
        assertEquals(listOf("req-1", "req-2"), state.history.map { it.id })
        assertEquals("Lo pasamos al jueves", state.history[1].resolutionNote)
        assertEquals(AdjustmentStatus.RESOLVED, state.history[1].status)
    }

    @Test
    fun `trainer load failure surfaces the error and keeps the queue empty`() = runTest(dispatcher) {
        adjustmentRepository.failGetPending = IllegalStateException("sin red")

        val viewModel = createViewModel(TRAINER_ID)
        val state = awaitState(viewModel) { !it.isLoading }

        assertNotNull(state.error)
        assertTrue(state.pending.isEmpty())
        assertFalse(state.isEmpty)
    }

    @Test
    fun `client load failure surfaces the error`() = runTest(dispatcher) {
        adjustmentRepository.failGetForClient = IllegalStateException("sin red")

        val viewModel = createViewModel(CLIENT_ID)
        val state = awaitState(viewModel) { !it.isLoading }

        assertNotNull(state.error)
        assertTrue(state.history.isEmpty())
    }

    // =========================================================================
    // ENTRENADOR · RESOLVER / DESCARTAR
    // =========================================================================

    @Test
    fun `resolving removes the request from the queue and notifies the client`() = runTest(dispatcher) {
        seedRequest(id = "req-1")

        val viewModel = createViewModel(TRAINER_ID)
        val loaded = awaitState(viewModel) { !it.isLoading && it.pending.size == 1 }
        val request = loaded.pending.single()

        viewModel.onEvent(
            AdjustmentRequestsEvent.StartResolve(request, AdjustmentStatus.RESOLVED)
        )
        viewModel.onEvent(
            AdjustmentRequestsEvent.ResolutionNoteChanged("Recupera y lo pasamos al jueves")
        )
        viewModel.onEvent(AdjustmentRequestsEvent.ConfirmResolve)

        val state = awaitState(viewModel) { !it.isResponding && it.feedbackMessage != null }

        assertEquals("Solicitud resuelta", state.feedbackMessage)
        assertTrue(state.pending.isEmpty())
        assertNull(state.resolveRequest)
        assertEquals("", state.resolutionNote)

        val stored = adjustmentRepository.getAll().single()
        assertEquals(AdjustmentStatus.RESOLVED, stored.status)
        assertEquals("Recupera y lo pasamos al jueves", stored.resolutionNote)
        assertNotNull(stored.resolvedAt)

        val notification = notificationRepository.getAll().single()
        assertEquals(CLIENT_ID, notification.userId)
        assertEquals(NotificationType.ADJUSTMENT_RESOLVED, notification.type)
    }

    @Test
    fun `dismissing removes the request and reports the discarded state`() = runTest(dispatcher) {
        seedRequest(id = "req-1")

        val viewModel = createViewModel(TRAINER_ID)
        val loaded = awaitState(viewModel) { !it.isLoading && it.pending.size == 1 }

        viewModel.onEvent(
            AdjustmentRequestsEvent.StartResolve(
                loaded.pending.single(),
                AdjustmentStatus.DISMISSED
            )
        )
        viewModel.onEvent(AdjustmentRequestsEvent.ConfirmResolve)

        val state = awaitState(viewModel) { !it.isResponding && it.feedbackMessage != null }

        assertEquals("Solicitud descartada", state.feedbackMessage)
        assertTrue(state.pending.isEmpty())
        assertEquals(
            AdjustmentStatus.DISMISSED,
            adjustmentRepository.getAll().single().status
        )
    }

    @Test
    fun `a failure while responding keeps the dialog open and the request queued`() =
        runTest(dispatcher) {
            adjustmentRepository.failResolve = IllegalStateException("sin red")
            seedRequest(id = "req-1")

            val viewModel = createViewModel(TRAINER_ID)
            val loaded = awaitState(viewModel) { !it.isLoading && it.pending.size == 1 }

            viewModel.onEvent(
                AdjustmentRequestsEvent.StartResolve(
                    loaded.pending.single(),
                    AdjustmentStatus.RESOLVED
                )
            )
            viewModel.onEvent(AdjustmentRequestsEvent.ConfirmResolve)

            val state = awaitState(viewModel) { !it.isResponding && it.resolveError != null }

            assertNotNull(state.resolveRequest)
            assertEquals(1, state.pending.size)
            assertTrue(state.resolveError!!.contains("solicitud"))
            assertEquals(
                AdjustmentStatus.PENDING,
                adjustmentRepository.getAll().single().status
            )
            assertTrue(notificationRepository.getAll().isEmpty())
        }

    @Test
    fun `the resolution note is capped at the use case limit`() = runTest(dispatcher) {
        seedRequest(id = "req-1")

        val viewModel = createViewModel(TRAINER_ID)
        val loaded = awaitState(viewModel) { !it.isLoading && it.pending.size == 1 }

        viewModel.onEvent(
            AdjustmentRequestsEvent.StartResolve(
                loaded.pending.single(),
                AdjustmentStatus.RESOLVED
            )
        )

        val max = AdjustmentRequestsViewModel.MAX_NOTE_LENGTH
        viewModel.onEvent(AdjustmentRequestsEvent.ResolutionNoteChanged("x".repeat(max + 1)))
        assertEquals("", viewModel.state.value.resolutionNote)

        viewModel.onEvent(AdjustmentRequestsEvent.ResolutionNoteChanged("x".repeat(max)))
        assertEquals(max, viewModel.state.value.resolutionNote.length)
    }

    @Test
    fun `dismissing the dialog clears the note and the target`() = runTest(dispatcher) {
        seedRequest(id = "req-1")

        val viewModel = createViewModel(TRAINER_ID)
        val loaded = awaitState(viewModel) { !it.isLoading && it.pending.size == 1 }

        viewModel.onEvent(
            AdjustmentRequestsEvent.StartResolve(
                loaded.pending.single(),
                AdjustmentStatus.RESOLVED
            )
        )
        viewModel.onEvent(AdjustmentRequestsEvent.ResolutionNoteChanged("nota"))
        viewModel.onEvent(AdjustmentRequestsEvent.DismissResolveDialog)

        val state = viewModel.state.value
        assertNull(state.resolveRequest)
        assertNull(state.resolveStatus)
        assertEquals("", state.resolutionNote)
        assertEquals(1, state.pending.size)
    }

    // =========================================================================
    // CLIENTE · CANCELAR
    // =========================================================================

    @Test
    fun `cancelling updates the history entry`() = runTest(dispatcher) {
        seedRequest(id = "req-1", clientId = CLIENT_ID)

        val viewModel = createViewModel(CLIENT_ID)
        val loaded = awaitState(viewModel) { !it.isLoading && it.history.size == 1 }

        viewModel.onEvent(AdjustmentRequestsEvent.StartCancel(loaded.history.single()))
        viewModel.onEvent(AdjustmentRequestsEvent.ConfirmCancel)

        val state = awaitState(viewModel) { !it.isCancelling && it.feedbackMessage != null }

        assertEquals("Solicitud cancelada", state.feedbackMessage)
        assertEquals(AdjustmentStatus.CANCELLED, state.history.single().status)
        assertNull(state.cancelRequest)
        assertEquals(
            AdjustmentStatus.CANCELLED,
            adjustmentRepository.getAll().single().status
        )
    }

    @Test
    fun `a failure cancelling keeps the request pending and reports it`() = runTest(dispatcher) {
        adjustmentRepository.failCancel = IllegalStateException("sin red")
        seedRequest(id = "req-1", clientId = CLIENT_ID)

        val viewModel = createViewModel(CLIENT_ID)
        val loaded = awaitState(viewModel) { !it.isLoading && it.history.size == 1 }

        viewModel.onEvent(AdjustmentRequestsEvent.StartCancel(loaded.history.single()))
        viewModel.onEvent(AdjustmentRequestsEvent.ConfirmCancel)

        val state = awaitState(viewModel) { !it.isCancelling && it.actionError != null }

        assertTrue(state.actionError!!.contains("cancelar"))
        assertEquals(AdjustmentStatus.PENDING, state.history.single().status)
        assertNull(state.cancelRequest)
    }

    @Test
    fun `message shown clears the feedback`() = runTest(dispatcher) {
        seedRequest(id = "req-1", clientId = CLIENT_ID)

        val viewModel = createViewModel(CLIENT_ID)
        val loaded = awaitState(viewModel) { !it.isLoading && it.history.size == 1 }

        viewModel.onEvent(AdjustmentRequestsEvent.StartCancel(loaded.history.single()))
        viewModel.onEvent(AdjustmentRequestsEvent.ConfirmCancel)
        awaitState(viewModel) { it.feedbackMessage != null }

        viewModel.onEvent(AdjustmentRequestsEvent.MessageShown)
        assertNull(viewModel.state.value.feedbackMessage)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun seedRequest(
        id: String,
        clientId: String = CLIENT_ID,
        trainerId: String = TRAINER_ID,
        status: AdjustmentStatus = AdjustmentStatus.PENDING,
        reason: AdjustmentReason = AdjustmentReason.PAIN,
        message: String? = "Me duele la rodilla",
        trainingId: String? = null,
        resolutionNote: String? = null,
        createdAt: Instant = now,
        resolvedAt: Instant? = null
    ) {
        adjustmentRepository.seed(
            AdjustmentRequest(
                id = id,
                clientId = clientId,
                trainerId = trainerId,
                trainingId = trainingId,
                clientName = "Cliente de prueba",
                reason = reason,
                message = message,
                status = status,
                resolutionNote = resolutionNote,
                createdAt = createdAt,
                resolvedAt = resolvedAt
            )
        )
    }

    private fun seedTraining(
        id: String,
        clientId: String = CLIENT_ID,
        scheduledDate: Instant = now,
        status: TrainingStatus = TrainingStatus.COMPLETED,
        rpe: Int? = null,
        title: String = "Sesión $id"
    ) {
        trainingRepository.seed(
            Training(
                id = id,
                clientId = clientId,
                trainerId = TRAINER_ID,
                trainingType = TrainingType.FREE,
                title = title,
                scheduledDate = scheduledDate,
                status = status,
                createdAt = now,
                updatedAt = now,
                rpe = rpe
            )
        )
    }

    private fun seedResult(
        id: String = "result-1",
        clientId: String = CLIENT_ID,
        physicalTestId: String = "fake-physical-test-2",
        value: Double = 45.0,
        passed: Boolean = true,
        recordedDate: Instant = now - 2.days
    ) {
        testResultRepository.seed(
            TestResult(
                id = id,
                clientId = clientId,
                physicalTestId = physicalTestId,
                value = value,
                passed = passed,
                recordedDate = recordedDate,
                createdAt = recordedDate
            )
        )
    }

    private class FixedClock(private val instant: Instant) : Clock {
        override fun now(): Instant = instant
    }

    private fun currentUser(userId: String?): GetCurrentUserUseCase =
        GetCurrentUserUseCase(
            authRepository = FakeAuthRepository(userId),
            userRepository = userRepository
        )

    private fun createViewModel(sessionUserId: String?): AdjustmentRequestsViewModel =
        AdjustmentRequestsViewModel(
            getCurrentUserUseCase = currentUser(sessionUserId),
            getPendingAdjustmentsWithContextUseCase = GetPendingAdjustmentsWithContextUseCase(
                getCurrentUserUseCase = currentUser(sessionUserId),
                adjustmentRequestRepository = adjustmentRepository,
                trainingRepository = trainingRepository,
                testResultRepository = testResultRepository,
                userRepository = userRepository,
                oppositionRepository = oppositionRepository,
                clock = FixedClock(now)
            ),
            getAdjustmentsForClientUseCase = GetAdjustmentsForClientUseCase(
                getCurrentUserUseCase = currentUser(sessionUserId),
                adjustmentRequestRepository = adjustmentRepository
            ),
            resolveAdjustmentRequestUseCase = ResolveAdjustmentRequestUseCase(
                getCurrentUserUseCase = currentUser(sessionUserId),
                adjustmentRequestRepository = adjustmentRepository,
                notificationRepository = notificationRepository
            ),
            cancelAdjustmentRequestUseCase = CancelAdjustmentRequestUseCase(
                getCurrentUserUseCase = currentUser(sessionUserId),
                adjustmentRequestRepository = adjustmentRepository
            )
        )

    private suspend fun awaitState(
        viewModel: AdjustmentRequestsViewModel,
        predicate: (AdjustmentRequestsState) -> Boolean
    ): AdjustmentRequestsState {
        val deadline = TimeSource.Monotonic.markNow() + 5.seconds
        while (TimeSource.Monotonic.markNow() < deadline) {
            val state = viewModel.state.value
            if (predicate(state)) return state
            withContext(Dispatchers.Default) { delay(2) }
        }
        throw AssertionError("Timeout esperando el estado del ViewModel: ${viewModel.state.value}")
    }

    private companion object {
        const val TRAINER_ID = "fake-trainer-1"
        const val CLIENT_ID = "fake-client-2"
    }
}
