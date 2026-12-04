package com.oppositrack.presentation.trainer.plan

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeTrainingPlanRepository
import com.oppositrack.data.repository.fake.FakeTrainingTemplateRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.PlanStatus
import com.oppositrack.domain.model.PlanWeek
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.TrainingBlock
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.model.TrainingTemplate
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.plan.DeletePlanDraftUseCase
import com.oppositrack.domain.usecase.plan.GetActivePlanUseCase
import com.oppositrack.domain.usecase.plan.PublishPlanUseCase
import com.oppositrack.domain.usecase.plan.SetWeekTemplatesUseCase
import com.oppositrack.domain.usecase.plan.UnpublishPlanUseCase
import com.oppositrack.domain.usecase.plan.UpdatePlanWeekUseCase
import com.oppositrack.domain.usecase.template.GetTrainerTemplatesUseCase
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
import kotlinx.datetime.LocalDate

/**
 * P-09 · editor del plan de entrenamiento (vista entrenador). Cubre carga,
 * edición por semana, guardado con error, selector de plantillas (límite y
 * duplicados) y borrado del borrador.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TrainingPlanViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var planRepository: FakeTrainingPlanRepository
    private lateinit var templateRepository: FakeTrainingTemplateRepository
    private lateinit var userRepository: FakeUserRepository

    private val start: LocalDate = currentWeekStart()

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)
        planRepository = FakeTrainingPlanRepository()
        templateRepository = FakeTrainingTemplateRepository()
        userRepository = FakeUserRepository()

        (1..8).forEach { index ->
            templateRepository.seed(template(id = "template-$index", name = "Plantilla $index"))
        }
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        planRepository.clear()
        templateRepository.clear()
        userRepository.clear()
    }

    @Test
    fun `loads the draft with its weeks and the trainer templates`() = runTest(dispatcher) {
        seedPlan()
        val viewModel = createViewModel()

        val state = awaitLoaded(viewModel)

        val plan = assertNotNull(state.plan)
        assertEquals(PlanStatus.DRAFT, plan.status)
        assertEquals(4, plan.weeks.size)
        assertEquals(4, state.weekDrafts.size)
        assertEquals(8, state.templates.size)
        assertNull(state.error)
        assertFalse(state.isWeekDirty(plan.weeks.first()))
    }

    @Test
    fun `editing and saving a week persists block focus and notes`() = runTest(dispatcher) {
        seedPlan()
        val viewModel = createViewModel()
        awaitLoaded(viewModel)

        viewModel.onEvent(TrainingPlanEvent.EditFocus("week-1", "  Técnica  "))
        viewModel.onEvent(TrainingPlanEvent.EditNotes("week-1", "  Bajar volumen  "))
        viewModel.onEvent(TrainingPlanEvent.SelectBlock("week-1", TrainingBlock.PEAK))

        val dirty = viewModel.state.value
        assertTrue(dirty.isWeekDirty(dirty.plan!!.weeks.first()))

        viewModel.onEvent(TrainingPlanEvent.SaveWeek("week-1"))
        val state = awaitState(viewModel) {
            "week-1" !in it.savingWeekIds && it.feedbackMessage != null
        }

        val stored = assertNotNull(planRepository.findWeek("week-1"))
        assertEquals(TrainingBlock.PEAK, stored.block)
        assertEquals("Técnica", stored.focus)
        assertEquals("Bajar volumen", stored.notes)
        assertFalse(state.isWeekDirty(state.plan!!.weeks.first()))
        assertNull(state.weekErrors["week-1"])
        assertTrue(state.feedbackMessage!!.contains("Semana 1"))
    }

    @Test
    fun `a save error keeps the draft and shows the week message`() = runTest(dispatcher) {
        seedPlan()
        planRepository.failUpdateWeek = IllegalStateException("sin red")
        val viewModel = createViewModel()
        awaitLoaded(viewModel)

        viewModel.onEvent(TrainingPlanEvent.EditFocus("week-1", "Técnica"))
        viewModel.onEvent(TrainingPlanEvent.SaveWeek("week-1"))

        val state = awaitState(viewModel) {
            "week-1" !in it.savingWeekIds && it.weekErrors["week-1"] != null
        }

        assertNotNull(state.weekErrors["week-1"])
        assertTrue(state.isWeekDirty(state.plan!!.weeks.first()))
        assertEquals("Técnica", state.weekDrafts["week-1"]?.focus)
    }

    @Test
    fun `the template picker replaces the week templates in order`() = runTest(dispatcher) {
        seedPlan()
        val viewModel = createViewModel()
        awaitLoaded(viewModel)

        viewModel.onEvent(TrainingPlanEvent.OpenTemplatePicker("week-2"))
        viewModel.onEvent(TrainingPlanEvent.ToggleTemplate("template-2"))
        viewModel.onEvent(TrainingPlanEvent.ToggleTemplate("template-1"))
        viewModel.onEvent(TrainingPlanEvent.ConfirmTemplates)

        val state = awaitState(viewModel) {
            it.pickerWeekId == null && !it.isSavingTemplates
        }

        val stored = assertNotNull(planRepository.findWeek("week-2"))
        assertEquals(listOf("template-2", "template-1"), stored.templates.map { it.templateId })
        assertEquals(
            listOf("template-2", "template-1"),
            state.plan!!.weeks.first { it.id == "week-2" }.templates.map { it.templateId }
        )
        assertTrue(state.feedbackMessage!!.contains("Plantillas"))
    }

    @Test
    fun `the picker refuses more than seven templates`() = runTest(dispatcher) {
        seedPlan()
        val viewModel = createViewModel()
        awaitLoaded(viewModel)

        viewModel.onEvent(TrainingPlanEvent.OpenTemplatePicker("week-1"))
        (1..7).forEach { index ->
            viewModel.onEvent(TrainingPlanEvent.ToggleTemplate("template-$index"))
        }
        viewModel.onEvent(TrainingPlanEvent.ToggleTemplate("template-8"))

        val state = viewModel.state.value
        assertEquals(7, state.pickerSelectionCount)
        assertTrue(state.pickerError!!.contains("7"))
    }

    @Test
    fun `toggling the same template twice removes it without duplicates`() = runTest(dispatcher) {
        seedPlan()
        val viewModel = createViewModel()
        awaitLoaded(viewModel)

        viewModel.onEvent(TrainingPlanEvent.OpenTemplatePicker("week-1"))
        viewModel.onEvent(TrainingPlanEvent.ToggleTemplate("template-1"))
        viewModel.onEvent(TrainingPlanEvent.ToggleTemplate("template-1"))

        val state = viewModel.state.value
        assertTrue(state.pickerSelection.isEmpty())
        assertEquals(state.pickerSelection.size, state.pickerSelection.distinct().size)
    }

    @Test
    fun `deleting the draft asks for confirmation and removes the plan`() = runTest(dispatcher) {
        seedPlan()
        val viewModel = createViewModel()
        awaitLoaded(viewModel)

        viewModel.onEvent(TrainingPlanEvent.RequestDeletePlan)
        assertTrue(viewModel.state.value.showDeleteDialog)

        viewModel.onEvent(TrainingPlanEvent.ConfirmDeletePlan)
        val state = awaitState(viewModel) { it.planDeleted }

        assertNull(state.plan)
        assertFalse(state.showDeleteDialog)
        assertTrue(planRepository.getAll().isEmpty())
    }

    @Test
    fun `a delete error keeps the dialog and the plan`() = runTest(dispatcher) {
        seedPlan()
        planRepository.failDelete = IllegalStateException("sin red")
        val viewModel = createViewModel()
        awaitLoaded(viewModel)

        viewModel.onEvent(TrainingPlanEvent.RequestDeletePlan)
        viewModel.onEvent(TrainingPlanEvent.ConfirmDeletePlan)

        val state = awaitState(viewModel) { it.deleteError != null }

        assertFalse(state.isDeleting)
        assertTrue(state.showDeleteDialog)
        assertNotNull(state.plan)
        assertEquals(1, planRepository.getAll().size)
    }

    // =========================================================================
    // P-10 · PUBLICAR / DESPUBLICAR
    // =========================================================================

    @Test
    fun `publishing the draft asks for confirmation and marks it published`() = runTest(dispatcher) {
        seedPlan()
        val viewModel = createViewModel()
        awaitLoaded(viewModel)
        assertFalse(viewModel.state.value.isPublished)

        viewModel.onEvent(TrainingPlanEvent.RequestPublish)
        assertEquals(PlanStatusAction.PUBLISH, viewModel.state.value.pendingStatusChange)

        viewModel.onEvent(TrainingPlanEvent.ConfirmStatusChange)
        val state = awaitState(viewModel) {
            it.plan?.isPublished == true && !it.isChangingStatus
        }

        assertTrue(state.isPublished)
        assertTrue(state.isReadOnly)
        assertNull(state.pendingStatusChange)
        assertNull(state.statusChangeError)
        assertTrue(state.feedbackMessage!!.contains("publicado", ignoreCase = true))
        assertEquals(PlanStatus.PUBLISHED, planRepository.getAll().single().status)
    }

    @Test
    fun `a publish error keeps the dialog open and the draft intact`() = runTest(dispatcher) {
        seedPlan()
        planRepository.failPublish = IllegalStateException("sin red")
        val viewModel = createViewModel()
        awaitLoaded(viewModel)

        viewModel.onEvent(TrainingPlanEvent.RequestPublish)
        viewModel.onEvent(TrainingPlanEvent.ConfirmStatusChange)
        val state = awaitState(viewModel) {
            !it.isChangingStatus && it.statusChangeError != null
        }

        assertNotNull(state.statusChangeError)
        assertEquals(PlanStatusAction.PUBLISH, state.pendingStatusChange)
        assertTrue(state.plan!!.isDraft)
        assertFalse(state.isReadOnly)
        assertEquals(PlanStatus.DRAFT, planRepository.getAll().single().status)
    }

    @Test
    fun `a published plan loads read only and ignores edits until unpublished`() =
        runTest(dispatcher) {
            seedPlan(status = PlanStatus.PUBLISHED)
            val viewModel = createViewModel()
            val loaded = awaitLoaded(viewModel)

            assertTrue(loaded.isPublished)
            assertTrue(loaded.isReadOnly)
            assertFalse(loaded.isDraft)

            // Aunque llegue un evento, el ViewModel no toca el borrador.
            viewModel.onEvent(TrainingPlanEvent.EditFocus("week-1", "Cambio oculto"))
            assertFalse(viewModel.state.value.weekDrafts["week-1"]!!.focus.contains("Cambio"))
            assertEquals("", planRepository.findWeek("week-1")!!.focus.orEmpty())

            viewModel.onEvent(TrainingPlanEvent.RequestUnpublish)
            assertEquals(PlanStatusAction.UNPUBLISH, viewModel.state.value.pendingStatusChange)
            viewModel.onEvent(TrainingPlanEvent.ConfirmStatusChange)

            val draft = awaitState(viewModel) { it.plan?.isDraft == true && !it.isChangingStatus }
            assertFalse(draft.isReadOnly)
            assertNull(draft.pendingStatusChange)
            assertEquals(PlanStatus.DRAFT, planRepository.getAll().single().status)
        }

    @Test
    fun `an unpublish error keeps the plan published`() = runTest(dispatcher) {
        seedPlan(status = PlanStatus.PUBLISHED)
        planRepository.failUnpublish = IllegalStateException("sin red")
        val viewModel = createViewModel()
        awaitLoaded(viewModel)

        viewModel.onEvent(TrainingPlanEvent.RequestUnpublish)
        viewModel.onEvent(TrainingPlanEvent.ConfirmStatusChange)
        val state = awaitState(viewModel) {
            !it.isChangingStatus && it.statusChangeError != null
        }

        assertNotNull(state.statusChangeError)
        assertTrue(state.isPublished)
        assertEquals(PlanStatusAction.UNPUBLISH, state.pendingStatusChange)
        assertEquals(PlanStatus.PUBLISHED, planRepository.getAll().single().status)
    }

    @Test
    fun `a load error is shown instead of the plan`() = runTest(dispatcher) {
        planRepository.failGet = IllegalStateException("sin red")
        val viewModel = createViewModel()

        val state = awaitState(viewModel) { !it.isLoading && it.error != null }

        assertNull(state.plan)
        assertNotNull(state.error)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun seedPlan(status: PlanStatus = PlanStatus.DRAFT) {
        val blocks = listOf(
            TrainingBlock.BASE,
            TrainingBlock.BUILD,
            TrainingBlock.PEAK,
            TrainingBlock.EXAM
        )
        planRepository.seed(
            TrainingPlan(
                id = "plan-1",
                clientId = CLIENT_ID,
                trainerId = TRAINER_ID,
                name = "Plan de prueba",
                examDate = LocalDate.fromEpochDays(start.toEpochDays() + 27),
                startDate = start,
                totalWeeks = 4,
                status = status,
                weeks = (1..4).map { number ->
                    PlanWeek(
                        id = "week-$number",
                        planId = "plan-1",
                        weekNumber = number,
                        weekStart = LocalDate.fromEpochDays(
                            start.toEpochDays() + 7L * (number - 1)
                        ),
                        block = blocks[number - 1]
                    )
                }
            )
        )
    }

    private fun createViewModel(): TrainingPlanViewModel = TrainingPlanViewModel(
        clientId = CLIENT_ID,
        getActivePlanUseCase = GetActivePlanUseCase(planRepository),
        getCurrentUserUseCase = GetCurrentUserUseCase(
            authRepository = FakeAuthRepository(TRAINER_ID),
            userRepository = userRepository
        ),
        getTrainerTemplatesUseCase = GetTrainerTemplatesUseCase(templateRepository),
        updatePlanWeekUseCase = UpdatePlanWeekUseCase(planRepository),
        setWeekTemplatesUseCase = SetWeekTemplatesUseCase(planRepository),
        deletePlanDraftUseCase = DeletePlanDraftUseCase(planRepository),
        publishPlanUseCase = PublishPlanUseCase(
            getCurrentUserUseCase = currentUserUseCase(),
            trainingPlanRepository = planRepository
        ),
        unpublishPlanUseCase = UnpublishPlanUseCase(
            getCurrentUserUseCase = currentUserUseCase(),
            trainingPlanRepository = planRepository
        )
    )

    private fun currentUserUseCase() = GetCurrentUserUseCase(
        authRepository = FakeAuthRepository(TRAINER_ID),
        userRepository = userRepository
    )

    private suspend fun awaitLoaded(viewModel: TrainingPlanViewModel): TrainingPlanState =
        awaitState(viewModel) { !it.isLoading && it.plan != null && !it.isLoadingTemplates }

    private suspend fun awaitState(
        viewModel: TrainingPlanViewModel,
        predicate: (TrainingPlanState) -> Boolean
    ): TrainingPlanState {
        val deadline = TimeSource.Monotonic.markNow() + 5.seconds
        while (TimeSource.Monotonic.markNow() < deadline) {
            val state = viewModel.state.value
            if (predicate(state)) return state
            withContext(Dispatchers.Default) { delay(2) }
        }
        throw AssertionError("Timeout esperando el estado del plan: ${viewModel.state.value}")
    }

    private fun template(id: String, name: String): TrainingTemplate {
        val now = Clock.System.now() + 1.seconds
        return TrainingTemplate(
            id = id,
            trainerId = TRAINER_ID,
            name = name,
            description = name,
            category = TemplateCategory.MIXED,
            difficulty = TemplateDifficulty.INTERMEDIATE,
            estimatedDuration = 60,
            createdAt = now,
            updatedAt = now
        )
    }

    private companion object {
        const val TRAINER_ID = "fake-trainer-1"
        const val CLIENT_ID = "fake-client-2"
    }
}
