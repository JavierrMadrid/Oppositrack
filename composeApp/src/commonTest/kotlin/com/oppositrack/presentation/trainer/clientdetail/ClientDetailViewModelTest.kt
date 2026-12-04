package com.oppositrack.presentation.trainer.clientdetail

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakePinnedMessageRepository
import com.oppositrack.data.repository.fake.FakeTestResultRepository
import com.oppositrack.data.repository.fake.FakeTrainingPlanRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.data.repository.fake.FakeWeeklyReviewRepository
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.pinned.GetPinnedMessagesForTrainerClientUseCase
import com.oppositrack.domain.usecase.pinned.PinClientMessageUseCase
import com.oppositrack.domain.usecase.pinned.UnpinMessageUseCase
import com.oppositrack.domain.usecase.plan.GetActivePlanUseCase
import com.oppositrack.domain.usecase.trainer.GetClientDetailUseCase
import com.oppositrack.domain.usecase.trainer.RemoveClientUseCase
import com.oppositrack.domain.usecase.weeklyreview.GetWeekReviewUseCase
import com.oppositrack.domain.usecase.weeklyreview.MarkWeekReviewedUseCase
import com.oppositrack.domain.usecase.weeklyreview.UnmarkWeekReviewedUseCase
import com.oppositrack.domain.util.currentWeekStart
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * P-05 · estado de revisión semanal en la ficha del cliente (vista entrenador).
 *
 * Los casos de uso cambian a [Dispatchers.Default], así que los tests esperan
 * al estado con [awaitState] en lugar de depender solo del reloj virtual.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ClientDetailViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var reviewRepository: FakeWeeklyReviewRepository
    private lateinit var userRepository: FakeUserRepository
    private lateinit var trainingRepository: FakeTrainingRepository
    private lateinit var groupRepository: FakeGroupRepository
    private lateinit var pinnedRepository: FakePinnedMessageRepository

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)
        reviewRepository = FakeWeeklyReviewRepository()
        userRepository = FakeUserRepository()
        trainingRepository = FakeTrainingRepository()
        groupRepository = FakeGroupRepository()
        pinnedRepository = FakePinnedMessageRepository(groupRepository)
        pinnedRepository.currentTrainerId = TRAINER_ID
        pinnedRepository.trainerNames[TRAINER_ID] = "Test Trainer"
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        reviewRepository.clear()
        userRepository.clear()
        groupRepository.clear()
        pinnedRepository.clear()
    }

    @Test
    fun `loads the review of the current week`() = runTest(dispatcher) {
        seedReview()

        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoadingReview }

        assertTrue(state.isWeekReviewed)
        assertEquals(CLIENT_ID, state.weekReview?.clientId)
        assertEquals(currentWeekStart(), state.weekReview?.weekStart)
        assertNull(state.reviewError)
    }

    @Test
    fun `starts unreviewed when the week has no row`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoadingReview }

        assertFalse(state.isWeekReviewed)
        assertNull(state.weekReview)
        assertEquals(currentWeekStart(), state.weekStart)
    }

    @Test
    fun `marking the week stores it and refreshes the card`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingReview }

        viewModel.onEvent(ClientDetailEvent.MarkWeekReviewed)
        val state = awaitState(viewModel) { !it.isSavingReview && it.isWeekReviewed }

        val review = state.weekReview
        assertNotNull(review)
        assertEquals(1, reviewRepository.getAll().size)
        assertEquals(TRAINER_ID, review.trainerId)
        assertNull(state.reviewError)
    }

    @Test
    fun `unmark asks for confirmation and removes the review`() = runTest(dispatcher) {
        seedReview()
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingReview && it.isWeekReviewed }

        viewModel.onEvent(ClientDetailEvent.RequestUnmarkReview)
        assertTrue(viewModel.state.value.showUnmarkReviewDialog)

        viewModel.onEvent(ClientDetailEvent.ConfirmUnmarkReview)
        val state = awaitState(viewModel) { !it.isSavingReview && !it.isWeekReviewed }

        assertFalse(state.showUnmarkReviewDialog)
        assertNull(state.weekReview)
        assertTrue(reviewRepository.getAll().isEmpty())
    }

    @Test
    fun `dismissing the confirmation keeps the review`() = runTest(dispatcher) {
        seedReview()
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingReview && it.isWeekReviewed }

        viewModel.onEvent(ClientDetailEvent.RequestUnmarkReview)
        viewModel.onEvent(ClientDetailEvent.DismissUnmarkReview)

        val state = viewModel.state.value
        assertFalse(state.showUnmarkReviewDialog)
        assertTrue(state.isWeekReviewed)
        assertEquals(1, reviewRepository.getAll().size)
    }

    @Test
    fun `load error is shown inside the card`() = runTest(dispatcher) {
        reviewRepository.failGet = IllegalStateException("fallo simulado")

        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoadingReview }

        assertNotNull(state.reviewError)
        assertNull(state.weekReview)
    }

    @Test
    fun `retry recovers the card after a load error`() = runTest(dispatcher) {
        reviewRepository.failGet = IllegalStateException("fallo simulado")
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingReview && it.reviewError != null }

        reviewRepository.failGet = null
        seedReview()
        viewModel.onEvent(ClientDetailEvent.RefreshWeekReview)

        val state = awaitState(viewModel) { it.isLoadingReview.not() && it.isWeekReviewed }
        assertNull(state.reviewError)
        assertTrue(state.isWeekReviewed)
    }

    @Test
    fun `mark error keeps the week pending and shows a message`() = runTest(dispatcher) {
        reviewRepository.failMark = IllegalStateException("fallo simulado")

        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingReview }

        viewModel.onEvent(ClientDetailEvent.MarkWeekReviewed)
        val state = awaitState(viewModel) { !it.isSavingReview && it.reviewError != null }

        assertFalse(state.isWeekReviewed)
        assertNotNull(state.reviewError)
    }

    // =========================================================================
    // P-08 · MENSAJE FIJADO
    // =========================================================================

    @Test
    fun `loads the direct pinned message and the group ones`() = runTest(dispatcher) {
        seedPinned(clientId = CLIENT_ID, content = "Mensaje directo")
        seedPinned(groupId = GROUP_ID, content = "Mensaje del grupo")

        val viewModel = createViewModel()
        val state = awaitState(viewModel) {
            !it.isLoadingPinned && it.pinnedMessages.size == 2
        }

        assertEquals("Mensaje directo", state.directPinnedMessage?.content)
        assertEquals(1, state.groupPinnedMessages.size)
        assertEquals(GROUP_ID, state.groupPinnedMessages.first().groupId)
        assertNull(state.pinnedError)
    }

    @Test
    fun `pins a message when the client has none`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingPinned }

        viewModel.onEvent(ClientDetailEvent.OpenPinDialog)
        assertTrue(viewModel.state.value.showPinDialog)

        viewModel.onEvent(ClientDetailEvent.SavePinned("Nuevo mensaje"))
        val state = awaitState(viewModel) {
            !it.isSavingPinned && it.directPinnedMessage != null
        }

        assertFalse(state.showPinDialog)
        assertEquals("Nuevo mensaje", state.directPinnedMessage?.content)
        assertEquals(1, pinnedRepository.getAll().size)
        assertEquals(CLIENT_ID, pinnedRepository.getAll().first().clientId)
    }

    @Test
    fun `editing replaces the existing direct pinned message`() = runTest(dispatcher) {
        seedPinned(clientId = CLIENT_ID, content = "Mensaje antiguo")
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingPinned && it.directPinnedMessage != null }

        viewModel.onEvent(ClientDetailEvent.OpenPinDialog)
        viewModel.onEvent(ClientDetailEvent.SavePinned("Mensaje actualizado"))

        val state = awaitState(viewModel) {
            !it.isSavingPinned && it.directPinnedMessage?.content == "Mensaje actualizado"
        }

        assertFalse(state.showPinDialog)
        assertEquals(1, pinnedRepository.getAll().size)
        assertEquals("Mensaje actualizado", pinnedRepository.getAll().first().content)
    }

    @Test
    fun `unpin asks for confirmation and removes the message`() = runTest(dispatcher) {
        seedPinned(clientId = CLIENT_ID, content = "Mensaje directo")
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingPinned && it.directPinnedMessage != null }

        viewModel.onEvent(ClientDetailEvent.RequestUnpinPinned)
        assertTrue(viewModel.state.value.showUnpinPinnedDialog)

        viewModel.onEvent(ClientDetailEvent.ConfirmUnpinPinned)
        val state = awaitState(viewModel) {
            !it.isSavingPinned && it.directPinnedMessage == null
        }

        assertFalse(state.showUnpinPinnedDialog)
        assertTrue(pinnedRepository.getAll().isEmpty())
    }

    @Test
    fun `empty content is rejected without saving`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingPinned }

        viewModel.onEvent(ClientDetailEvent.OpenPinDialog)
        viewModel.onEvent(ClientDetailEvent.SavePinned("   "))

        val state = awaitState(viewModel) { it.pinDialogError != null }

        assertTrue(state.showPinDialog)
        assertTrue(state.pinDialogError!!.contains("vacío"))
        assertTrue(pinnedRepository.getAll().isEmpty())
    }

    @Test
    fun `content over 500 characters is rejected without saving`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoadingPinned }

        viewModel.onEvent(ClientDetailEvent.OpenPinDialog)
        viewModel.onEvent(ClientDetailEvent.SavePinned("x".repeat(501)))

        val state = awaitState(viewModel) { it.pinDialogError != null }

        assertTrue(state.showPinDialog)
        assertTrue(state.pinDialogError!!.contains("500"))
        assertTrue(pinnedRepository.getAll().isEmpty())
    }

    @Test
    fun `pinned load error is shown in the card`() = runTest(dispatcher) {
        pinnedRepository.failGet = IllegalStateException("fallo simulado")

        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoadingPinned && it.pinnedError != null }

        assertNull(state.directPinnedMessage)
        assertTrue(state.pinnedMessages.isEmpty())
    }

    private fun seedPinned(
        clientId: String? = null,
        groupId: String? = null,
        content: String
    ) {
        val now = Clock.System.now()
        pinnedRepository.seed(
            PinnedMessage(
                id = "pinned-" + (clientId ?: groupId),
                trainerId = TRAINER_ID,
                clientId = clientId,
                groupId = groupId,
                content = content,
                createdAt = now,
                updatedAt = now,
                trainerName = "Test Trainer"
            )
        )
    }

    private fun seedReview() {
        runBlocking {
            reviewRepository.markReviewed(
                clientId = CLIENT_ID,
                trainerId = TRAINER_ID,
                weekStart = currentWeekStart(),
                notes = null
            )
        }
    }

    private fun createViewModel(): ClientDetailViewModel {
        val currentUser = GetCurrentUserUseCase(
            authRepository = FakeAuthRepository(TRAINER_ID),
            userRepository = userRepository
        )
        return ClientDetailViewModel(
            clientId = CLIENT_ID,
            getClientDetailUseCase = GetClientDetailUseCase(
                userRepository = userRepository,
                trainingRepository = trainingRepository,
                testResultRepository = FakeTestResultRepository(),
                groupRepository = groupRepository
            ),
            removeClientUseCase = RemoveClientUseCase(
                userRepository = userRepository,
                trainingRepository = trainingRepository
            ),
            getWeekReviewUseCase = GetWeekReviewUseCase(reviewRepository),
            markWeekReviewedUseCase = MarkWeekReviewedUseCase(
                getCurrentUserUseCase = currentUser,
                weeklyReviewRepository = reviewRepository
            ),
            unmarkWeekReviewedUseCase = UnmarkWeekReviewedUseCase(reviewRepository),
            // P-08 · mensaje fijado
            getPinnedMessagesForTrainerClientUseCase =
                GetPinnedMessagesForTrainerClientUseCase(
                    getCurrentUserUseCase = currentUser,
                    pinnedMessageRepository = pinnedRepository
                ),
            pinClientMessageUseCase = PinClientMessageUseCase(
                getCurrentUserUseCase = currentUser,
                pinnedMessageRepository = pinnedRepository
            ),
            unpinMessageUseCase = UnpinMessageUseCase(
                getCurrentUserUseCase = currentUser,
                pinnedMessageRepository = pinnedRepository
            ),
            getActivePlanUseCase = GetActivePlanUseCase(FakeTrainingPlanRepository())
        )
    }

    /**
     * Espera a que el ViewModel llegue al estado esperado. Los casos de uso
     * corren en [Dispatchers.Default], fuera del reloj virtual del test, así
     * que se alterna una espera real corta con la lectura del [StateFlow].
     */
    private suspend fun awaitState(
        viewModel: ClientDetailViewModel,
        predicate: (ClientDetailState) -> Boolean
    ): ClientDetailState {
        val deadline = TimeSource.Monotonic.markNow() + 5.seconds
        while (TimeSource.Monotonic.markNow() < deadline) {
            val state = viewModel.state.value
            if (predicate(state)) return state
            withContext(Dispatchers.Default) { delay(2) }
        }
        throw AssertionError("Timeout esperando el estado del ViewModel: ${viewModel.state.value}")
    }

    private companion object {
        const val CLIENT_ID = "fake-client-1"
        const val TRAINER_ID = "fake-trainer-1"
        const val GROUP_ID = "fake-group-1"
    }
}
