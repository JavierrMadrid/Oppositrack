package com.oppositrack.domain

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeTrainingTemplateRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.TemplateExercise
import com.oppositrack.domain.model.TrainingTemplate
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.template.AssignTemplateForWeeksUseCase
import com.oppositrack.domain.usecase.template.AssignTemplateUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toInstant

/**
 * Tests de P-12 · asignación masiva de una plantilla durante N semanas.
 * Fakes in-memory: sin red ni Supabase.
 */
class AssignTemplateForWeeksUseCaseTest {

    private lateinit var templateRepository: FakeTrainingTemplateRepository
    private lateinit var userRepository: FakeUserRepository

    private fun useCase(sessionUserId: String? = TRAINER_ID): AssignTemplateForWeeksUseCase =
        AssignTemplateForWeeksUseCase(
            getCurrentUserUseCase = GetCurrentUserUseCase(
                authRepository = FakeAuthRepository(sessionUserId),
                userRepository = userRepository
            ),
            assignTemplateUseCase = AssignTemplateUseCase(templateRepository)
        )

    @BeforeTest
    fun setup() {
        templateRepository = FakeTrainingTemplateRepository()
        userRepository = FakeUserRepository()
        templateRepository.seed(template())
    }

    @AfterTest
    fun teardown() {
        templateRepository.clear()
        userRepository.clear()
    }

    // =========================================================================
    // FECHAS
    // =========================================================================

    @Test
    fun createsTwelveDatesAcrossMonthsAndYearBoundary() = runBlocking {
        val result = useCase()(params(
            startDate = LocalDate(2026, 12, 14),
            weeks = 4,
            days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
        ))

        assertTrue(result.isSuccess)
        val summary = result.getOrNull()!!
        assertEquals(12, summary.dates.size)
        assertEquals(12, summary.createdCount)
        assertTrue(summary.failedDates.isEmpty())
        assertEquals(LocalDate(2026, 12, 14), summary.dates.first())
        assertEquals(LocalDate(2026, 12, 16), summary.dates[1])
        assertEquals(LocalDate(2026, 12, 18), summary.dates[2])
        assertEquals(LocalDate(2027, 1, 8), summary.dates.last())
        assertEquals(12, templateRepository.assignCalls)
    }

    @Test
    fun discardsDatesBeforeStartDate() = runBlocking {
        // Miércoles 16/12/2026: el lunes de esa semana ya pasó.
        val summary = useCase()(params(
            startDate = LocalDate(2026, 12, 16),
            weeks = 1,
            days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
        )).getOrNull()!!

        assertEquals(
            listOf(LocalDate(2026, 12, 16), LocalDate(2026, 12, 18)),
            summary.dates
        )
        assertEquals(2, summary.createdCount)
    }

    @Test
    fun keepsTheConfiguredLocalTimeInWinterAndSummer() = runBlocking {
        useCase()(params(
            startDate = LocalDate(2026, 12, 14),
            weeks = 1,
            days = setOf(DayOfWeek.MONDAY),
            hour = 18,
            minute = 30
        ))
        assertEquals(
            Instant.parse("2026-12-14T17:30:00Z"),
            templateRepository.assignedDates.single()
        )

        templateRepository.assignedDates.clear()
        useCase()(params(
            startDate = LocalDate(2026, 7, 6),
            weeks = 1,
            days = setOf(DayOfWeek.MONDAY),
            hour = 18,
            minute = 30
        ))
        assertEquals(
            Instant.parse("2026-07-06T16:30:00Z"),
            templateRepository.assignedDates.single()
        )
    }

    @Test
    fun usesMondayOfTheWeekAsOrigin() = runBlocking {
        // Jueves: el lunes se descarta, el viernes de esa misma semana entra.
        val summary = useCase()(params(
            startDate = LocalDate(2026, 12, 17),
            weeks = 1,
            days = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)
        )).getOrNull()!!

        assertEquals(listOf(LocalDate(2026, 12, 18)), summary.dates)
    }

    // =========================================================================
    // DESTINATARIOS
    // =========================================================================

    @Test
    fun failsWithoutRecipients() = runBlocking {
        val result = useCase()(params(
            startDate = LocalDate(2026, 12, 14),
            weeks = 1,
            days = setOf(DayOfWeek.MONDAY),
            clientIds = null,
            groupIds = null
        ))

        assertTrue(result.isError)
        assertTrue(result.toString().contains("cliente o grupo"))
    }

    @Test
    fun createsOneTrainingPerGroupMemberAndKeepsTheGroup() = runBlocking {
        templateRepository.groupMembers = mapOf(
            GROUP_ID to listOf(CLIENT_ID, CLIENT_2_ID)
        )

        val summary = useCase()(params(
            startDate = LocalDate(2026, 12, 14),
            weeks = 1,
            days = setOf(DayOfWeek.MONDAY),
            clientIds = null,
            groupIds = listOf(GROUP_ID)
        )).getOrNull()!!

        assertEquals(2, summary.createdCount)
        assertEquals(2, templateRepository.createdTrainings.size)
        assertTrue(templateRepository.createdTrainings.all { it.groupId == GROUP_ID })
        assertEquals(
            setOf(CLIENT_ID, CLIENT_2_ID),
            templateRepository.createdTrainings.map { it.clientId }.toSet()
        )
    }

    // =========================================================================
    // VALIDACIONES
    // =========================================================================

    @Test
    fun failsWithEmptyDays() = runBlocking {
        val result = useCase()(params(
            startDate = LocalDate(2026, 12, 14),
            weeks = 1,
            days = emptySet()
        ))

        assertTrue(result.isError)
        assertTrue(result.toString().contains("al menos un día"))
    }

    @Test
    fun failsWhenWeeksAreOutOfRange() = runBlocking {
        val zero = useCase()(params(
            startDate = LocalDate(2026, 12, 14),
            weeks = 0,
            days = setOf(DayOfWeek.MONDAY)
        ))
        val thirteen = useCase()(params(
            startDate = LocalDate(2026, 12, 14),
            weeks = 13,
            days = setOf(DayOfWeek.MONDAY)
        ))

        assertTrue(zero.isError)
        assertTrue(thirteen.isError)
        assertTrue(zero.toString().contains("entre 1 y 12"))
    }

    @Test
    fun failsWithInvalidHourOrMinute() = runBlocking {
        val badHour = useCase()(params(
            startDate = LocalDate(2026, 12, 14),
            weeks = 1,
            days = setOf(DayOfWeek.MONDAY),
            hour = 24
        ))
        val badMinute = useCase()(params(
            startDate = LocalDate(2026, 12, 14),
            weeks = 1,
            days = setOf(DayOfWeek.MONDAY),
            minute = 60
        ))

        assertTrue(badHour.isError)
        assertTrue(badMinute.isError)
    }

    @Test
    fun requiresTheSessionTrainer() = runBlocking {
        val mismatched = useCase()(params(
            startDate = LocalDate(2026, 12, 14),
            weeks = 1,
            days = setOf(DayOfWeek.MONDAY),
            trainerId = "fake-trainer-2"
        ))
        val notTrainer = useCase(sessionUserId = CLIENT_ID)(params(
            startDate = LocalDate(2026, 12, 14),
            weeks = 1,
            days = setOf(DayOfWeek.MONDAY),
            trainerId = CLIENT_ID
        ))

        assertTrue(mismatched.isError)
        assertTrue(notTrainer.isError)
        assertTrue(notTrainer.toString().contains("Solo un entrenador"))
    }

    @Test
    fun worksWithoutSession() = runBlocking {
        val result = useCase(sessionUserId = null)(params(
            startDate = LocalDate(2026, 12, 14),
            weeks = 1,
            days = setOf(DayOfWeek.MONDAY)
        ))

        assertTrue(result.isError)
        assertTrue(result.toString().contains("inicia sesión"))
    }

    // =========================================================================
    // FALLOS PARCIALES
    // =========================================================================

    @Test
    fun keepsGoingWhenOneDateFails() = runBlocking {
        val failingDate = LocalDate(2026, 12, 16)
        templateRepository.failAssignDates = setOf(
            LocalDateTime(failingDate, LocalTime(18, 0)).toInstant(APP_TIME_ZONE)
        )

        val result = useCase()(params(
            startDate = LocalDate(2026, 12, 14),
            weeks = 1,
            days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
        ))

        assertTrue(result.isSuccess)
        val summary = result.getOrNull()!!
        assertEquals(3, summary.dates.size)
        assertEquals(2, summary.createdCount)
        assertEquals(listOf(failingDate), summary.failedDates)
        assertEquals(3, templateRepository.assignCalls)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun params(
        startDate: LocalDate,
        weeks: Int,
        days: Set<DayOfWeek>,
        clientIds: List<String>? = listOf(CLIENT_ID),
        groupIds: List<String>? = null,
        trainerId: String = TRAINER_ID,
        hour: Int = 18,
        minute: Int = 0
    ) = AssignTemplateForWeeksUseCase.Params(
        templateId = TEMPLATE_ID,
        trainerId = trainerId,
        groupIds = groupIds,
        clientIds = clientIds,
        startDate = startDate,
        weeks = weeks,
        daysOfWeek = days,
        hour = hour,
        minute = minute
    )

    private fun template() = TrainingTemplate(
        id = TEMPLATE_ID,
        trainerId = TRAINER_ID,
        name = "Fuerza base",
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
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2026-01-01T00:00:00Z")
    )

    companion object {
        private const val TRAINER_ID = "fake-trainer-1"
        private const val CLIENT_ID = "fake-client-1"
        private const val CLIENT_2_ID = "fake-client-2"
        private const val GROUP_ID = "fake-group-1"
        private const val TEMPLATE_ID = "fake-template-1"
    }
}
