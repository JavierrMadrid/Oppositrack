package com.oppositrack.domain

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingExercise
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.template.DuplicateGroupWeekUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * Tests de P-12 · duplicar la semana anterior de un grupo.
 * Fakes in-memory: sin red ni Supabase.
 */
class DuplicateGroupWeekUseCaseTest {

    private lateinit var trainingRepository: FakeTrainingRepository
    private lateinit var groupRepository: FakeGroupRepository
    private lateinit var userRepository: FakeUserRepository

    private fun useCase(sessionUserId: String? = TRAINER_ID): DuplicateGroupWeekUseCase =
        DuplicateGroupWeekUseCase(
            getCurrentUserUseCase = GetCurrentUserUseCase(
                authRepository = FakeAuthRepository(sessionUserId),
                userRepository = userRepository
            ),
            groupRepository = groupRepository,
            trainingRepository = trainingRepository
        )

    @BeforeTest
    fun setup() {
        trainingRepository = FakeTrainingRepository()
        trainingRepository.clear()
        groupRepository = FakeGroupRepository()
        userRepository = FakeUserRepository()
    }

    @AfterTest
    fun teardown() {
        trainingRepository.clear()
        groupRepository.clear()
        userRepository.clear()
    }

    // =========================================================================
    // DUPLICADO
    // =========================================================================

    @Test
    fun copiesTheWholeWeekWithExercisesAndKeepsTheGroupAndClient() = runBlocking {
        val sourceWeek = LocalDate(2026, 11, 30)
        seedTraining("source-1", "Fuerza A", LocalDate(2026, 11, 30), LocalTime(18, 0))
        seedTraining("source-2", "Fuerza B", LocalDate(2026, 12, 2), LocalTime(19, 0))
        seedTraining("source-3", "Fuerza C", LocalDate(2026, 12, 4), LocalTime(18, 30))
        trainingRepository.seedExercise(exercise("source-1", "Sentadillas", 0))
        trainingRepository.seedExercise(exercise("source-1", "Zancadas", 1))
        trainingRepository.seedExercise(exercise("source-2", "Press banca", 0))
        trainingRepository.seedExercise(exercise("source-3", "Remo", 0))

        val result = useCase()(DuplicateGroupWeekUseCase.Params(
            groupId = GROUP_ID,
            sourceWeekStart = sourceWeek
        ))

        assertTrue(result.isSuccess)
        assertEquals(3, result.getOrNull())
        assertEquals(1, trainingRepository.createTrainingsBatchCalls)
        assertEquals(6, trainingRepository.getAllTrainings().size)

        val copy = trainingRepository.getAllTrainings()
            .first { it.title == "Fuerza A" && it.id != "source-1" }

        assertNotEquals("source-1", copy.id)
        assertEquals(CLIENT_ID, copy.clientId)
        assertEquals(TRAINER_ID, copy.trainerId)
        assertEquals(GROUP_ID, copy.groupId)
        assertEquals(TEMPLATE_ID, copy.templateId)
        assertEquals("Descripción de Fuerza A", copy.description)
        assertEquals(TemplateDifficulty.INTERMEDIATE, copy.difficulty)
        assertEquals(TemplateCategory.STRENGTH, copy.category)
        assertEquals(50, copy.estimatedDuration)
        assertEquals(TrainingType.TRAINER_ASSIGNED, copy.trainingType)
        assertEquals(TrainingStatus.SCHEDULED, copy.status)
        assertNull(copy.rpe)
        assertNull(copy.sessionNotes)
        assertNull(copy.sleepQuality)
        assertNull(copy.painLevel)
        assertNull(copy.energyLevel)
        assertNull(copy.completedAt)
        assertNull(copy.startedAt)

        val localCopy = copy.scheduledDate.toLocalDateTime(APP_TIME_ZONE)
        assertEquals(LocalDate(2026, 12, 7), localCopy.date)
        assertEquals(LocalTime(18, 0), localCopy.time)

        val copyExercises = trainingRepository.getExercisesForTraining(copy.id)
        assertEquals(2, copyExercises.size)
        assertEquals(listOf("Sentadillas", "Zancadas"), copyExercises.map { it.exerciseName })
        assertTrue(copyExercises.none { it.isCompleted })
        assertTrue(copyExercises.none { it.completedAt != null })
    }

    @Test
    fun keepsTheWallClockHourAcrossDaylightSavingTime() = runBlocking {
        // Domingo 25/10/2026 cambia la hora en Europe/Madrid. El sábado 24 es
        // CEST (UTC+2) y el sábado 31, CET (UTC+1). La hora local debe seguir
        // siendo 18:00, no 17:00 ni 19:00.
        seedTraining("dst-source", "Sábado", LocalDate(2026, 10, 24), LocalTime(18, 0))

        val duplicated = useCase()(DuplicateGroupWeekUseCase.Params(
            groupId = GROUP_ID,
            sourceWeekStart = LocalDate(2026, 10, 19)
        )).getOrNull()!!

        assertEquals(1, duplicated)
        val copy = trainingRepository.getAllTrainings()
            .first { it.title == "Sábado" && it.id != "dst-source" }

        assertEquals(Instant.parse("2026-10-31T17:00:00Z"), copy.scheduledDate)
        val local = copy.scheduledDate.toLocalDateTime(APP_TIME_ZONE)
        assertEquals(LocalDate(2026, 10, 31), local.date)
        assertEquals(LocalTime(18, 0), local.time)
    }

    @Test
    fun returnsZeroForAnEmptyWeek() = runBlocking {
        val result = useCase()(DuplicateGroupWeekUseCase.Params(
            groupId = GROUP_ID,
            sourceWeekStart = LocalDate(2026, 10, 5)
        ))

        assertTrue(result.isSuccess)
        assertEquals(0, result.getOrNull())
        assertEquals(0, trainingRepository.createTrainingsBatchCalls)
    }

    @Test
    fun skipsNotesInsteadOfDuplicatingThem() = runBlocking {
        seedTraining("source-1", "Fuerza", LocalDate(2026, 11, 30), LocalTime(18, 0))
        trainingRepository.seed(
            baseTraining("note-1", "Aviso", LocalDate(2026, 12, 1), LocalTime(9, 0))
                .copy(
                    trainingType = TrainingType.NOTE,
                    color = "#E53935",
                    difficulty = null,
                    category = null,
                    estimatedDuration = null,
                    templateId = null
                )
        )

        val duplicated = useCase()(DuplicateGroupWeekUseCase.Params(
            groupId = GROUP_ID,
            sourceWeekStart = LocalDate(2026, 11, 30)
        )).getOrNull()!!

        assertEquals(1, duplicated)
        assertTrue(trainingRepository.getAllTrainings().none { it.title == "Aviso" && it.id != "note-1" })
    }

    // =========================================================================
    // VALIDACIONES Y ERRORES
    // =========================================================================

    @Test
    fun rejectsAGroupFromAnotherTrainer() = runBlocking {
        val foreignGroup = groupRepository.createGroup(
            trainerId = "fake-trainer-2",
            name = "Grupo ajeno",
            description = null,
            maxMembers = null,
            oppositionTypeId = null
        ).getOrNull()!!

        val result = useCase()(DuplicateGroupWeekUseCase.Params(
            groupId = foreignGroup.id,
            sourceWeekStart = LocalDate(2026, 11, 30)
        ))

        assertTrue(result.isError)
        assertTrue(result.toString().contains("no es tuyo"))
    }

    @Test
    fun rejectsANonTrainerSession() = runBlocking {
        val result = useCase(sessionUserId = CLIENT_ID)(DuplicateGroupWeekUseCase.Params(
            groupId = GROUP_ID,
            sourceWeekStart = LocalDate(2026, 11, 30)
        ))

        assertTrue(result.isError)
        assertTrue(result.toString().contains("Solo un entrenador"))
    }

    @Test
    fun propagatesBatchErrorsWithoutPartialCopies() = runBlocking {
        seedTraining("source-1", "Fuerza A", LocalDate(2026, 11, 30), LocalTime(18, 0))
        seedTraining("source-2", "Fuerza B", LocalDate(2026, 12, 2), LocalTime(18, 0))
        trainingRepository.failCreateTrainingsBatch = IllegalStateException("Fallo simulado")

        val result = useCase()(DuplicateGroupWeekUseCase.Params(
            groupId = GROUP_ID,
            sourceWeekStart = LocalDate(2026, 11, 30)
        ))

        assertTrue(result.isError)
        assertEquals(2, trainingRepository.getAllTrainings().size)
        assertEquals(1, trainingRepository.createTrainingsBatchCalls)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun seedTraining(
        id: String,
        title: String,
        date: LocalDate,
        time: LocalTime
    ) {
        trainingRepository.seed(baseTraining(id, title, date, time))
    }

    private fun baseTraining(
        id: String,
        title: String,
        date: LocalDate,
        time: LocalTime
    ): Training {
        val instant = LocalDateTime(date, time).toInstant(APP_TIME_ZONE)
        val now = Instant.parse("2026-01-01T00:00:00Z")
        return Training(
            id = id,
            clientId = CLIENT_ID,
            trainerId = TRAINER_ID,
            groupId = GROUP_ID,
            trainingType = TrainingType.TRAINER_ASSIGNED,
            title = title,
            description = "Descripción de " + title,
            templateId = TEMPLATE_ID,
            difficulty = TemplateDifficulty.INTERMEDIATE,
            category = TemplateCategory.STRENGTH,
            estimatedDuration = 50,
            scheduledDate = instant,
            status = TrainingStatus.COMPLETED,
            createdAt = now,
            updatedAt = now,
            completedAt = instant,
            rpe = 8,
            sessionNotes = "Sensaciones buenas",
            sleepQuality = 4,
            painLevel = 2,
            energyLevel = 3
        )
    }

    private fun exercise(trainingId: String, name: String, order: Int) = TrainingExercise(
        id = "exercise-" + trainingId + "-" + order,
        trainingId = trainingId,
        exerciseName = name,
        sets = 3,
        repetitions = 8,
        orderIndex = order,
        isCompleted = true,
        completedAt = Instant.parse("2026-01-01T00:00:00Z")
    )

    companion object {
        private const val TRAINER_ID = "fake-trainer-1"
        private const val CLIENT_ID = "fake-client-1"
        private const val GROUP_ID = "fake-group-1"
        private const val TEMPLATE_ID = "fake-template-1"
    }
}
