package com.oppositrack.domain

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.TrainingExercise
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.training.CreateTrainingUseCase
import com.oppositrack.domain.usecase.training.DuplicateTrainingUseCase
import com.oppositrack.domain.usecase.training.GetTrainingDetailUseCase
import com.oppositrack.domain.usecase.training.UpdateTrainingFeedbackUseCase
import com.oppositrack.domain.usecase.user.GetUserByIdUseCase
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/**
 * Tests for F-14 (duplicar entrenamiento).
 *
 * Covers the client/trainer destination rules over in-memory fakes.
 */
class DuplicateTrainingUseCaseTest {

    private lateinit var trainingRepository: FakeTrainingRepository
    private lateinit var userRepository: FakeUserRepository
    private lateinit var useCase: DuplicateTrainingUseCase

    @BeforeTest
    fun setup() {
        trainingRepository = FakeTrainingRepository()
        userRepository = FakeUserRepository()
        useCase = DuplicateTrainingUseCase(
            getTrainingDetailUseCase = GetTrainingDetailUseCase(trainingRepository),
            getUserByIdUseCase = GetUserByIdUseCase(userRepository),
            createTrainingUseCase = CreateTrainingUseCase(trainingRepository)
        )
    }

    @AfterTest
    fun teardown() {
        trainingRepository.clear()
        userRepository.reset()
    }

    private suspend fun createTraining(
        clientId: String,
        trainerId: String?,
        type: TrainingType,
        title: String = "Sesión",
        physicalTestId: String? = null,
        groupId: String? = null,
        templateId: String? = null,
        exercises: List<TrainingExercise> = emptyList()
    ) = trainingRepository.createTraining(
        clientId = clientId,
        trainerId = trainerId,
        groupId = groupId,
        trainingType = type,
        title = title,
        description = "Descripción",
        physicalTestId = physicalTestId,
        templateId = templateId,
        scheduledDate = Clock.System.now(),
        exercises = exercises
    ).getOrNull()!!

    // =========================================================================
    // CLIENT
    // =========================================================================

    @Test
    fun `client duplicating FREE gets a FREE training without trainer`() = runBlocking {
        val targetDate = Clock.System.now() + 3.days

        val result = useCase(
            DuplicateTrainingUseCase.Params(
                trainingId = "fake-training-1",
                currentUserId = "fake-client-1",
                targetDate = targetDate
            )
        )

        assertTrue(result.isSuccess)
        val copy = result.getOrNull()!!
        assertEquals(TrainingType.FREE, copy.trainingType)
        assertEquals("fake-client-1", copy.clientId)
        assertNull(copy.trainerId)
        assertNull(copy.physicalTestId)
        assertEquals("Morning Cardio Session", copy.title)
        assertEquals(targetDate, copy.scheduledDate)
        assertTrue(copy.id != "fake-training-1")
    }

    @Test
    fun `client duplicating TRAINER_ASSIGNED gets a FREE training`() = runBlocking {
        val source = createTraining(
            clientId = "fake-client-1",
            trainerId = "fake-trainer-1",
            type = TrainingType.TRAINER_ASSIGNED,
            title = "Fuerza asignada"
        )

        val result = useCase(
            DuplicateTrainingUseCase.Params(
                trainingId = source.id,
                currentUserId = "fake-client-1",
                targetDate = Clock.System.now() + 1.days
            )
        )

        assertTrue(result.isSuccess)
        val copy = result.getOrNull()!!
        assertEquals(TrainingType.FREE, copy.trainingType)
        assertNull(copy.trainerId)
        assertNull(copy.templateId)
        assertEquals("fake-client-1", copy.clientId)
    }

    @Test
    fun `client duplicating TEST_SIMULATION keeps type and physical test`() = runBlocking {
        val result = useCase(
            DuplicateTrainingUseCase.Params(
                trainingId = "fake-training-2",
                currentUserId = "fake-client-1",
                targetDate = Clock.System.now() + 2.days
            )
        )

        assertTrue(result.isSuccess)
        val copy = result.getOrNull()!!
        assertEquals(TrainingType.TEST_SIMULATION, copy.trainingType)
        assertEquals("fake-physical-test-1", copy.physicalTestId)
        assertNull(copy.trainerId)
        assertEquals("fake-client-1", copy.clientId)
    }

    // =========================================================================
    // TRAINER
    // =========================================================================

    @Test
    fun `trainer duplicating a client's FREE training gets TRAINER_ASSIGNED`() = runBlocking {
        // FREE training of fake-client-2, whose trainer is fake-trainer-1.
        val source = createTraining(
            clientId = "fake-client-2",
            trainerId = null,
            type = TrainingType.FREE,
            title = "Rodaje libre"
        )

        val result = useCase(
            DuplicateTrainingUseCase.Params(
                trainingId = source.id,
                currentUserId = "fake-trainer-1",
                targetDate = Clock.System.now() + 4.days
            )
        )

        assertTrue(result.isSuccess)
        val copy = result.getOrNull()!!
        assertEquals(TrainingType.TRAINER_ASSIGNED, copy.trainingType)
        assertEquals("fake-client-2", copy.clientId)
        assertEquals("fake-trainer-1", copy.trainerId)
        assertNull(copy.physicalTestId)
    }

    @Test
    fun `trainer duplicating TEST_SIMULATION keeps the type`() = runBlocking {
        val result = useCase(
            DuplicateTrainingUseCase.Params(
                trainingId = "fake-training-2",
                currentUserId = "fake-trainer-1",
                targetDate = Clock.System.now() + 5.days
            )
        )

        assertTrue(result.isSuccess)
        val copy = result.getOrNull()!!
        assertEquals(TrainingType.TEST_SIMULATION, copy.trainingType)
        assertEquals("fake-physical-test-1", copy.physicalTestId)
        assertEquals("fake-client-1", copy.clientId)
        assertEquals("fake-trainer-1", copy.trainerId)
    }

    // =========================================================================
    // ERRORS
    // =========================================================================

    @Test
    fun `NOTE trainings cannot be duplicated`() = runBlocking {
        val note = createTraining(
            clientId = "fake-client-1",
            trainerId = null,
            type = TrainingType.NOTE,
            title = "Nota personal"
        )

        val result = useCase(
            DuplicateTrainingUseCase.Params(
                trainingId = note.id,
                currentUserId = "fake-client-1",
                targetDate = Clock.System.now()
            )
        )

        assertTrue(result.isError)
        assertNotNull((result as Result.Error).message)
        Unit
    }

    @Test
    fun `a foreign user cannot duplicate the training`() = runBlocking {
        val result = useCase(
            DuplicateTrainingUseCase.Params(
                trainingId = "fake-training-1",
                currentUserId = "fake-client-2", // neither client nor trainer
                targetDate = Clock.System.now()
            )
        )

        assertTrue(result.isError)
        assertNotNull((result as Result.Error).message)
        Unit
    }

    @Test
    fun `rejects blank ids`() = runBlocking {
        assertTrue(
            useCase(
                DuplicateTrainingUseCase.Params("", "fake-client-1", Clock.System.now())
            ).isError
        )
        assertTrue(
            useCase(
                DuplicateTrainingUseCase.Params("fake-training-1", "  ", Clock.System.now())
            ).isError
        )
    }

    // =========================================================================
    // COPY DETAILS
    // =========================================================================

    @Test
    fun `exercises are copied in the same order with new ids`() = runBlocking {
        val source = createTraining(
            clientId = "fake-client-1",
            trainerId = null,
            type = TrainingType.FREE,
            title = "Circuito",
            exercises = listOf(
                TrainingExercise(
                    id = "",
                    trainingId = "",
                    exerciseName = "Press banca",
                    sets = 3,
                    repetitions = 10,
                    orderIndex = 0
                ),
                TrainingExercise(
                    id = "",
                    trainingId = "",
                    exerciseName = "Dominadas",
                    sets = 4,
                    repetitions = 6,
                    orderIndex = 1
                ),
                TrainingExercise(
                    id = "",
                    trainingId = "",
                    exerciseName = "Plancha",
                    notes = "30 s",
                    orderIndex = 2
                )
            )
        )

        val result = useCase(
            DuplicateTrainingUseCase.Params(
                trainingId = source.id,
                currentUserId = "fake-client-1",
                targetDate = Clock.System.now() + 1.days
            )
        )

        assertTrue(result.isSuccess)
        val copy = result.getOrNull()!!
        assertEquals(
            listOf("Press banca", "Dominadas", "Plancha"),
            copy.exercises.map { it.exerciseName }
        )
        assertEquals(listOf(0, 1, 2), copy.exercises.map { it.orderIndex })
        assertEquals(3, copy.exercises.map { it.sets }.first())
        copy.exercises.forEach { exercise ->
            assertEquals(copy.id, exercise.trainingId)
            assertTrue(exercise.id.isNotBlank())
            assertTrue(!exercise.isCompleted)
        }
        val sourceIds = source.exercises.map { it.id }.toSet()
        assertTrue(copy.exercises.none { it.id in sourceIds })
    }

    @Test
    fun `feedback and comments are not copied`() = runBlocking {
        UpdateTrainingFeedbackUseCase(trainingRepository)(
            UpdateTrainingFeedbackUseCase.Params(
                trainingId = "fake-training-1",
                rpe = 9,
                sessionNotes = "Muy duro",
                sleepQuality = 2,
                painLevel = 4,
                energyLevel = 1
            )
        )
        trainingRepository.addComment(
            trainingId = "fake-training-1",
            authorId = "fake-trainer-1",
            content = "Buen trabajo"
        )

        val result = useCase(
            DuplicateTrainingUseCase.Params(
                trainingId = "fake-training-1",
                currentUserId = "fake-client-1",
                targetDate = Clock.System.now() + 1.days
            )
        )

        assertTrue(result.isSuccess)
        val copy = result.getOrNull()!!
        assertNull(copy.rpe)
        assertNull(copy.sessionNotes)
        assertNull(copy.sleepQuality)
        assertNull(copy.painLevel)
        assertNull(copy.energyLevel)
        assertTrue(copy.comments.isEmpty())
    }
}
