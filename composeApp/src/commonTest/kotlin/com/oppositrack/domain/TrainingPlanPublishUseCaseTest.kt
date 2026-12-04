package com.oppositrack.domain

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeTrainingPlanRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.PlanStatus
import com.oppositrack.domain.model.PlanWeek
import com.oppositrack.domain.model.PlanWeekTemplate
import com.oppositrack.domain.model.TrainingBlock
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.plan.GetActivePlanUseCase
import com.oppositrack.domain.usecase.plan.GetPublishedPlanForClientUseCase
import com.oppositrack.domain.usecase.plan.PublishPlanUseCase
import com.oppositrack.domain.usecase.plan.UnpublishPlanUseCase
import com.oppositrack.domain.util.currentWeekStart
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate

/**
 * Tests de publicación y despublicación del plan semanal (P-10) con fakes
 * in-memory: sin red ni Supabase.
 *
 * Cubren la transición DRAFT -> PUBLISHED -> DRAFT, los estados inválidos, la
 * validación de sesión (solo entrenador publica; solo el cliente dueño lee su
 * plan publicado), la ocultación del DRAFT y la resolución de trainerName.
 */
class TrainingPlanPublishUseCaseTest {

    private lateinit var planRepository: FakeTrainingPlanRepository
    private lateinit var userRepository: FakeUserRepository

    private val start: LocalDate = currentWeekStart()

    @BeforeTest
    fun setup() {
        planRepository = FakeTrainingPlanRepository()
        userRepository = FakeUserRepository()
    }

    @AfterTest
    fun teardown() {
        planRepository.clear()
        userRepository.clear()
    }

    // =========================================================================
    // PUBLICAR
    // =========================================================================

    @Test
    fun publishMovesADraftToPublished() = runBlocking {
        planRepository.seed(plan(status = PlanStatus.DRAFT))

        val result = publishUseCase()(PublishPlanUseCase.Params("plan-1"))

        assertTrue(result.isSuccess)
        val published = result.getOrNull()!!
        assertEquals(PlanStatus.PUBLISHED, published.status)
        assertEquals(PlanStatus.PUBLISHED, planRepository.getAll().single().status)
    }

    @Test
    fun publishKeepsWeeksAndResolvesTheTrainerName() = runBlocking {
        planRepository.trainerNames[TRAINER_ID] = "Marta Ruiz"
        planRepository.seed(plan(status = PlanStatus.DRAFT, weeks = listOf(sampleWeek())))

        val published = publishUseCase()(PublishPlanUseCase.Params("plan-1")).getOrNull()!!

        assertEquals(1, published.weeks.size)
        assertEquals("Marta Ruiz", published.trainerName)
    }

    @Test
    fun publishRejectsANonTrainerSession() = runBlocking {
        planRepository.seed(plan(status = PlanStatus.DRAFT))

        val result = publishUseCase(sessionUserId = CLIENT_ID)(
            PublishPlanUseCase.Params("plan-1")
        )

        assertTrue(result.isError)
        assertEquals(PlanStatus.DRAFT, planRepository.getAll().single().status)
    }

    @Test
    fun publishRejectsAnAlreadyPublishedPlan() = runBlocking {
        planRepository.seed(plan(status = PlanStatus.PUBLISHED))

        val result = publishUseCase()(PublishPlanUseCase.Params("plan-1"))

        assertTrue(result.isError)
        assertTrue(result.exceptionOrNull()?.message?.contains("borrador") == true)
        assertEquals(PlanStatus.PUBLISHED, planRepository.getAll().single().status)
    }

    @Test
    fun publishRejectsAnArchivedPlan() = runBlocking {
        planRepository.seed(plan(status = PlanStatus.ARCHIVED))

        val result = publishUseCase()(PublishPlanUseCase.Params("plan-1"))

        assertTrue(result.isError)
        assertEquals(PlanStatus.ARCHIVED, planRepository.getAll().single().status)
    }

    @Test
    fun publishRejectsAMissingPlan() = runBlocking {
        val result = publishUseCase()(PublishPlanUseCase.Params("missing"))

        assertTrue(result.isError)
        assertTrue(planRepository.getAll().isEmpty())
    }

    @Test
    fun publishRejectsABlankPlanId() = runBlocking {
        planRepository.seed(plan(status = PlanStatus.DRAFT))

        val result = publishUseCase()(PublishPlanUseCase.Params("   "))

        assertTrue(result.isError)
        assertEquals(PlanStatus.DRAFT, planRepository.getAll().single().status)
    }

    @Test
    fun publishPropagatesRepositoryErrors() = runBlocking {
        planRepository.seed(plan(status = PlanStatus.DRAFT))
        planRepository.failPublish = IllegalStateException("boom")

        val result = publishUseCase()(PublishPlanUseCase.Params("plan-1"))

        assertTrue(result.isError)
        assertEquals("Error simulado al publicar el plan", result.messageOrNull())
    }

    // =========================================================================
    // DESPUBLICAR
    // =========================================================================

    @Test
    fun unpublishReturnsAPublishedPlanToDraft() = runBlocking {
        planRepository.seed(plan(status = PlanStatus.PUBLISHED))

        val result = unpublishUseCase()(UnpublishPlanUseCase.Params("plan-1"))

        assertTrue(result.isSuccess)
        assertEquals(PlanStatus.DRAFT, result.getOrNull()!!.status)
        assertEquals(PlanStatus.DRAFT, planRepository.getAll().single().status)
    }

    @Test
    fun unpublishRejectsANonTrainerSession() = runBlocking {
        planRepository.seed(plan(status = PlanStatus.PUBLISHED))

        val result = unpublishUseCase(sessionUserId = CLIENT_ID)(
            UnpublishPlanUseCase.Params("plan-1")
        )

        assertTrue(result.isError)
        assertEquals(PlanStatus.PUBLISHED, planRepository.getAll().single().status)
    }

    @Test
    fun unpublishRejectsADraft() = runBlocking {
        planRepository.seed(plan(status = PlanStatus.DRAFT))

        val result = unpublishUseCase()(UnpublishPlanUseCase.Params("plan-1"))

        assertTrue(result.isError)
        assertTrue(result.exceptionOrNull()?.message?.contains("publicado") == true)
        assertEquals(PlanStatus.DRAFT, planRepository.getAll().single().status)
    }

    @Test
    fun unpublishRejectsAnArchivedPlan() = runBlocking {
        planRepository.seed(plan(status = PlanStatus.ARCHIVED))

        val result = unpublishUseCase()(UnpublishPlanUseCase.Params("plan-1"))

        assertTrue(result.isError)
        assertEquals(PlanStatus.ARCHIVED, planRepository.getAll().single().status)
    }

    @Test
    fun unpublishRejectsAMissingPlan() = runBlocking {
        val result = unpublishUseCase()(UnpublishPlanUseCase.Params("missing"))

        assertTrue(result.isError)
    }

    @Test
    fun unpublishRejectsABlankPlanId() = runBlocking {
        val result = unpublishUseCase()(UnpublishPlanUseCase.Params("   "))

        assertTrue(result.isError)
    }

    @Test
    fun unpublishPropagatesRepositoryErrors() = runBlocking {
        planRepository.seed(plan(status = PlanStatus.PUBLISHED))
        planRepository.failUnpublish = IllegalStateException("boom")

        val result = unpublishUseCase()(UnpublishPlanUseCase.Params("plan-1"))

        assertTrue(result.isError)
        assertEquals("Error simulado al despublicar el plan", result.messageOrNull())
    }

    // =========================================================================
    // VISTA DEL CLIENTE
    // =========================================================================

    @Test
    fun clientSeesThePublishedPlanWithWeeksAndTrainerName() = runBlocking {
        planRepository.trainerNames[TRAINER_ID] = "Marta Ruiz"
        planRepository.seed(
            plan(
                status = PlanStatus.PUBLISHED,
                weeks = listOf(sampleWeek())
            )
        )

        val result = getPublishedUseCase()(
            GetPublishedPlanForClientUseCase.Params(CLIENT_ID)
        )

        assertTrue(result.isSuccess)
        val published = result.getOrNull()
        assertNotNull(published)
        assertEquals("plan-1", published.id)
        assertEquals(PlanStatus.PUBLISHED, published.status)
        assertEquals(1, published.weeks.size)
        assertEquals("template-1", published.weeks.first().templates.first().templateId)
        assertEquals("Marta Ruiz", published.trainerName)
    }

    @Test
    fun clientDoesNotSeeADraftPlan() = runBlocking {
        planRepository.seed(plan(status = PlanStatus.DRAFT, weeks = listOf(sampleWeek())))

        val result = getPublishedUseCase()(
            GetPublishedPlanForClientUseCase.Params(CLIENT_ID)
        )

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull())
    }

    @Test
    fun clientSeesNullWithoutAnyPlan() = runBlocking {
        val result = getPublishedUseCase()(
            GetPublishedPlanForClientUseCase.Params(CLIENT_ID)
        )

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull())
    }

    @Test
    fun getPublishedRejectsATrainerSession() = runBlocking {
        planRepository.seed(plan(status = PlanStatus.PUBLISHED))

        val result = getPublishedUseCase(sessionUserId = TRAINER_ID)(
            GetPublishedPlanForClientUseCase.Params(CLIENT_ID)
        )

        assertTrue(result.isError)
    }

    @Test
    fun getPublishedRejectsAnotherClient() = runBlocking {
        planRepository.seed(plan(status = PlanStatus.PUBLISHED))

        // fake-client-1 es cliente, pero no es el dueño del plan.
        val result = getPublishedUseCase(sessionUserId = "fake-client-1")(
            GetPublishedPlanForClientUseCase.Params(CLIENT_ID)
        )

        assertTrue(result.isError)
    }

    @Test
    fun getPublishedRejectsABlankClientId() = runBlocking {
        val result = getPublishedUseCase()(
            GetPublishedPlanForClientUseCase.Params("   ")
        )

        assertTrue(result.isError)
    }

    @Test
    fun getPublishedPropagatesRepositoryErrors() = runBlocking {
        planRepository.failGetPublished = IllegalStateException("boom")

        val result = getPublishedUseCase()(
            GetPublishedPlanForClientUseCase.Params(CLIENT_ID)
        )

        assertTrue(result.isError)
        assertEquals("Error simulado al cargar el plan publicado", result.messageOrNull())
    }

    @Test
    fun activePlanReadAlsoResolvesTheTrainerName() = runBlocking {
        planRepository.trainerNames[TRAINER_ID] = "Marta Ruiz"
        planRepository.seed(plan(status = PlanStatus.PUBLISHED))

        val result = GetActivePlanUseCase(planRepository)(
            GetActivePlanUseCase.Params(CLIENT_ID)
        )

        assertTrue(result.isSuccess)
        assertEquals("Marta Ruiz", result.getOrNull()?.trainerName)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun publishUseCase(
        sessionUserId: String? = TRAINER_ID
    ): PublishPlanUseCase = PublishPlanUseCase(
        getCurrentUserUseCase = currentUserUseCase(sessionUserId),
        trainingPlanRepository = planRepository
    )

    private fun unpublishUseCase(
        sessionUserId: String? = TRAINER_ID
    ): UnpublishPlanUseCase = UnpublishPlanUseCase(
        getCurrentUserUseCase = currentUserUseCase(sessionUserId),
        trainingPlanRepository = planRepository
    )

    private fun getPublishedUseCase(
        sessionUserId: String? = CLIENT_ID
    ): GetPublishedPlanForClientUseCase = GetPublishedPlanForClientUseCase(
        getCurrentUserUseCase = currentUserUseCase(sessionUserId),
        trainingPlanRepository = planRepository
    )

    private fun currentUserUseCase(sessionUserId: String?) = GetCurrentUserUseCase(
        authRepository = FakeAuthRepository(sessionUserId),
        userRepository = userRepository
    )

    private fun plan(
        status: PlanStatus,
        weeks: List<PlanWeek> = emptyList()
    ): TrainingPlan = TrainingPlan(
        id = "plan-1",
        clientId = CLIENT_ID,
        trainerId = TRAINER_ID,
        name = "Plan hacia 31/12/2026",
        examDate = plusDays(start, 27),
        startDate = start,
        totalWeeks = 4,
        status = status,
        weeks = weeks
    )

    private fun sampleWeek(): PlanWeek = PlanWeek(
        id = "week-1",
        planId = "plan-1",
        weekNumber = 1,
        weekStart = start,
        block = TrainingBlock.BASE,
        focus = "Base aeróbica",
        templates = listOf(
            PlanWeekTemplate(
                id = "plan-template-1",
                planWeekId = "week-1",
                templateId = "template-1",
                sortOrder = 0
            )
        )
    )

    private fun plusDays(date: LocalDate, days: Int): LocalDate =
        LocalDate.fromEpochDays(date.toEpochDays() + days)

    private fun Result<*>.messageOrNull(): String? =
        (this as? Result.Error)?.message

    private companion object {
        const val TRAINER_ID = "fake-trainer-1"
        const val CLIENT_ID = "fake-client-2"
    }
}
