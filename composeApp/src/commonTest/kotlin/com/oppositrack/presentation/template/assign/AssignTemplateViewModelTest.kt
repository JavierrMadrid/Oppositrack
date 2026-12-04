package com.oppositrack.presentation.template.assign

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakeTrainingTemplateRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.TemplateExercise
import com.oppositrack.domain.model.TrainingTemplate
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.group.GetMyGroupsUseCase
import com.oppositrack.domain.usecase.template.AssignTemplateForWeeksUseCase
import com.oppositrack.domain.usecase.template.AssignTemplateUseCase
import com.oppositrack.domain.usecase.template.GetTemplateByIdUseCase
import com.oppositrack.domain.usecase.trainer.GetTrainerClientsUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * P-12 · asignación de una plantilla repetida por semanas desde el ViewModel.
 *
 * Fakes in-memory (sin red ni Supabase). Cubre el camino feliz, la validación
 * inline de días y rango, el fallo parcial de fechas, la paridad del resumen
 * con el caso de uso y que la asignación de una sola fecha sigue funcionando.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AssignTemplateViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var templateRepository: FakeTrainingTemplateRepository
    private lateinit var groupRepository: FakeGroupRepository
    private lateinit var userRepository: FakeUserRepository

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)
        templateRepository = FakeTrainingTemplateRepository()
        groupRepository = FakeGroupRepository()
        userRepository = FakeUserRepository()
        templateRepository.seed(template())
        templateRepository.groupMembers = mapOf(GROUP_ID to listOf(CLIENT_ID))
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        templateRepository.clear()
        groupRepository.clear()
        userRepository.clear()
    }

    @Test
    fun `loads template, recipients and the current week as default start`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoading && it.template != null }

        assertEquals(AssignMode.SINGLE_DATE, state.mode)
        assertNotNull(state.weekStartDate)
        assertEquals(DayOfWeek.MONDAY, state.weekStartDate.dayOfWeek)
        assertEquals(AssignTemplateState.DEFAULT_WEEKS, state.weeks)
        assertEquals(AssignTemplateState.DEFAULT_HOUR, state.weekHour)
        assertEquals(AssignTemplateState.DEFAULT_MINUTE, state.weekMinute)
        assertTrue(state.groups.any { it.id == GROUP_ID })
        assertTrue(state.clients.isNotEmpty())
    }

    @Test
    fun `weeks mode creates one training per date and matches the preview`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoading && it.template != null }

        selectWeeks(
            viewModel = viewModel,
            startDate = LocalDate(2026, 11, 30),
            weeks = 2,
            days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)
        )

        val preview = viewModel.state.value.weekDates
        assertEquals(
            listOf(
                LocalDate(2026, 11, 30),
                LocalDate(2026, 12, 2),
                LocalDate(2026, 12, 7),
                LocalDate(2026, 12, 9)
            ),
            preview
        )

        viewModel.onEvent(AssignTemplateEvent.ToggleGroup(GROUP_ID))
        viewModel.onEvent(AssignTemplateEvent.AssignWeeks)

        val state = awaitState(viewModel) { !it.isAssigningWeeks && it.weekSummary != null }
        val summary = state.weekSummary!!

        assertEquals(4, summary.createdCount)
        assertEquals(preview, summary.dates)
        assertTrue(summary.failedDates.isEmpty())
        assertEquals(4, templateRepository.assignCalls)
        assertEquals(4, templateRepository.assignedDates.size)

        val firstLocal = templateRepository.assignedDates.first()
            .toLocalDateTime(APP_TIME_ZONE)
        assertEquals(LocalTime(18, 0), firstLocal.time)
        assertFalse(state.isAssigningWeeks)
    }

    @Test
    fun `start date in the middle of the week discards earlier days`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoading && it.template != null }

        selectWeeks(
            viewModel = viewModel,
            startDate = LocalDate(2026, 12, 2), // miércoles
            weeks = 1,
            days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)
        )

        assertEquals(
            listOf(LocalDate(2026, 12, 2)),
            viewModel.state.value.weekDates
        )
    }

    @Test
    fun `empty days show an inline error and do not call the use case`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoading && it.template != null }

        viewModel.onEvent(AssignTemplateEvent.SelectMode(AssignMode.WEEKS))
        viewModel.onEvent(AssignTemplateEvent.SelectStartDate(LocalDate(2026, 11, 30)))
        viewModel.onEvent(AssignTemplateEvent.ToggleGroup(GROUP_ID))
        viewModel.onEvent(AssignTemplateEvent.AssignWeeks)

        val state = awaitState(viewModel) { it.daysError != null }

        assertTrue(state.daysError!!.contains("día"))
        assertNull(state.weekSummary)
        assertEquals(0, templateRepository.assignCalls)
        assertFalse(state.isAssigningWeeks)
    }

    @Test
    fun `weeks outside the 1-12 range show an inline error and do not call the use case`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoading && it.template != null }

        selectWeeks(
            viewModel = viewModel,
            startDate = LocalDate(2026, 11, 30),
            weeks = 13,
            days = setOf(DayOfWeek.MONDAY)
        )
        viewModel.onEvent(AssignTemplateEvent.ToggleGroup(GROUP_ID))
        viewModel.onEvent(AssignTemplateEvent.AssignWeeks)

        val state = awaitState(viewModel) { it.weeksError != null }

        assertTrue(state.weeksError!!.contains("12"))
        assertTrue(state.weekDates.isEmpty())
        assertNull(state.weekSummary)
        assertEquals(0, templateRepository.assignCalls)
    }

    @Test
    fun `missing recipients show an inline error instead of assigning`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoading && it.template != null }

        selectWeeks(
            viewModel = viewModel,
            startDate = LocalDate(2026, 11, 30),
            weeks = 1,
            days = setOf(DayOfWeek.MONDAY)
        )
        viewModel.onEvent(AssignTemplateEvent.AssignWeeks)

        val state = awaitState(viewModel) { it.targetsError != null }

        assertTrue(state.targetsError!!.contains("cliente"))
        assertEquals(0, templateRepository.assignCalls)
    }

    @Test
    fun `partial failures are reported without cancelling the other dates`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoading && it.template != null }

        val failedDate = LocalDate(2026, 12, 7)
        templateRepository.failAssignDates = setOf(
            LocalDateTime(failedDate, LocalTime(18, 0)).toInstant(APP_TIME_ZONE)
        )

        selectWeeks(
            viewModel = viewModel,
            startDate = LocalDate(2026, 11, 30),
            weeks = 2,
            days = setOf(DayOfWeek.MONDAY)
        )
        viewModel.onEvent(AssignTemplateEvent.ToggleGroup(GROUP_ID))
        viewModel.onEvent(AssignTemplateEvent.AssignWeeks)

        val state = awaitState(viewModel) { !it.isAssigningWeeks && it.weekSummary != null }
        val summary = state.weekSummary!!

        assertEquals(1, summary.createdCount)
        assertEquals(listOf(failedDate), summary.failedDates)
        assertEquals(listOf(LocalDate(2026, 11, 30)), summary.succeededDates)
        assertTrue(summary.hasFailures)
        assertNull(state.error)
    }

    @Test
    fun `single date assignment still works`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        awaitState(viewModel) { !it.isLoading && it.template != null }

        viewModel.onEvent(AssignTemplateEvent.ToggleGroup(GROUP_ID))
        viewModel.onEvent(AssignTemplateEvent.AssignTemplate)

        val state = awaitState(viewModel) { it.singleAssignmentDone }

        assertTrue(state.singleAssignmentDone)
        assertNull(state.weekSummary)
        assertEquals(1, templateRepository.assignCalls)
        assertFalse(state.isAssigning)
    }

    private fun selectWeeks(
        viewModel: AssignTemplateViewModel,
        startDate: LocalDate,
        weeks: Int,
        days: Set<DayOfWeek>
    ) {
        viewModel.onEvent(AssignTemplateEvent.SelectMode(AssignMode.WEEKS))
        viewModel.onEvent(AssignTemplateEvent.SelectStartDate(startDate))
        viewModel.onEvent(AssignTemplateEvent.SetWeeks(weeks))
        days.forEach { day ->
            viewModel.onEvent(AssignTemplateEvent.ToggleWeekDay(day))
        }
    }

    private fun createViewModel(): AssignTemplateViewModel {
        val currentUser = GetCurrentUserUseCase(
            authRepository = FakeAuthRepository(TRAINER_ID),
            userRepository = userRepository
        )
        val assignTemplateUseCase = AssignTemplateUseCase(templateRepository)
        return AssignTemplateViewModel(
            templateId = TEMPLATE_ID,
            getCurrentUserUseCase = currentUser,
            getTemplateByIdUseCase = GetTemplateByIdUseCase(templateRepository),
            getTrainerClientsUseCase = GetTrainerClientsUseCase(userRepository, groupRepository),
            getMyGroupsUseCase = GetMyGroupsUseCase(groupRepository),
            assignTemplateUseCase = assignTemplateUseCase,
            assignTemplateForWeeksUseCase = AssignTemplateForWeeksUseCase(
                getCurrentUserUseCase = currentUser,
                assignTemplateUseCase = assignTemplateUseCase
            )
        )
    }

    private fun template(): TrainingTemplate {
        val now = Clock.System.now()
        return TrainingTemplate(
            id = TEMPLATE_ID,
            trainerId = TRAINER_ID,
            name = "Fuerza general",
            description = "Circuito de fuerza",
            category = TemplateCategory.STRENGTH,
            difficulty = TemplateDifficulty.INTERMEDIATE,
            estimatedDuration = 45,
            exercises = listOf(
                TemplateExercise(
                    id = "template-exercise-1",
                    templateId = TEMPLATE_ID,
                    exerciseName = "Sentadillas",
                    sets = 3,
                    repetitions = 10,
                    orderIndex = 0
                )
            ),
            createdAt = now,
            updatedAt = now
        )
    }

    private suspend fun awaitState(
        viewModel: AssignTemplateViewModel,
        predicate: (AssignTemplateState) -> Boolean
    ): AssignTemplateState {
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
        const val CLIENT_ID = "fake-client-1"
        const val GROUP_ID = "fake-group-1"
        const val TEMPLATE_ID = "fake-template-p12"
    }
}
