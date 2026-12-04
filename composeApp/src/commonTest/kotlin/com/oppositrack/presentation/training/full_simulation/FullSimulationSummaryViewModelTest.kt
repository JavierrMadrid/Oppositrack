package com.oppositrack.presentation.training.full_simulation

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeCallScoringRepository
import com.oppositrack.data.repository.fake.FakeGroupRepository
import com.oppositrack.data.repository.fake.FakeOppositionCallRepository
import com.oppositrack.data.repository.fake.FakeOppositionRepository
import com.oppositrack.data.repository.fake.FakeSimulationReportRepository
import com.oppositrack.data.repository.fake.FakeTestResultRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.CallScore
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.PassingCriteria
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.ScoreGender
import com.oppositrack.domain.model.SimulationPriority
import com.oppositrack.domain.model.SimulationReport
import com.oppositrack.domain.model.SimulationReportStatus
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.TestScoreStatus
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.simulation.ConvertPriorityToTrainingUseCase
import com.oppositrack.domain.usecase.simulation.GenerateSimulationReportUseCase
import com.oppositrack.domain.usecase.simulation.GetFullSimulationSummaryUseCase
import com.oppositrack.domain.usecase.simulation.GetSimulationReportUseCase
import com.oppositrack.domain.usecase.simulation.GetSimulationScoreUseCase
import com.oppositrack.domain.usecase.simulation.SignSimulationReportUseCase
import com.oppositrack.domain.usecase.training.CreateTrainingUseCase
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
    private lateinit var reportRepository: FakeSimulationReportRepository
    private lateinit var groupRepository: FakeGroupRepository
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

        reportRepository = FakeSimulationReportRepository()
        reportRepository.clear()

        groupRepository = FakeGroupRepository()
        groupRepository.clear()

        getCurrentUser = currentUserFor(clientId)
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
        reportRepository.clear()
        groupRepository.clear()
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
    fun `blank route client falls back to the client of the first training`() = runTest(dispatcher) {
        val callId = createCall()
        val time = oppositionRepository.addPhysicalTest("1000 metros", TestUnit.TIME)
        val timeTraining = simulationTraining(time.id, "1000 metros")
        seedResult(timeTraining, value = 210.0, passed = true)
        seedScore(callId, time.id, cut = 240.0, coefficient = 1.0, maxPoints = 30.0)

        // La ruta puede llegar sin clientId; el dueño real del grupo lo resuelve
        // el ViewModel a partir del primer entrenamiento.
        val viewModel = createViewModel(clientId = "  ")
        val state = awaitState(viewModel) { !it.isLoading && !it.isScoreLoading && !it.isReportLoading }

        assertNull(state.error)
        assertNotNull(state.summary)
        assertEquals(30.0, assertNotNull(state.score).totalPoints)
        assertNull(state.scoreError)
    }

    // =========================================================================
    // P-15 · INFORME POST-SIMULACRO
    // =========================================================================

    @Test
    fun `trainer generates and signs the report next to the score`() = runTest(dispatcher) {
        val trainerId = "trainer-1"
        addTrainer(trainerId)
        userRepository.addUser(defaultUser(trainerId = trainerId))
        seedCompleteSimulation()

        val viewModel = createViewModel(viewerId = trainerId)
        val loaded = awaitState(viewModel) {
            !it.isLoading && !it.isScoreLoading && !it.isReportLoading
        }

        assertTrue(loaded.isTrainer)
        assertEquals("Test Client", loaded.clientName)
        assertNull(loaded.visibleReport, "Todavía no hay informe")
        assertNull(loaded.reportError)
        assertNotNull(loaded.summary)

        viewModel.onEvent(FullSimulationSummaryEvent.GenerateReport)
        val generated = awaitState(viewModel) { it.report != null && !it.isGenerating }

        val report = assertNotNull(generated.report)
        assertEquals(SimulationReportStatus.DRAFT, report.status)
        assertEquals(2, report.priorities.size)
        assertNull(generated.generateError)
        assertTrue(assertNotNull(generated.feedback).contains("Informe creado"))
        // La nota P-14 sigue intacta.
        assertEquals(9.0, assertNotNull(generated.score).estimatedGrade)

        viewModel.onEvent(FullSimulationSummaryEvent.SignReport)
        val signed = awaitState(viewModel) { it.report?.isSigned == true && !it.isSigning }

        assertNotNull(assertNotNull(signed.report).signedAt)
        assertEquals(SimulationReportStatus.SIGNED, signed.visibleReport?.status)
        assertNull(signed.actionError)
        assertTrue(assertNotNull(signed.feedback).contains("firmado"))
    }

    @Test
    fun `trainer converts a priority into a training for the next Monday`() = runTest(dispatcher) {
        val trainerId = "trainer-1"
        addTrainer(trainerId)
        userRepository.addUser(defaultUser(trainerId = trainerId))
        seedCompleteSimulation()

        val viewModel = createViewModel(viewerId = trainerId)
        awaitState(viewModel) { !it.isLoading && !it.isScoreLoading && !it.isReportLoading }
        viewModel.onEvent(FullSimulationSummaryEvent.GenerateReport)
        val generated = awaitState(viewModel) { it.report != null && !it.isGenerating }
        val priority = assertNotNull(generated.report).priorities.first()

        viewModel.onEvent(FullSimulationSummaryEvent.ConvertPriority(priority.id))
        val converted = awaitState(viewModel) {
            it.convertingPriorityId == null &&
                it.report?.priorities?.firstOrNull { p -> p.id == priority.id }?.isConverted == true
        }

        val updated = assertNotNull(converted.report)
            .priorities.first { it.id == priority.id }
        val training = assertNotNull(
            trainingRepository.getTrainingById(assertNotNull(updated.convertedTrainingId))
                .getOrNull()
        )
        assertEquals(TrainingType.TRAINER_ASSIGNED, training.trainingType)
        assertEquals(clientId, training.clientId)
        assertEquals(trainerId, training.trainerId)
        assertTrue(assertNotNull(converted.feedback).contains("programado para el"))
        assertTrue(converted.feedback.contains("18:00"))
        assertNull(converted.actionError)
    }

    @Test
    fun `client only sees the report when it is signed and cannot generate one`() = runTest(dispatcher) {
        seedCompleteSimulation()
        seedReport(status = SimulationReportStatus.DRAFT)

        val draftViewModel = createViewModel()
        val draftState = awaitState(draftViewModel) {
            !it.isLoading && !it.isScoreLoading && !it.isReportLoading
        }

        assertFalse(draftState.isTrainer)
        assertNull(draftState.visibleReport, "El cliente no debe ver un borrador")

        // El cliente no puede generar: el botón ni siquiera existe y el guard
        // del ViewModel no llama al caso de uso.
        draftViewModel.onEvent(FullSimulationSummaryEvent.GenerateReport)
        assertEquals(0, reportRepository.createCalls)

        reportRepository.clear()
        val signedReport = seedReport(
            status = SimulationReportStatus.SIGNED,
            id = "report-signed"
        )
        val signedViewModel = createViewModel()
        val signedState = awaitState(signedViewModel) {
            !it.isLoading && !it.isScoreLoading && !it.isReportLoading
        }

        val visible = assertNotNull(signedState.visibleReport)
        assertEquals(signedReport.id, visible.id)
        assertEquals(1, visible.priorities.size)
        assertEquals("Mejorar 1000 metros", visible.priorities.first().title)
        assertEquals(9.0, assertNotNull(signedState.score).estimatedGrade)
    }

    @Test
    fun `trainer scores the client not the trainer himself`() = runTest(dispatcher) {
        val trainerId = "trainer-1"
        addTrainer(trainerId)
        userRepository.addUser(defaultUser(trainerId = trainerId))
        seedCompleteSimulation()

        val viewModel = createViewModel(viewerId = trainerId)
        val state = awaitState(viewModel) {
            !it.isLoading && !it.isScoreLoading && !it.isReportLoading
        }

        val score = assertNotNull(state.score)
        assertTrue(score.hasScoring, "La nota debe salir del baremo del cliente")
        assertEquals(9.0, score.estimatedGrade)
        assertEquals("Convocatoria 2026", score.callTitle)
        assertNull(state.scoreError)
    }

    @Test
    fun `report read error stays inside the report card`() = runTest(dispatcher) {
        seedCompleteSimulation()
        reportRepository.failGet = Exception("boom")

        val viewModel = createViewModel()
        val state = awaitState(viewModel) {
            !it.isLoading && !it.isScoreLoading && !it.isReportLoading
        }

        assertNotNull(state.summary)
        assertEquals(9.0, assertNotNull(state.score).estimatedGrade)
        assertNull(state.error)
        assertNull(state.scoreError)
        assertTrue(assertNotNull(state.reportError).contains("informe"))
        assertNull(state.report)
    }

    @Test
    fun `generate error stays inside the report card`() = runTest(dispatcher) {
        val trainerId = "trainer-1"
        addTrainer(trainerId)
        userRepository.addUser(defaultUser(trainerId = trainerId))
        seedCompleteSimulation()
        reportRepository.failCreate = Exception("boom")

        val viewModel = createViewModel(viewerId = trainerId)
        awaitState(viewModel) { !it.isLoading && !it.isScoreLoading && !it.isReportLoading }

        viewModel.onEvent(FullSimulationSummaryEvent.GenerateReport)
        val state = awaitState(viewModel) { !it.isGenerating && it.generateError != null }

        assertNull(state.report)
        assertNull(state.error)
        assertNull(state.scoreError)
        assertNotNull(state.summary)
        assertEquals(9.0, assertNotNull(state.score).estimatedGrade)
        assertTrue(assertNotNull(state.generateError).contains("informe"))
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun createViewModel(
        clientId: String = this.clientId,
        opposition: OppositionRepository = oppositionRepository,
        viewerId: String? = this.clientId
    ): FullSimulationSummaryViewModel {
        val viewer = currentUserFor(viewerId)
        val scoreUseCase = GetSimulationScoreUseCase(
            getCurrentUserUseCase = viewer,
            trainingRepository = trainingRepository,
            testResultRepository = testResultRepository,
            oppositionRepository = opposition,
            oppositionCallRepository = callRepository,
            callScoringRepository = scoringRepository
        )
        return FullSimulationSummaryViewModel(
            clientId = clientId,
            groupId = groupId,
            getCurrentUserUseCase = viewer,
            trainingRepository = trainingRepository,
            userRepository = userRepository,
            getFullSimulationSummaryUseCase = GetFullSimulationSummaryUseCase(
                trainingRepository = trainingRepository,
                testResultRepository = testResultRepository,
                oppositionRepository = opposition
            ),
            getSimulationScoreUseCase = scoreUseCase,
            getSimulationReportUseCase = GetSimulationReportUseCase(
                getCurrentUserUseCase = viewer,
                simulationReportRepository = reportRepository
            ),
            generateSimulationReportUseCase = GenerateSimulationReportUseCase(
                getCurrentUserUseCase = viewer,
                simulationReportRepository = reportRepository,
                trainingRepository = trainingRepository,
                userRepository = userRepository,
                groupRepository = groupRepository,
                getSimulationScoreUseCase = scoreUseCase
            ),
            signSimulationReportUseCase = SignSimulationReportUseCase(
                getCurrentUserUseCase = viewer,
                simulationReportRepository = reportRepository
            ),
            convertPriorityToTrainingUseCase = ConvertPriorityToTrainingUseCase(
                getCurrentUserUseCase = viewer,
                simulationReportRepository = reportRepository,
                trainingRepository = trainingRepository,
                createTrainingUseCase = CreateTrainingUseCase(trainingRepository)
            )
        )
    }

    private fun currentUserFor(userId: String?): GetCurrentUserUseCase =
        GetCurrentUserUseCase(FakeAuthRepository(userId), userRepository)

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

    private fun defaultUser(trainerId: String? = null): User = User(
        id = clientId,
        email = "client@test.com",
        name = "Test Client",
        role = UserRole.CLIENT,
        subscriptionType = SubscriptionType.FREE,
        oppositionId = oppositionId,
        gender = Gender.MALE,
        age = 30,
        trainerId = trainerId,
        createdAt = now,
        updatedAt = now
    )

    private fun addTrainer(id: String) {
        userRepository.addUser(
            User(
                id = id,
                email = id + "@test.com",
                name = "Trainer " + id,
                role = UserRole.TRAINER,
                subscriptionType = SubscriptionType.TRAINER_PRO,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    /** Dos pruebas aptas con baremo: nota 9,0 (36/40) y call "Convocatoria 2026". */
    private suspend fun seedCompleteSimulation() {
        val callId = createCall(title = "Convocatoria 2026")
        val time = oppositionRepository.addPhysicalTest("1000 metros", TestUnit.TIME)
        val reps = oppositionRepository.addPhysicalTest("Flexiones", TestUnit.REPETITIONS)

        val timeTraining = simulationTraining(time.id, "1000 metros")
        val repsTraining = simulationTraining(reps.id, "Flexiones")
        seedResult(timeTraining, value = 210.0, passed = true)
        seedResult(repsTraining, value = 16.0, passed = true)
        seedScore(callId, time.id, cut = 240.0, coefficient = 1.0, maxPoints = 30.0)
        seedScore(callId, reps.id, cut = 10.0, coefficient = 1.0, maxPoints = 10.0)
    }

    private fun seedReport(
        status: SimulationReportStatus,
        id: String = "report-1",
        trainerId: String = "trainer-1"
    ): SimulationReport {
        val report = SimulationReport(
            id = id,
            simulationGroupId = groupId,
            clientId = clientId,
            trainerId = trainerId,
            status = status,
            priorities = listOf(
                SimulationPriority(
                    id = "",
                    reportId = "",
                    physicalTestId = "fake-physical-test-1",
                    title = "Mejorar 1000 metros",
                    reason = "La marca está 10s por debajo del corte.",
                    suggestedAction = "Trabajo específico de 1000 metros.",
                    targetValue = 240.0,
                    sortOrder = 0
                )
            ),
            createdAt = now,
            signedAt = if (status == SimulationReportStatus.SIGNED) now else null,
            signedBy = if (status == SimulationReportStatus.SIGNED) trainerId else null
        )
        reportRepository.seed(report)
        return report
    }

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
