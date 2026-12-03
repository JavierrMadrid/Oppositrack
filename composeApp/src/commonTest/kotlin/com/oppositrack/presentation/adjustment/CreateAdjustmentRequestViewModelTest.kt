package com.oppositrack.presentation.adjustment

import com.oppositrack.data.repository.fake.FakeAdjustmentRequestRepository
import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakeNotificationRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.AdjustmentReason
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.adjustment.CreateAdjustmentRequestUseCase
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * P-07 · diálogo "Pedir ajuste" del cliente.
 *
 * Cubre la validación del motivo, el ancla del entrenamiento, el límite del
 * mensaje y el error del caso de uso cuando el cliente no tiene entrenador.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CreateAdjustmentRequestViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var adjustmentRepository: FakeAdjustmentRequestRepository
    private lateinit var notificationRepository: FakeNotificationRepository
    private lateinit var userRepository: FakeUserRepository
    private lateinit var groupRepository: FakeGroupRepository

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)
        adjustmentRepository = FakeAdjustmentRequestRepository()
        notificationRepository = FakeNotificationRepository()
        userRepository = FakeUserRepository()
        groupRepository = FakeGroupRepository()

        // Cliente sin entrenador personal ni grupos.
        userRepository.addUser(
            User(
                id = NO_TRAINER_ID,
                email = "sin.entrenador@test.com",
                name = "Sin Entrenador",
                role = UserRole.CLIENT,
                subscriptionType = SubscriptionType.FREE,
                gender = Gender.FEMALE,
                createdAt = Clock.System.now(),
                updatedAt = Clock.System.now()
            )
        )
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        adjustmentRepository.clear()
        notificationRepository.clear()
        userRepository.clear()
        groupRepository.clear()
    }

    @Test
    fun `submits reason message and training anchor`() = runTest(dispatcher) {
        val viewModel = createViewModel()

        viewModel.onEvent(CreateAdjustmentRequestEvent.SelectReason(AdjustmentReason.PAIN))
        viewModel.onEvent(CreateAdjustmentRequestEvent.MessageChanged("  Me duele la rodilla  "))
        viewModel.onEvent(CreateAdjustmentRequestEvent.Submit)

        val state = awaitState(viewModel) { it.isSent || it.error != null }

        assertTrue(state.isSent)
        assertNull(state.error)
        assertFalse(state.isSending)

        val stored = adjustmentRepository.getAll().single()
        assertEquals(AdjustmentReason.PAIN, stored.reason)
        assertEquals("Me duele la rodilla", stored.message)
        assertEquals(TRAINING_ID, stored.trainingId)
        assertEquals(TRAINER_ID, stored.trainerId)
        assertEquals("fake-client-2", stored.clientId)
        assertEquals(1, notificationRepository.getAll().size)
    }

    @Test
    fun `submitting without a reason is validated inline`() = runTest(dispatcher) {
        val viewModel = createViewModel()

        viewModel.onEvent(CreateAdjustmentRequestEvent.Submit)

        assertEquals("Selecciona un motivo para continuar", viewModel.state.value.error)
        assertTrue(adjustmentRepository.getAll().isEmpty())
    }

    @Test
    fun `a blank message is stored as null`() = runTest(dispatcher) {
        val viewModel = createViewModel()

        viewModel.onEvent(CreateAdjustmentRequestEvent.SelectReason(AdjustmentReason.CANT_TODAY))
        viewModel.onEvent(CreateAdjustmentRequestEvent.MessageChanged("   "))
        viewModel.onEvent(CreateAdjustmentRequestEvent.Submit)

        awaitState(viewModel) { it.isSent || it.error != null }

        assertNull(adjustmentRepository.getAll().single().message)
    }

    @Test
    fun `the message is capped at the use case limit`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        val max = CreateAdjustmentRequestViewModel.MAX_MESSAGE_LENGTH

        viewModel.onEvent(CreateAdjustmentRequestEvent.MessageChanged("x".repeat(max + 1)))
        assertEquals("", viewModel.state.value.message)

        viewModel.onEvent(CreateAdjustmentRequestEvent.MessageChanged("x".repeat(max)))
        assertEquals(max, viewModel.state.value.message.length)
    }

    @Test
    fun `a client without a trainer sees the use case error`() = runTest(dispatcher) {
        val viewModel = createViewModel(sessionUserId = NO_TRAINER_ID)

        viewModel.onEvent(CreateAdjustmentRequestEvent.SelectReason(AdjustmentReason.PAIN))
        viewModel.onEvent(CreateAdjustmentRequestEvent.Submit)

        val state = awaitState(viewModel) { it.error != null }

        assertFalse(state.isSent)
        assertTrue(state.error!!.contains("entrenador"))
        assertTrue(adjustmentRepository.getAll().isEmpty())
    }

    @Test
    fun `repository failures keep the form state and show the message`() = runTest(dispatcher) {
        adjustmentRepository.failCreate = IllegalStateException("sin red")
        val viewModel = createViewModel()

        viewModel.onEvent(CreateAdjustmentRequestEvent.SelectReason(AdjustmentReason.TOO_HARD))
        viewModel.onEvent(CreateAdjustmentRequestEvent.MessageChanged("Me costó mucho"))
        viewModel.onEvent(CreateAdjustmentRequestEvent.Submit)

        val state = awaitState(viewModel) { it.error != null }

        assertFalse(state.isSent)
        assertTrue(state.error!!.isNotEmpty())
        assertEquals(AdjustmentReason.TOO_HARD, state.reason)
        assertEquals("Me costó mucho", state.message)
        assertTrue(adjustmentRepository.getAll().isEmpty())
    }

    @Test
    fun `reset returns the form to its initial state`() = runTest(dispatcher) {
        val viewModel = createViewModel()

        viewModel.onEvent(CreateAdjustmentRequestEvent.SelectReason(AdjustmentReason.DATE_CHANGE))
        viewModel.onEvent(CreateAdjustmentRequestEvent.MessageChanged("Cambio al viernes"))
        viewModel.onEvent(CreateAdjustmentRequestEvent.Reset)

        val state = viewModel.state.value
        assertNull(state.reason)
        assertEquals("", state.message)
        assertFalse(state.isSent)
        assertNull(state.error)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun createViewModel(
        sessionUserId: String? = "fake-client-2"
    ): CreateAdjustmentRequestViewModel = CreateAdjustmentRequestViewModel(
        trainingId = TRAINING_ID,
        createAdjustmentRequestUseCase = CreateAdjustmentRequestUseCase(
            getCurrentUserUseCase = GetCurrentUserUseCase(
                authRepository = FakeAuthRepository(sessionUserId),
                userRepository = userRepository
            ),
            adjustmentRequestRepository = adjustmentRepository,
            notificationRepository = notificationRepository,
            groupRepository = groupRepository
        )
    )

    private suspend fun awaitState(
        viewModel: CreateAdjustmentRequestViewModel,
        predicate: (CreateAdjustmentRequestState) -> Boolean
    ): CreateAdjustmentRequestState {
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
        const val NO_TRAINER_ID = "test-client-sin-entrenador"
        const val TRAINING_ID = "fake-training-1"
    }
}
