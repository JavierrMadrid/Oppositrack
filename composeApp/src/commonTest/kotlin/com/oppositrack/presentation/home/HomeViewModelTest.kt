package com.oppositrack.presentation.home

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeCommentRepository
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakeOppositionRepository
import com.oppositrack.data.repository.fake.FakePinnedMessageRepository
import com.oppositrack.data.repository.fake.FakeTestResultRepository
import com.oppositrack.data.repository.fake.FakeTrainingPlanRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.data.repository.fake.FakeWeeklyReviewRepository
import com.oppositrack.domain.model.FeedbackAnchorType
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.domain.model.PlanStatus
import com.oppositrack.domain.model.PlanWeek
import com.oppositrack.domain.model.PlanWeekTemplate
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.TrainingBlock
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.opposition.GetOppositionByIdUseCase
import com.oppositrack.domain.usecase.pinned.GetPinnedMessagesForClientUseCase
import com.oppositrack.domain.usecase.plan.GetPublishedPlanForClientUseCase
import com.oppositrack.domain.usecase.training.CompleteTrainingUseCase
import com.oppositrack.domain.usecase.training.GetMyTrainingsUseCase
import com.oppositrack.domain.usecase.training.GetRecentTrainerFeedbackUseCase
import com.oppositrack.domain.usecase.training.UpdateTrainingFeedbackUseCase
import com.oppositrack.domain.usecase.weeklyreview.GetWeekReviewUseCase
import com.oppositrack.domain.util.currentWeekStart
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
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
import kotlinx.datetime.LocalDate

/**
 * P-05 · aviso de revisión semanal en el Inicio del cliente.
 *
 * Solo se comprueba lo que pinta la pantalla: si hay revisión de la semana en
 * curso, Inicio la expone en el estado; si no, `weekReview` es null.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var reviewRepository: FakeWeeklyReviewRepository
    private lateinit var userRepository: FakeUserRepository
    private lateinit var trainingRepository: FakeTrainingRepository
    private lateinit var oppositionRepository: FakeOppositionRepository
    private lateinit var commentRepository: FakeCommentRepository
    private lateinit var groupRepository: FakeGroupRepository
    private lateinit var pinnedRepository: FakePinnedMessageRepository
    private lateinit var planRepository: FakeTrainingPlanRepository

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)
        reviewRepository = FakeWeeklyReviewRepository()
        userRepository = FakeUserRepository()
        trainingRepository = FakeTrainingRepository()
        oppositionRepository = FakeOppositionRepository()
        commentRepository = FakeCommentRepository()
        groupRepository = FakeGroupRepository()
        pinnedRepository = FakePinnedMessageRepository(groupRepository)
        pinnedRepository.currentTrainerId = TRAINER_ID
        pinnedRepository.trainerNames[TRAINER_ID] = "Test Trainer"
        planRepository = FakeTrainingPlanRepository()
    }

    @AfterTest
    fun tearDown() = runBlocking {
        // Las cargas y los observadores del ViewModel corren fuera del runTest.
        // Se les da un margen para que terminen antes de quitar Dispatchers.Main;
        // si no, una continuación tardía intenta despachar sobre Main ya
        // reseteado y hace fallar el test de forma intermitente.
        withContext(Dispatchers.Default) { delay(30) }
        dispatcher.scheduler.advanceUntilIdle()
        Dispatchers.resetMain()
        reviewRepository.clear()
        userRepository.clear()
        commentRepository.clear()
        groupRepository.clear()
        pinnedRepository.clear()
        planRepository.clear()
    }

    @Test
    fun `shows the review when the trainer already reviewed this week`() = runTest(dispatcher) {
        val seeded = seedReview()

        val viewModel = createViewModel()
        // Se espera también a que termine la carga inicial completa: así no
        // queda ninguna corrutina viva al resetear el dispatcher del test.
        val state = awaitState(viewModel) { !it.isLoading && it.weekReview != null }

        assertEquals(currentWeekStart(), state.weekReview?.weekStart)
        assertEquals(seeded.reviewedAt, state.weekReview?.reviewedAt)
    }

    @Test
    fun `keeps the banner hidden when the week is not reviewed`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoading }

        assertNull(state.weekReview)
    }

    @Test
    fun `refreshing on return to home picks up a new review`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoading }
        assertNull(viewModel.state.value.weekReview)

        seedReview()
        viewModel.onEvent(HomeEvent.RefreshWeekReview)

        val state = awaitState(viewModel) { it.weekReview != null }
        assertNotNull(state.weekReview)
    }

    // =========================================================================
    // P-06 · FEED DE FEEDBACK DEL ENTRENADOR
    // =========================================================================

    @Test
    fun `shows the trainer feedback with the anchor resolved`() = runTest(dispatcher) {
        seedFeedback()

        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoading && it.recentFeedback.size == 2 }

        val latest = state.recentFeedback.first()
        assertEquals(FeedbackAnchorType.TEST_RESULT, latest.anchorType)
        assertEquals("Press banca · 45 reps", latest.anchorLabel)

        val previous = state.recentFeedback.last()
        assertEquals(FeedbackAnchorType.TRAINING, previous.anchorType)
        assertEquals("Fuerza de piernas", previous.anchorLabel)
        assertEquals("fake-training-1", previous.anchorId)
    }

    // =========================================================================
    // P-08 · MENSAJE FIJADO EN INICIO
    // =========================================================================

    @Test
    fun `shows the direct pinned message and the group one`() = runTest(dispatcher) {
        seedPinned(direct = true)
        seedPinned(direct = false)

        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoading && it.pinnedMessages.size == 2 }

        assertEquals("Mensaje directo del entrenador", state.directPinnedMessage?.content)
        assertEquals(1, state.groupPinnedMessages.size)
        assertEquals(GROUP_ID, state.groupPinnedMessages.first().groupId)
        assertEquals("Test Trainer", state.directPinnedMessage?.trainerName)
    }

    @Test
    fun `hides the pinned section when the client has none`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoading && !it.isLoadingPinned }

        assertTrue(state.pinnedMessages.isEmpty())
        assertNull(state.directPinnedMessage)
        assertTrue(state.groupPinnedMessages.isEmpty())
        assertNull(state.pinnedError)
    }

    @Test
    fun `a pinned load error leaves the section hidden`() = runTest(dispatcher) {
        pinnedRepository.failGet = IllegalStateException("fallo simulado")

        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoading && it.pinnedError != null }

        assertTrue(state.pinnedMessages.isEmpty())
        assertNull(state.directPinnedMessage)
        assertTrue(state.groupPinnedMessages.isEmpty())
    }

    @Test
    fun `refreshing on return to home picks up a new pinned message`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoading && !it.isLoadingPinned }
        assertTrue(viewModel.state.value.pinnedMessages.isEmpty())

        seedPinned(direct = true)
        viewModel.onEvent(HomeEvent.RefreshPinned)

        val state = awaitState(viewModel) { it.directPinnedMessage != null }
        assertEquals("Mensaje directo del entrenador", state.directPinnedMessage?.content)
    }

    @Test
    fun `does not show feedback when there is none`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoading }

        assertTrue(state.recentFeedback.isEmpty())
    }

    @Test
    fun `refreshing on return to home picks up new feedback`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoading }
        assertTrue(viewModel.state.value.recentFeedback.isEmpty())

        seedFeedback()
        viewModel.onEvent(HomeEvent.RefreshFeedback)

        val state = awaitState(viewModel) { it.recentFeedback.isNotEmpty() }
        assertEquals(2, state.recentFeedback.size)
    }

    @Test
    fun `a failing feedback request does not break home`() = runTest(dispatcher) {
        commentRepository.failRecentFeedback = true

        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoading }
        // El feed corre fuera del reloj virtual: se le da un margen real.
        withContext(Dispatchers.Default) { delay(50) }

        val state = viewModel.state.value
        assertTrue(state.recentFeedback.isEmpty())
        assertNull(state.error)
    }

    // =========================================================================
    // P-10 · PLAN PUBLICADO
    // =========================================================================

    @Test
    fun `shows the current week of the published plan`() = runTest(dispatcher) {
        // El plan empezó hace dos semanas: hoy cae en la semana 3.
        seedPublishedPlan(start = plusDays(currentWeekStart(), -14))

        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoading && it.clientPlan != null }

        val progress = assertNotNull(state.clientPlan)
        assertEquals(ClientPlanPhase.ACTIVE, progress.phase)
        assertEquals(3, progress.weekNumber)
        assertEquals(4, progress.totalWeeks)
        assertEquals(3, progress.sessionsThisWeek)
        assertEquals("Marta Ruiz", progress.trainerName)
        assertNull(state.error)
    }

    @Test
    fun `hides the card when there is no published plan`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoading }

        assertNull(state.clientPlan)
        assertNull(state.error)
    }

    @Test
    fun `hides the card while the plan is still a draft`() = runTest(dispatcher) {
        seedPublishedPlan(status = PlanStatus.DRAFT)

        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoading }

        assertNull(state.clientPlan)
    }

    @Test
    fun `shows when the plan starts when today is before the start`() = runTest(dispatcher) {
        seedPublishedPlan(start = plusDays(currentWeekStart(), 7))

        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoading && it.clientPlan != null }

        val progress = assertNotNull(state.clientPlan)
        assertEquals(ClientPlanPhase.NOT_STARTED, progress.phase)
        assertNull(progress.weekNumber)
        assertNull(progress.currentWeek)
    }

    @Test
    fun `marks the plan as finished after the exam date`() = runTest(dispatcher) {
        seedPublishedPlan(
            start = plusDays(currentWeekStart(), -28),
            examDate = plusDays(currentWeekStart(), -1)
        )

        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoading && it.clientPlan != null }

        val progress = assertNotNull(state.clientPlan)
        assertEquals(ClientPlanPhase.FINISHED, progress.phase)
        assertNull(progress.currentWeek)
        assertNull(state.error)
    }

    @Test
    fun `a published plan load error leaves the card hidden and home usable`() =
        runTest(dispatcher) {
            planRepository.failGetPublished = IllegalStateException("sin red")

            val viewModel = createViewModel()
            val state = awaitState(viewModel) { !it.isLoading }

            assertNull(state.clientPlan)
            assertNull(state.error)
            assertTrue(state.racha.isNotEmpty())
        }

    @Test
    fun `refreshing on return to home picks up a newly published plan`() =
        runTest(dispatcher) {
            val viewModel = createViewModel()
            awaitState(viewModel) { !it.isLoading }
            assertNull(viewModel.state.value.clientPlan)

            seedPublishedPlan()
            viewModel.onEvent(HomeEvent.RefreshPublishedPlan)

            val state = awaitState(viewModel) { it.clientPlan != null }
            assertEquals(ClientPlanPhase.ACTIVE, state.clientPlan?.phase)
        }

    /** P-10 · siembra un plan con semanas contiguas y 3 plantillas por semana. */
    private fun seedPublishedPlan(
        status: PlanStatus = PlanStatus.PUBLISHED,
        start: LocalDate = currentWeekStart(),
        examDate: LocalDate = plusDays(currentWeekStart(), 27),
        totalWeeks: Int = 4
    ) {
        planRepository.trainerNames[TRAINER_ID] = "Marta Ruiz"
        planRepository.seed(
            TrainingPlan(
                id = "plan-1",
                clientId = CLIENT_ID,
                trainerId = TRAINER_ID,
                name = "Plan de prueba",
                examDate = examDate,
                startDate = start,
                totalWeeks = totalWeeks,
                status = status,
                weeks = (1..totalWeeks).map { number ->
                    val weekId = "week-$number"
                    PlanWeek(
                        id = weekId,
                        planId = "plan-1",
                        weekNumber = number,
                        weekStart = plusDays(start, 7L * (number - 1)),
                        block = TrainingBlock.BASE,
                        focus = "Foco de la semana $number",
                        templates = (0 until 3).map { index ->
                            PlanWeekTemplate(
                                id = "$weekId-template-$index",
                                planWeekId = weekId,
                                templateId = "template-$index",
                                sortOrder = index
                            )
                        }
                    )
                }
            )
        )
    }

    private fun plusDays(date: LocalDate, days: Long): LocalDate =
        LocalDate.fromEpochDays(date.toEpochDays() + days)

    /** Feedback de entrenador anclado a una sesión y a una marca. */
    private fun seedFeedback() {
        val now = Clock.System.now()
        commentRepository.seedTraining("fake-training-1", "Fuerza de piernas")
        commentRepository.seedResult(
            id = "fake-result-3",
            testName = "Press banca",
            value = 45.0,
            unit = TestUnit.REPETITIONS
        )
        commentRepository.seedComment(
            authorId = TRAINER_ID,
            content = "Cuida la técnica en la última serie",
            createdAt = now - 2.days,
            trainingId = "fake-training-1"
        )
        commentRepository.seedComment(
            authorId = TRAINER_ID,
            content = "Marca sólida, sigue así",
            createdAt = now - 1.days,
            testResultId = "fake-result-3"
        )
    }

    /** P-08 · siembra un fijado directo o uno del grupo por defecto del cliente. */
    private fun seedPinned(direct: Boolean) {
        val now = Clock.System.now()
        pinnedRepository.seed(
            if (direct) {
                PinnedMessage(
                    id = "pinned-direct",
                    trainerId = TRAINER_ID,
                    clientId = CLIENT_ID,
                    content = "Mensaje directo del entrenador",
                    createdAt = now,
                    updatedAt = now,
                    trainerName = "Test Trainer"
                )
            } else {
                PinnedMessage(
                    id = "pinned-group",
                    trainerId = TRAINER_ID,
                    groupId = GROUP_ID,
                    content = "Mensaje para todo el grupo",
                    createdAt = now,
                    updatedAt = now,
                    trainerName = "Test Trainer"
                )
            }
        )
    }

    private fun seedReview() = runBlocking {
        reviewRepository.markReviewed(
            clientId = CLIENT_ID,
            trainerId = TRAINER_ID,
            weekStart = currentWeekStart(),
            notes = null
        ).getOrNull()!!
    }

    private fun createViewModel() = HomeViewModel(
        getCurrentUserUseCase = GetCurrentUserUseCase(
            authRepository = FakeAuthRepository(CLIENT_ID),
            userRepository = userRepository
        ),
        getMyTrainingsUseCase = GetMyTrainingsUseCase(trainingRepository),
        getOppositionByIdUseCase = GetOppositionByIdUseCase(oppositionRepository),
        completeTrainingUseCase = CompleteTrainingUseCase(
            trainingRepository = trainingRepository,
            testResultRepository = FakeTestResultRepository()
        ),
        updateTrainingFeedbackUseCase = UpdateTrainingFeedbackUseCase(trainingRepository),
        userRepository = userRepository,
        trainingRepository = trainingRepository,
        oppositionRepository = oppositionRepository,
        getWeekReviewUseCase = GetWeekReviewUseCase(reviewRepository),
        getRecentTrainerFeedbackUseCase = GetRecentTrainerFeedbackUseCase(commentRepository),
        getPinnedMessagesForClientUseCase = GetPinnedMessagesForClientUseCase(
            getCurrentUserUseCase = GetCurrentUserUseCase(
                authRepository = FakeAuthRepository(CLIENT_ID),
                userRepository = userRepository
            ),
            pinnedMessageRepository = pinnedRepository
        ),
        getPublishedPlanForClientUseCase = GetPublishedPlanForClientUseCase(
            getCurrentUserUseCase = GetCurrentUserUseCase(
                authRepository = FakeAuthRepository(CLIENT_ID),
                userRepository = userRepository
            ),
            trainingPlanRepository = planRepository
        )
    )

    private suspend fun awaitState(
        viewModel: HomeViewModel,
        predicate: (HomeState) -> Boolean
    ): HomeState {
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
