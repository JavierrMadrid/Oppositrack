package com.oppositrack.presentation.trainer.clientdetail

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakeTestResultRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.data.repository.fake.FakeWeeklyReviewRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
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

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)
        reviewRepository = FakeWeeklyReviewRepository()
        userRepository = FakeUserRepository()
        trainingRepository = FakeTrainingRepository()
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        reviewRepository.clear()
        userRepository.clear()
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

    private fun createViewModel(): ClientDetailViewModel = ClientDetailViewModel(
        clientId = CLIENT_ID,
        getClientDetailUseCase = GetClientDetailUseCase(
            userRepository = userRepository,
            trainingRepository = trainingRepository,
            testResultRepository = FakeTestResultRepository(),
            groupRepository = FakeGroupRepository()
        ),
        removeClientUseCase = RemoveClientUseCase(
            userRepository = userRepository,
            trainingRepository = trainingRepository
        ),
        getWeekReviewUseCase = GetWeekReviewUseCase(reviewRepository),
        markWeekReviewedUseCase = MarkWeekReviewedUseCase(
            getCurrentUserUseCase = GetCurrentUserUseCase(
                authRepository = FakeAuthRepository(TRAINER_ID),
                userRepository = userRepository
            ),
            weeklyReviewRepository = reviewRepository
        ),
        unmarkWeekReviewedUseCase = UnmarkWeekReviewedUseCase(reviewRepository)
    )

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
    }
}
