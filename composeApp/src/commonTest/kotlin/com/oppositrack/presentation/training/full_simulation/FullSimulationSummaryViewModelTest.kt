package com.oppositrack.presentation.training.full_simulation

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeCallScoringRepository
import com.oppositrack.data.repository.fake.FakeOppositionCallRepository
import com.oppositrack.data.repository.fake.FakeOppositionRepository
import com.oppositrack.data.repository.fake.FakeTestResultRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.CallScore
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.PassingCriteria
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.ScoreGender
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.TestScoreStatus
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.simulation.GetFullSimulationSummaryUseCase
import com.oppositrack.domain.usecase.simulation.GetSimulationScoreUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource

/**
 * P-14 · La nota estimada convive con el resumen F-04.
 *
 * Los casos de uso corren en `Dispatchers.Default`, así que los tests esperan
 * al estado con [awaitState] en lugar de depender solo del reloj virtual.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FullSimulationSummaryViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private val clientId = "fake-client-1"
    private val oppositionId = "fake-opposition-1"
    private val groupId = "sim-group-1"
    private val scheduledDate: Instant = Instant.parse("2026-12-15T18:00:00Z")
    private val now: Instant = Instant.parse("2026-12-04T10:00:00Z")

    private lateinit var userRepository: FakeUserRepository
    private lateinit var trainingRepository: FakeTrainingRepository
    private lateinit var testResultRepository: FakeTestResultRepository
    private lateinit var oppositionRepository: FakeOppositionRepository
    private lateinit var callRepository: FakeOppositionCallRepository
    private lateinit var scoringRepository: FakeCallScoringRepository
    private lateinit var getCurrentUser: GetCurrentUserUseCase

    private var nextScoreId = 1

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)

        userRepository = FakeUserRepository()
        userRepository.clear()
        userRepository.addUser(defaultUser())

        trainingRepository = FakeTrainingRepository()
        trainingRepository.clear()

        testResultRepository = FakeTestResultRepository()
        testResultRepository.clear()

        oppositionRepository = FakeOppositionRepository()
        oppositionRepository.clear()

        callRepository = FakeOppositionCallRepository()
        callRepository.clear()

        scoringRepository = FakeCallScoringRepository()
        scoringRepository.clear()

        getCurrentUser = GetCurrentUserUseCase(FakeAuthRepository(clientId), userRepository)
        nextScoreId = 1
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        trainingRepository.clear()
        testResultRepository.clear()
        oppositionRepository.clear()
        callRepository.clear()
        scoringRepository.clear()
    }

    @Test
    fun `loads the estimated grade next to the summary`() = runTest(dispatcher) {
        val callId = createCall(title = "Convocatoria 2026")
        val time = oppositionRepository.addPhysicalTest("1000 metros", TestUnit.TIME)
        val reps = oppositionRepository.addPhysicalTest("Flexiones", TestUnit.REPETITIONS)

        val timeTraining = simulationTraining(time.id, "1000 metros")
        val repsTraining = simulationTraining(reps.id, "Flexiones")
        seedResult(timeTraining, value = 210.0, passed = true)
        seedResult(repsTraining, value = 16.0, passed = true)
        seedScore(callId, time.id, cut = 240.0, coefficient = 1.0, maxPoints = 30.0)
        seedScore(callId, reps.id, cut = 10.0, coefficient = 1.0, maxPoints = 10.0)

        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoading && !it.isScoreLoading }

        val summary = assertNotNull(state.summary)
        assertEquals("Simulacro completo", summary.title)
        assertEquals(2, summary.tests.size)
        assertEquals(2, summary.passedCount)

        val score = assertNotNull(state.score)
        assertEquals(9.0, score.estimatedGrade)
        assertEquals(36.0, score.totalPoints)
        assertEquals(40.0, score.totalMaxPoints)
        assertEquals("Convocatoria 2026", score.callTitle)
        assertTrue(score.hasScoring)
        assertNull(state.scoreError)
        assertNull(state.error)
    }

    @Test
    fun `partial simulation shows points without inventing a grade`() = runTest(dispatcher) {
        val callId = createCall()
        val time = oppositionRepository.addPhysicalTest("1000 metros", TestUnit.TIME)
        val reps = oppositionRepository.addPhysicalTest("Flexiones", TestUnit.REPETITIONS)

        val timeTraining = simulationTraining(time.id, "1000 metros")
        simulationTraining(reps.id, "Flexiones") // sin resultado
        seedResult(timeTraining, value = 210.0, passed = true)
        seedScore(callId, time.id, cut = 240.0, coefficient = 1.0, maxPoints = 30.0)
        seedScore(callId, reps.id, cut = 10.0, coefficient = 1.0, maxPoints = 10.0)

        val viewModel = createViewModel()
        val state = awaitState(viewModel) { !it.isLoading && !it.isScoreLoading }

        val score = assertNotNull(state.score)
        assertNull(score.estimatedGrade, "No se normaliza una nota con pruebas pendientes")
        assertEquals(30.0, score.totalPoints)
        assertEquals(1, score.pendingTests)
        assertFalse(score.isComplete)
        assertNull(state.scoreError)

        val summary = assertNotNull(state.summary)
        assertEquals(1, summary.passedCount)
        assertEquals(1, summary.pendingCount)
    }

    @Test
    fun `without baremo keeps apto and the generic distance`() = runTest(dispatcher) {
        val time = oppositionRepository.addPhysicalTest("1000 metros", TestUnit.TIME)
        val reps = oppositionRepository.addPhysicalTest("Flexiones", TestUnit.REPETITIONS)

        val timeTraining = simulationTraining(time.id, "1000 metros")
        val repsTraining = simulationTraining(reps.id, "Flexiones")
        seedResult(timeTraining, value = 230.0, passed = true)
        seedResult(repsTraining, value = 8.0, passed = false)

        val oppositionWithCriteria = criteriaRepository(
            time.id to PassingCriteria(maxValue = 240.0),
            reps.id to PassingCriteria(minValue = 10.0)
        )

        val viewModel = createViewModel(opposition = oppositionWithCriteria)
        val state = awaitState(viewModel) { !it.isLoading && !it.isScoreLoading }

        val score = assertNotNull(state.score)
        assertFalse(score.hasScoring)
        assertNull(score.estimatedGrade)
        assertEquals(0.0, score.totalPoints)
        assertEquals(0.0, score.deltaToCut)
        assertEquals(0.0, score.pointsMissing)
        assertNull(score.worstTest)
        assertEquals(2, score.unscoredTests)
        assertEquals(1, score.passedCount)
        assertEquals(1, score.failedCount)
        assertNull(state.scoreError)

        val timeTest = score.tests.first { it.physicalTestId == time.id }
        assertEquals(TestScoreStatus.UNSCORED, timeTest.status)
        assertNull(timeTest.points)
        assertEquals(240.0, timeTest.cutValue)
        assertEquals(10.0, timeTest.rawDistanceToCut)

        val repsTest = score.tests.first { it.physicalTestId == reps.id }
        assertNull(repsTest.points)
        assertEquals(-2.0, repsTest.rawDistanceToCut)

        // El resumen original sigue contando igual.
        val summary = assertNotNull(state.summary)
        assertEquals(1, summary.passedCount)
        assertEquals(1, summary.failedCount)
    }

    @Test
    fun `score failure keeps the summary visible and can be retried`() = runTest(dispatcher) {
        val callId = createCall()
        val time = oppositionRepository.addPhysicalTest("1000 metros", TestUnit.TIME)
        val timeTraining = simulationTraining(time.id, "1000 metros")
        seedResult(timeTraining, value = 210.0, passed = true)
        seedScore(callId, time.id, cut = 240.0, coefficient = 1.0, maxPoints = 30.0)
        scoringRepository.failGet = Exception("boom")

        val viewModel = createViewModel()
        val failed = awaitState(viewModel) { !it.isLoading && !it.isScoreLoading }

        val summary = assertNotNull(failed.summary)
        assertEquals(1, summary.tests.size)
        assertNull(failed.error, "El fallo de la nota no invalida el resumen")
        assertNull(failed.score)
        assertTrue(assertNotNull(failed.scoreError).contains("baremo"))

        scoringRepository.failGet = null
        viewModel.onEvent(FullSimulationSummaryEvent.Refresh)
        val retried = awaitState(viewModel) { !it.isLoading && !it.isScoreLoading && it.score != null }

        assertNull(retried.scoreError)
        assertEquals(30.0, assertNotNull(retried.score).totalPoints)
    }

    @Test
    fun `summary failure does not clear a loaded score`() = runTest(dispatcher) {
        val callId = createCall()
        val time = oppositionRepository.addPhysicalTest("1000 metros", TestUnit.TIME)
        val timeTraining = simulationTraining(time.id, "1000 metros")
        seedResult(timeTraining, value = 210.0, passed = true)
        seedScore(callId, time.id, cut = 240.0, coefficient = 1.0, maxPoints = 30.0)

        // clientId vacío: F-04 falla, pero la nota usa el usuario de la sesión.
        val viewModel = createViewModel(clientId = "  ")
        val state = awaitState(viewModel) { !it.isLoading && !it.isScoreLoading }

        assertNotNull(state.error)
        assertNull(state.summary)
        assertEquals(30.0, assertNotNull(state.score).totalPoints)
        assertNull(state.scoreError)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun createViewModel(
        clientId: String = this.clientId,
        opposition: OppositionRepository = oppositionRepository
    ): FullSimulationSummaryViewModel = FullSimulationSummaryViewModel(
        clientId = clientId,
        groupId = groupId,
        getFullSimulationSummaryUseCase = GetFullSimulationSummaryUseCase(
            trainingRepository = trainingRepository,
            testResultRepository = testResultRepository,
            oppositionRepository = opposition
        ),
        getSimulationScoreUseCase = GetSimulationScoreUseCase(
            getCurrentUserUseCase = getCurrentUser,
            trainingRepository = trainingRepository,
            testResultRepository = testResultRepository,
            oppositionRepository = opposition,
            oppositionCallRepository = callRepository,
            callScoringRepository = scoringRepository
        )
    )

    private suspend fun awaitState(
        viewModel: FullSimulationSummaryViewModel,
        predicate: (FullSimulationSummaryState) -> Boolean
    ): FullSimulationSummaryState {
        val deadline = TimeSource.Monotonic.markNow() + 5.seconds
        while (TimeSource.Monotonic.markNow() < deadline) {
            val state = viewModel.state.value
            if (predicate(state)) return state
            withContext(Dispatchers.Default) { delay(2) }
        }
        throw AssertionError("Timeout esperando el estado del ViewModel: ${viewModel.state.value}")
    }

    private fun defaultUser(): User = User(
        id = clientId,
        email = "client@test.com",
        name = "Test Client",
        role = UserRole.CLIENT,
        subscriptionType = SubscriptionType.FREE,
        oppositionId = oppositionId,
        gender = Gender.MALE,
        age = 30,
        createdAt = now,
        updatedAt = now
    )

    private suspend fun createCall(
        title: String = "Convocatoria",
        date: kotlinx.datetime.LocalDate = kotlinx.datetime.LocalDate(2099, 1, 1)
    ): String {
        val result = callRepository.createCall(
            oppositionId = oppositionId,
            title = title,
            callDate = date,
            registrationStart = null,
            registrationEnd = null,
            sourceUrl = null,
            notes = null,
            createdBy = "fake-trainer-1"
        )
        return (result as Result.Success).data.id
    }

    private fun seedScore(
        callId: String,
        physicalTestId: String,
        cut: Double,
        coefficient: Double,
        maxPoints: Double? = null
    ) {
        scoringRepository.seed(
            CallScore(
                id = "score-${nextScoreId++}",
                callId = callId,
                physicalTestId = physicalTestId,
                gender = ScoreGender.ALL,
                cutValue = cut,
                coefficient = coefficient,
                maxPoints = maxPoints,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    private suspend fun simulationTraining(
        physicalTestId: String,
        title: String,
        group: String = groupId
    ): Training {
        val result = trainingRepository.createTraining(
            clientId = clientId,
            trainerId = null,
            groupId = null,
            trainingType = TrainingType.TEST_SIMULATION,
            title = title,
            description = "Simulacro completo",
            physicalTestId = physicalTestId,
            scheduledDate = scheduledDate,
            exercises = emptyList(),
            simulationGroupId = group
        )
        return (result as Result.Success).data
    }

    private suspend fun seedResult(training: Training, value: Double, passed: Boolean) {
        testResultRepository.recordTestResult(
            clientId = clientId,
            physicalTestId = training.physicalTestId!!,
            trainingId = training.id,
            value = value,
            passed = passed,
            notes = null
        )
    }

    /**
     * Envuelve el catálogo fake y añade criterios de aprobado a las pruebas
     * indicadas, para cubrir el modo sin baremo sin cambiar el fake compartido.
     */
    private fun criteriaRepository(
        vararg criteria: Pair<String, PassingCriteria>
    ): OppositionRepository {
        val byTestId = criteria.toMap()
        return object : OppositionRepository by oppositionRepository {
            override suspend fun getPhysicalTestsByIds(
                ids: List<String>
            ): Result<Map<String, PhysicalTest>> =
                oppositionRepository.getPhysicalTestsByIds(ids).map { tests ->
                    tests.mapValues { (id, test) ->
                        byTestId[id]?.let {
                            test.copy(
                                passingCriteriaMale = it,
                                passingCriteriaFemale = it
                            )
                        } ?: test
                    }
                }
        }
    }
}
