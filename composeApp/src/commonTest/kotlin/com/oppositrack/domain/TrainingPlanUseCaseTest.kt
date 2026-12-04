package com.oppositrack.domain

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakeTrainingPlanRepository
import com.oppositrack.data.repository.fake.FakeTrainingTemplateRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.PlanStatus
import com.oppositrack.domain.model.PlanWeek
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.TrainingBlock
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.model.TrainingTemplate
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.plan.DeletePlanDraftUseCase
import com.oppositrack.domain.usecase.plan.GeneratePlanDraftUseCase
import com.oppositrack.domain.usecase.plan.GetActivePlanUseCase
import com.oppositrack.domain.usecase.plan.SetWeekTemplatesUseCase
import com.oppositrack.domain.usecase.plan.UpdatePlanWeekUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE
import com.oppositrack.domain.util.currentWeekStart
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime

/**
 * Tests de los casos de uso del plan inverso y su edicion (P-09) con fakes
 * in-memory: sin red ni Supabase. Cubren generacion de semanas y bloques,
 * clamp de duracion, examen pasado, plantillas, edicion, reemplazo de
 * plantillas y borrado de borradores.
 */
class TrainingPlanUseCaseTest {

    private lateinit var planRepository: FakeTrainingPlanRepository
    private lateinit var templateRepository: FakeTrainingTemplateRepository
    private lateinit var userRepository: FakeUserRepository
    private lateinit var groupRepository: FakeGroupRepository

    private val start: LocalDate = currentWeekStart()
    private val today: LocalDate
        get() = Clock.System.now().toLocalDateTime(APP_TIME_ZONE).date

    private fun generateUseCase(sessionUserId: String? = TRAINER_ID): GeneratePlanDraftUseCase =
        GeneratePlanDraftUseCase(
            getCurrentUserUseCase = GetCurrentUserUseCase(
                authRepository = FakeAuthRepository(sessionUserId),
                userRepository = userRepository
            ),
            trainingPlanRepository = planRepository,
            trainingTemplateRepository = templateRepository,
            userRepository = userRepository,
            groupRepository = groupRepository
        )

    @BeforeTest
    fun setup() {
        planRepository = FakeTrainingPlanRepository()
        templateRepository = FakeTrainingTemplateRepository()
        userRepository = FakeUserRepository()
        groupRepository = FakeGroupRepository()
    }

    @AfterTest
    fun teardown() {
        planRepository.clear()
        templateRepository.clear()
        userRepository.clear()
        groupRepository.clear()
    }

    // =========================================================================
    // GENERACION
    // =========================================================================

    @Test
    fun generateCreatesOneWeekPerWeekWithoutTemplates() = runBlocking {
        val result = generateUseCase()(
            GeneratePlanDraftUseCase.Params(
                clientId = CLIENT_ID,
                examDate = plusDays(start, 10 * 7 - 1),
                totalWeeks = 10
            )
        )

        assertTrue(result.isSuccess)
        val plan = result.getOrNull()!!
        assertEquals(PlanStatus.DRAFT, plan.status)
        assertEquals(10, plan.totalWeeks)
        assertEquals(10, plan.weeks.size)
        assertEquals(start, plan.weeks.first().weekStart)
        assertEquals(plusDays(start, 7 * 9), plan.weeks.last().weekStart)
        assertTrue(plan.name.startsWith("Plan hacia "))
        assertTrue(plan.weeks.all { it.templates.isEmpty() })
    }

    @Test
    fun generateMarksExamWeekAndTaperBeforeIt() = runBlocking {
        val plan = generateUseCase()(
            GeneratePlanDraftUseCase.Params(
                clientId = CLIENT_ID,
                examDate = plusDays(start, 10 * 7 - 1),
                totalWeeks = 10
            )
        ).getOrNull()!!

        assertEquals(TrainingBlock.EXAM, plan.weeks[9].block)
        assertEquals(TrainingBlock.TAPER, plan.weeks[8].block)
    }

    @Test
    fun generateDistributesBaseBuildPeakTaper() = runBlocking {
        val plan = generateUseCase()(
            GeneratePlanDraftUseCase.Params(
                clientId = CLIENT_ID,
                examDate = plusDays(start, 10 * 7 - 1),
                totalWeeks = 10
            )
        ).getOrNull()!!

        assertEquals(3, plan.weeks.count { it.block == TrainingBlock.BASE })
        assertEquals(3, plan.weeks.count { it.block == TrainingBlock.BUILD })
        assertEquals(2, plan.weeks.count { it.block == TrainingBlock.PEAK })
        assertEquals(1, plan.weeks.count { it.block == TrainingBlock.TAPER })
        assertEquals(1, plan.weeks.count { it.block == TrainingBlock.EXAM })
    }

    @Test
    fun generateClampsALongPlanTo24Weeks() = runBlocking {
        val plan = generateUseCase()(
            GeneratePlanDraftUseCase.Params(
                clientId = CLIENT_ID,
                examDate = plusDays(start, 400)
            )
        ).getOrNull()!!

        assertEquals(24, plan.weeks.size)
        assertEquals(24, plan.totalWeeks)
        // El examen queda fuera del plan: no hay EXAM y el final es TAPER.
        assertTrue(plan.weeks.none { it.block == TrainingBlock.EXAM })
        assertEquals(TrainingBlock.TAPER, plan.weeks.last().block)
    }

    @Test
    fun generateClampsAShortPlanTo4Weeks() = runBlocking {
        val plan = generateUseCase()(
            GeneratePlanDraftUseCase.Params(
                clientId = CLIENT_ID,
                examDate = plusDays(today, 1)
            )
        ).getOrNull()!!

        assertEquals(4, plan.weeks.size)
        assertEquals(4, plan.totalWeeks)
    }

    @Test
    fun generateRejectsAPastExamDate() = runBlocking {
        val result = generateUseCase()(
            GeneratePlanDraftUseCase.Params(
                clientId = CLIENT_ID,
                examDate = plusDays(today, -1)
            )
        )

        assertTrue(result.isError)
        assertTrue(planRepository.getAll().isEmpty())
    }

    @Test
    fun generateRejectsAnExamDateNotAfterStart() = runBlocking {
        val result = generateUseCase()(
            GeneratePlanDraftUseCase.Params(
                clientId = CLIENT_ID,
                examDate = start
            )
        )

        assertTrue(result.isError)
        assertTrue(planRepository.getAll().isEmpty())
    }

    @Test
    fun generateRejectsWeeksOutOfRange() = runBlocking {
        val low = generateUseCase()(
            GeneratePlanDraftUseCase.Params(
                clientId = CLIENT_ID,
                examDate = plusDays(start, 100),
                totalWeeks = 3
            )
        )
        val high = generateUseCase()(
            GeneratePlanDraftUseCase.Params(
                clientId = CLIENT_ID,
                examDate = plusDays(start, 100),
                totalWeeks = 25
            )
        )

        assertTrue(low.isError)
        assertTrue(high.isError)
        assertTrue(planRepository.getAll().isEmpty())
    }

    @Test
    fun generateRejectsInvalidSessionsPerWeek() = runBlocking {
        val result = generateUseCase()(
            GeneratePlanDraftUseCase.Params(
                clientId = CLIENT_ID,
                examDate = plusDays(start, 100),
                sessionsPerWeek = 0
            )
        )

        assertTrue(result.isError)
        assertTrue(planRepository.getAll().isEmpty())
    }

    @Test
    fun generateRejectsANonTrainerSession() = runBlocking {
        val result = generateUseCase(sessionUserId = CLIENT_ID)(
            GeneratePlanDraftUseCase.Params(
                clientId = CLIENT_ID,
                examDate = plusDays(start, 100)
            )
        )

        assertTrue(result.isError)
        assertTrue(planRepository.getAll().isEmpty())
    }

    @Test
    fun generateRejectsAClientThatIsNotTheirs() = runBlocking {
        userRepository.addUser(
            User(
                id = "outsider-client",
                email = "outsider@test.com",
                name = "Outsider",
                role = UserRole.CLIENT,
                subscriptionType = SubscriptionType.FREE,
                createdAt = Clock.System.now(),
                updatedAt = Clock.System.now()
            )
        )

        val result = generateUseCase()(
            GeneratePlanDraftUseCase.Params(
                clientId = "outsider-client",
                examDate = plusDays(start, 100)
            )
        )

        assertTrue(result.isError)
        assertTrue(planRepository.getAll().isEmpty())
    }

    @Test
    fun generateAcceptsAClientOwnedThroughAGroup() = runBlocking {
        // fake-client-1 no tiene entrenador personal, pero es miembro activo de
        // fake-group-1, cuyo entrenador es fake-trainer-1.
        val result = generateUseCase()(
            GeneratePlanDraftUseCase.Params(
                clientId = "fake-client-1",
                examDate = plusDays(start, 100),
                totalWeeks = 6
            )
        )

        assertTrue(result.isSuccess)
        assertEquals("fake-client-1", result.getOrNull()!!.clientId)
    }

    @Test
    fun generateCyclesTheTrainerTemplatesEachWeek() = runBlocking {
        val first = template("template-1", "Fuerza")
        val second = template("template-2", "Cardio")
        val third = template("template-3", "Movilidad")
        templateRepository.seed(first)
        templateRepository.seed(second)
        templateRepository.seed(third)

        val plan = generateUseCase()(
            GeneratePlanDraftUseCase.Params(
                clientId = CLIENT_ID,
                examDate = plusDays(start, 40),
                totalWeeks = 4,
                sessionsPerWeek = 2
            )
        ).getOrNull()!!

        val ordered = templateRepository.getTemplatesForTrainer(TRAINER_ID).getOrNull()!!
        assertTrue(plan.weeks.all { it.templates.size == 2 })
        assertEquals(listOf(ordered[0].id, ordered[1].id), templateIds(plan.weeks[0]))
        assertEquals(listOf(ordered[2].id, ordered[0].id), templateIds(plan.weeks[1]))
        assertEquals(listOf(ordered[1].id, ordered[2].id), templateIds(plan.weeks[2]))
        assertEquals(listOf(ordered[0].id, ordered[1].id), templateIds(plan.weeks[3]))
    }

    @Test
    fun generateWithoutTemplatesStillCreatesThePlan() = runBlocking {
        templateRepository.clear()
        // Sin plantillas no es un error: las semanas se crean vacias para que
        // el entrenador las rellene despues.
        val plan = generateUseCase()(
            GeneratePlanDraftUseCase.Params(
                clientId = CLIENT_ID,
                examDate = plusDays(start, 40),
                totalWeeks = 4
            )
        ).getOrNull()

        assertNotNull(plan)
        assertTrue(plan.weeks.all { it.templates.isEmpty() })
    }

    // =========================================================================
    // EDICION DE SEMANA
    // =========================================================================

    @Test
    fun updateWeekChangesBlockFocusAndNotes() = runBlocking {
        val plan = createSeededDraft()
        val useCase = UpdatePlanWeekUseCase(planRepository)

        val result = useCase(
            UpdatePlanWeekUseCase.Params(
                weekId = plan.weeks.first().id,
                block = TrainingBlock.PEAK,
                focus = "  Series largas  ",
                notes = "  Bajar volumen  "
            )
        )

        assertTrue(result.isSuccess)
        val week = result.getOrNull()!!
        assertEquals(TrainingBlock.PEAK, week.block)
        assertEquals("Series largas", week.focus)
        assertEquals("Bajar volumen", week.notes)
    }

    @Test
    fun updateWeekTurnsBlankTextIntoNull() = runBlocking {
        val plan = createSeededDraft()
        val useCase = UpdatePlanWeekUseCase(planRepository)

        val week = useCase(
            UpdatePlanWeekUseCase.Params(
                weekId = plan.weeks.first().id,
                block = TrainingBlock.BASE,
                focus = "   ",
                notes = "   "
            )
        ).getOrNull()!!

        assertNull(week.focus)
        assertNull(week.notes)
    }

    @Test
    fun updateWeekRejectsABlankWeekId() = runBlocking {
        val useCase = UpdatePlanWeekUseCase(planRepository)
        val result = useCase(
            UpdatePlanWeekUseCase.Params(
                weekId = "  ",
                block = TrainingBlock.BASE
            )
        )

        assertTrue(result.isError)
    }

    // =========================================================================
    // PLANTILLAS DE SEMANA
    // =========================================================================

    @Test
    fun setWeekTemplatesReplacesThemInOrder() = runBlocking {
        val plan = createSeededDraft()
        val weekId = plan.weeks.first().id
        val useCase = SetWeekTemplatesUseCase(planRepository)

        val result = useCase(
            SetWeekTemplatesUseCase.Params(
                weekId = weekId,
                templateIds = listOf("template-2", "template-1")
            )
        )

        assertTrue(result.isSuccess)
        val templates = result.getOrNull()!!
        assertEquals(listOf("template-2", "template-1"), templates.map { it.templateId })
        assertEquals(listOf(0, 1), templates.map { it.sortOrder })
        assertEquals(
            listOf("template-2", "template-1"),
            planRepository.findWeek(weekId)!!.templates.map { it.templateId }
        )
    }

    @Test
    fun setWeekTemplatesAcceptsAnEmptyListAndClearsTheWeek() = runBlocking {
        val plan = createSeededDraft()
        val weekId = plan.weeks.first().id
        val useCase = SetWeekTemplatesUseCase(planRepository)

        useCase(SetWeekTemplatesUseCase.Params(weekId, listOf("template-1")))

        val result = useCase(SetWeekTemplatesUseCase.Params(weekId, emptyList()))

        assertTrue(result.isSuccess)
        assertTrue(result.getOrNull()!!.isEmpty())
        assertTrue(planRepository.findWeek(weekId)!!.templates.isEmpty())
    }

    @Test
    fun setWeekTemplatesRejectsDuplicates() = runBlocking {
        val plan = createSeededDraft()
        val useCase = SetWeekTemplatesUseCase(planRepository)

        val result = useCase(
            SetWeekTemplatesUseCase.Params(
                weekId = plan.weeks.first().id,
                templateIds = listOf("template-1", "template-1")
            )
        )

        assertTrue(result.isError)
    }

    @Test
    fun setWeekTemplatesRejectsMoreThanSeven() = runBlocking {
        val plan = createSeededDraft()
        val useCase = SetWeekTemplatesUseCase(planRepository)

        val result = useCase(
            SetWeekTemplatesUseCase.Params(
                weekId = plan.weeks.first().id,
                templateIds = (1..8).map { "template-$it" }
            )
        )

        assertTrue(result.isError)
    }

    // =========================================================================
    // LECTURA Y BORRADO
    // =========================================================================

    @Test
    fun getActivePlanReturnsTheDraftWithWeeksAndTemplates() = runBlocking {
        val plan = createSeededDraft()
        val useCase = GetActivePlanUseCase(planRepository)

        val result = useCase(GetActivePlanUseCase.Params(CLIENT_ID))

        assertTrue(result.isSuccess)
        val loaded = result.getOrNull()!!
        assertEquals(plan.id, loaded.id)
        assertEquals(plan.weeks.size, loaded.weeks.size)
        assertEquals(plan.weeks.first().id, loaded.weeks.first().id)
    }

    @Test
    fun getActivePlanReturnsNullWithoutPlan() = runBlocking {
        val useCase = GetActivePlanUseCase(planRepository)
        val result = useCase(GetActivePlanUseCase.Params(CLIENT_ID))

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull())
    }

    @Test
    fun getActivePlanRejectsABlankClient() = runBlocking {
        val useCase = GetActivePlanUseCase(planRepository)
        val result = useCase(GetActivePlanUseCase.Params("   "))

        assertTrue(result.isError)
    }

    @Test
    fun deleteDraftRemovesTheDraft() = runBlocking {
        val plan = createSeededDraft()
        val useCase = DeletePlanDraftUseCase(planRepository)

        val result = useCase(DeletePlanDraftUseCase.Params(plan.id))

        assertTrue(result.isSuccess)
        assertTrue(planRepository.getAll().isEmpty())
    }

    @Test
    fun deleteDraftRejectsAPublishedPlan() = runBlocking {
        val plan = createSeededDraft().copy(status = PlanStatus.PUBLISHED)
        planRepository.clear()
        planRepository.seed(plan)
        val useCase = DeletePlanDraftUseCase(planRepository)

        val result = useCase(DeletePlanDraftUseCase.Params(plan.id))

        assertTrue(result.isError)
        assertEquals(1, planRepository.getAll().size)
    }

    @Test
    fun deleteDraftRejectsAMissingPlan() = runBlocking {
        val useCase = DeletePlanDraftUseCase(planRepository)
        val result = useCase(DeletePlanDraftUseCase.Params("missing"))

        assertTrue(result.isError)
    }

    @Test
    fun deleteDraftRejectsABlankPlanId() = runBlocking {
        val useCase = DeletePlanDraftUseCase(planRepository)
        val result = useCase(DeletePlanDraftUseCase.Params("  "))

        assertTrue(result.isError)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private suspend fun createSeededDraft(): TrainingPlan {
        val result = generateUseCase()(
            GeneratePlanDraftUseCase.Params(
                clientId = CLIENT_ID,
                examDate = plusDays(start, 40),
                totalWeeks = 4
            )
        )
        assertTrue(result.isSuccess)
        return result.getOrNull()!!
    }

    private fun template(id: String, name: String): TrainingTemplate {
        val now = Clock.System.now()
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

    private fun templateIds(week: PlanWeek): List<String?> =
        week.templates.map { it.templateId }

    private fun plusDays(date: LocalDate, days: Int): LocalDate =
        LocalDate.fromEpochDays(date.toEpochDays() + days)

    private companion object {
        const val TRAINER_ID = "fake-trainer-1"
        const val CLIENT_ID = "fake-client-2"
    }
}
