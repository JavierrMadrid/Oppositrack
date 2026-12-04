package com.oppositrack.presentation.trainer.plan

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakeTrainingPlanRepository
import com.oppositrack.data.repository.fake.FakeTrainingTemplateRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.PlanStatus
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.plan.GeneratePlanDraftUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE
import com.oppositrack.domain.util.currentWeekStart
import com.oppositrack.domain.util.weekStartOf
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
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
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * P-09 · diálogo "Generar plan". Cubre la precarga del examen, la generación
 * con duración automática y manual, los límites, el examen pasado y el plan
 * ya existente.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GeneratePlanViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var planRepository: FakeTrainingPlanRepository
    private lateinit var templateRepository: FakeTrainingTemplateRepository
    private lateinit var userRepository: FakeUserRepository
    private lateinit var groupRepository: FakeGroupRepository

    private val start: LocalDate = currentWeekStart()
    private val today: LocalDate
        get() = Clock.System.now().toLocalDateTime(APP_TIME_ZONE).date

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)
        planRepository = FakeTrainingPlanRepository()
        templateRepository = FakeTrainingTemplateRepository()
        userRepository = FakeUserRepository()
        groupRepository = FakeGroupRepository()
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        planRepository.clear()
        templateRepository.clear()
        userRepository.clear()
        groupRepository.clear()
    }

    @Test
    fun `prefills the exam date from the client profile`() {
        val exam = plusDays(start, 40)
        val state = createViewModel(initialExamDate = exam.toString()).state.value

        assertEquals(exam, state.examDate)
        assertEquals(start, state.startDate)
        assertTrue(state.autoWeeks)
        assertEquals(6, state.computedWeeks)
        assertEquals(6, state.effectiveWeeks)
    }

    @Test
    fun `generates a draft with automatic duration`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        val exam = plusDays(start, 40)

        viewModel.onEvent(GeneratePlanEvent.SelectExamDate(exam))
        viewModel.onEvent(GeneratePlanEvent.Submit)

        val state = awaitState(viewModel) { it.generatedPlan != null || it.error != null }

        assertNull(state.error)
        val generated = assertNotNull(state.generatedPlan)
        assertEquals(PlanStatus.DRAFT, generated.status)
        assertEquals(6, generated.totalWeeks)
        assertEquals(6, generated.weeks.size)
        assertEquals(1, planRepository.getAll().size)
    }

    @Test
    fun `a past exam date is rejected before generating`() = runTest(dispatcher) {
        val viewModel = createViewModel()

        viewModel.onEvent(GeneratePlanEvent.SelectExamDate(plusDays(today, -1)))
        viewModel.onEvent(GeneratePlanEvent.Submit)

        val state = awaitState(viewModel) { it.error != null }

        assertTrue(state.error!!.contains("pasado"))
        assertNull(state.generatedPlan)
        assertTrue(planRepository.getAll().isEmpty())
    }

    @Test
    fun `an exam date not after the start is rejected`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        val futureStart = plusDays(today, 30)
        val examBeforeStart = plusDays(today, 10)

        viewModel.onEvent(GeneratePlanEvent.SelectStartDate(futureStart))
        viewModel.onEvent(GeneratePlanEvent.SelectExamDate(examBeforeStart))
        viewModel.onEvent(GeneratePlanEvent.Submit)

        val state = awaitState(viewModel) { it.error != null }

        assertTrue(state.error!!.contains("posterior al inicio"))
        assertTrue(planRepository.getAll().isEmpty())
    }

    @Test
    fun `an existing active plan surfaces the use case error`() = runTest(dispatcher) {
        planRepository.seed(
            TrainingPlan(
                id = "existing-plan",
                clientId = CLIENT_ID,
                trainerId = TRAINER_ID,
                name = "Plan existente",
                examDate = plusDays(start, 40),
                startDate = start,
                totalWeeks = 4
            )
        )

        val viewModel = createViewModel()
        viewModel.onEvent(GeneratePlanEvent.SelectExamDate(plusDays(start, 40)))
        viewModel.onEvent(GeneratePlanEvent.Submit)

        val state = awaitState(viewModel) { it.error != null }

        assertTrue(state.error!!.contains("plan activo"))
        assertNull(state.generatedPlan)
        assertEquals(1, planRepository.getAll().size)
    }

    @Test
    fun `manual duration is clamped to the allowed range`() = runTest(dispatcher) {
        val viewModel = createViewModel()

        viewModel.onEvent(GeneratePlanEvent.SetAutoWeeks(false))
        viewModel.onEvent(GeneratePlanEvent.ChangeWeeks(30))
        assertEquals(GeneratePlanViewModel.MAX_WEEKS, viewModel.state.value.totalWeeks)

        viewModel.onEvent(GeneratePlanEvent.ChangeWeeks(1))
        assertEquals(GeneratePlanViewModel.MIN_WEEKS, viewModel.state.value.totalWeeks)

        viewModel.onEvent(GeneratePlanEvent.ChangeWeeks(10))
        viewModel.onEvent(GeneratePlanEvent.SelectExamDate(plusDays(start, 200)))
        viewModel.onEvent(GeneratePlanEvent.Submit)

        val state = awaitState(viewModel) { it.generatedPlan != null || it.error != null }
        assertNull(state.error)
        assertEquals(10, state.generatedPlan?.totalWeeks)
    }

    @Test
    fun `sessions per week are clamped between 1 and 7`() {
        val viewModel = createViewModel()

        viewModel.onEvent(GeneratePlanEvent.ChangeSessionsPerWeek(0))
        assertEquals(1, viewModel.state.value.sessionsPerWeek)

        viewModel.onEvent(GeneratePlanEvent.ChangeSessionsPerWeek(9))
        assertEquals(7, viewModel.state.value.sessionsPerWeek)
    }

    @Test
    fun `changing the start snaps it to Monday`() {
        val viewModel = createViewModel()
        val chosen = plusDays(today, 3)

        viewModel.onEvent(GeneratePlanEvent.SelectStartDate(chosen))

        assertEquals(weekStartOf(chosen), viewModel.state.value.startDate)
    }

    @Test
    fun `an invalid profile exam date is ignored`() {
        val state = createViewModel(initialExamDate = "no-es-una-fecha").state.value

        assertNull(state.examDate)
        assertEquals(GeneratePlanViewModel.DEFAULT_WEEKS, state.totalWeeks)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun createViewModel(initialExamDate: String? = null): GeneratePlanViewModel =
        GeneratePlanViewModel(
            clientId = CLIENT_ID,
            initialExamDate = initialExamDate,
            generatePlanDraftUseCase = GeneratePlanDraftUseCase(
                getCurrentUserUseCase = GetCurrentUserUseCase(
                    authRepository = FakeAuthRepository(TRAINER_ID),
                    userRepository = userRepository
                ),
                trainingPlanRepository = planRepository,
                trainingTemplateRepository = templateRepository,
                userRepository = userRepository,
                groupRepository = groupRepository
            )
        )

    private suspend fun awaitState(
        viewModel: GeneratePlanViewModel,
        predicate: (GeneratePlanState) -> Boolean
    ): GeneratePlanState {
        val deadline = TimeSource.Monotonic.markNow() + 5.seconds
        while (TimeSource.Monotonic.markNow() < deadline) {
            val state = viewModel.state.value
            if (predicate(state)) return state
            withContext(Dispatchers.Default) { delay(2) }
        }
        throw AssertionError("Timeout esperando el estado del diálogo: ${viewModel.state.value}")
    }

    private fun plusDays(date: LocalDate, days: Int): LocalDate =
        LocalDate.fromEpochDays(date.toEpochDays() + days)

    private companion object {
        const val TRAINER_ID = "fake-trainer-1"
        const val CLIENT_ID = "fake-client-2"
    }
}
