package com.oppositrack.domain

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
import com.oppositrack.domain.model.SimulationScore
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TestScoreStatus
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.simulation.GetSimulationScoreUseCase
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * P-14 · Tests de la nota estimada de un simulacro, con fakes in-memory.
 *
 * Cubre la formula (tiempo vs repeticiones, puntos negativos, tope por
 * maxPoints), la nota normalizada, la prueba que mas penaliza, pendientes,
 * pruebas sin baremo, fallback apto/no apto, resolucion de convocatoria,
 * bandas de genero/edad y errores.
 */
class SimulationScoreUseCaseTest {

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
    private lateinit var useCase: GetSimulationScoreUseCase

    private var nextScoreId = 1

    @BeforeTest
    fun setup() {
        userRepository = FakeUserRepository()
        userRepository.clear()
        userRepository.addUser(defaultUser())

        trainingRepository = FakeTrainingRepository()
        trainingRepository.clear()

        testResultRepository = FakeTestResultRepository()
        testResultRepository.clear()

        oppositionRepository = FakeOppositionRepository()
        callRepository = FakeOppositionCallRepository()
        callRepository.clear()
        scoringRepository = FakeCallScoringRepository()
        scoringRepository.clear()

        getCurrentUser = GetCurrentUserUseCase(FakeAuthRepository(clientId), userRepository)
        useCase = buildUseCase()
    }

    @AfterTest
    fun teardown() {
        trainingRepository.clear()
        testResultRepository.clear()
        oppositionRepository.clear()
        callRepository.clear()
        scoringRepository.clear()
        nextScoreId = 1
    }

    // =========================================================================
    // FORMULA
    // =========================================================================

    @Test
    fun `time above cut yields positive points and delta to cut`() = runBlocking {
        val callId = createCall()
        val training = simulationTraining(TIME_TEST_ID, "1000 metros")
        seedResult(training, value = 230.0, passed = true)
        seedScore(callId, TIME_TEST_ID, cut = 240.0, coefficient = 2.0)

        val score = score(callId)

        assertTrue(score.hasScoring)
        assertEquals(1, score.tests.size)
        val test = score.tests.single()
        assertEquals(TestScoreStatus.SCORED, test.status)
        assertEquals(20.0, test.points)
        assertEquals(20.0, score.totalPoints)
        assertEquals(20.0, score.deltaToCut)
        assertEquals(0.0, score.pointsMissing)
        assertEquals(240.0, test.cutValue)
        assertEquals(2.0, test.coefficient)
        assertEquals(10.0, test.rawDistanceToCut)
        assertTrue(test.passed)
        assertEquals(null, score.estimatedGrade)
    }

    @Test
    fun `time below cut yields negative points and points missing`() = runBlocking {
        val callId = createCall()
        val training = simulationTraining(TIME_TEST_ID, "1000 metros")
        seedResult(training, value = 250.0, passed = false)
        seedScore(callId, TIME_TEST_ID, cut = 240.0, coefficient = 2.0)

        val score = score(callId)

        assertEquals(-20.0, score.totalPoints)
        assertEquals(-20.0, score.deltaToCut)
        assertEquals(20.0, score.pointsMissing)
        assertEquals(-10.0, score.tests.single().rawDistanceToCut)
        assertFalse(score.tests.single().passed)
    }

    @Test
    fun `repetitions use higher is better`() = runBlocking {
        val callId = createCall()
        val training = simulationTraining(REPS_TEST_ID, "Flexiones")
        seedResult(training, value = 14.0, passed = true)
        seedScore(callId, REPS_TEST_ID, cut = 10.0, coefficient = 1.5)

        val score = score(callId)

        assertEquals(6.0, score.totalPoints)
        assertEquals(4.0, score.tests.single().rawDistanceToCut)
    }

    @Test
    fun `max points caps positive points but keeps negatives`() = runBlocking {
        val callId = createCall()
        val fast = simulationTraining(TIME_TEST_ID, "1000 metros")
        seedResult(fast, value = 200.0, passed = true)
        seedScore(callId, TIME_TEST_ID, cut = 240.0, coefficient = 2.0, maxPoints = 30.0)

        val capped = score(callId)
        assertEquals(30.0, capped.totalPoints)
        assertEquals(30.0, capped.tests.single().points)

        // Sin tope inferior: por debajo del corte se conserva el negativo.
        val slow = simulationTraining(REPS_TEST_ID, "Flexiones")
        seedResult(slow, value = 5.0, passed = false)
        seedScore(callId, REPS_TEST_ID, cut = 10.0, coefficient = 1.0, maxPoints = 30.0)

        val negative = score(callId).tests.first { it.physicalTestId == REPS_TEST_ID }
        assertEquals(-5.0, negative.points)
    }

    // =========================================================================
    // NOTA NORMALIZADA
    // =========================================================================

    @Test
    fun `estimated grade normalizes a complete simulation`() = runBlocking {
        val callId = createCall()
        val time = simulationTraining(TIME_TEST_ID, "1000 metros")
        val reps = simulationTraining(REPS_TEST_ID, "Flexiones")
        seedResult(time, value = 210.0, passed = true) // 30 puntos
        seedResult(reps, value = 16.0, passed = true)  // 6 puntos
        seedScore(callId, TIME_TEST_ID, cut = 240.0, coefficient = 1.0, maxPoints = 30.0)
        seedScore(callId, REPS_TEST_ID, cut = 10.0, coefficient = 1.0, maxPoints = 10.0)

        val score = score(callId)

        assertTrue(score.isComplete)
        assertEquals(36.0, score.totalPoints)
        assertEquals(40.0, score.totalMaxPoints)
        assertEquals(9.0, score.estimatedGrade)
    }

    @Test
    fun `partial simulation has no estimated grade but keeps points`() = runBlocking {
        val callId = createCall()
        val scored = simulationTraining(TIME_TEST_ID, "1000 metros")
        simulationTraining(REPS_TEST_ID, "Flexiones") // sin resultado
        seedResult(scored, value = 210.0, passed = true)
        seedScore(callId, TIME_TEST_ID, cut = 240.0, coefficient = 1.0, maxPoints = 30.0)
        seedScore(callId, REPS_TEST_ID, cut = 10.0, coefficient = 1.0, maxPoints = 10.0)

        val score = score(callId)

        assertFalse(score.isComplete)
        assertEquals(1, score.pendingTests)
        assertEquals(30.0, score.totalPoints)
        assertNull(score.estimatedGrade, "No se publica una nota normalizada sobre datos parciales")
    }

    @Test
    fun `estimated grade is null when a scored test has no max points`() = runBlocking {
        val callId = createCall()
        val time = simulationTraining(TIME_TEST_ID, "1000 metros")
        val reps = simulationTraining(REPS_TEST_ID, "Flexiones")
        seedResult(time, value = 220.0, passed = true)
        seedResult(reps, value = 14.0, passed = true)
        seedScore(callId, TIME_TEST_ID, cut = 240.0, coefficient = 1.0, maxPoints = 30.0)
        seedScore(callId, REPS_TEST_ID, cut = 10.0, coefficient = 1.0, maxPoints = null)

        val score = score(callId)

        assertEquals(24.0, score.totalPoints)
        assertNull(score.totalMaxPoints)
        assertNull(score.estimatedGrade)
    }

    @Test
    fun `estimated grade is clamped between zero and ten`() = runBlocking {
        val callId = createCall()
        val time = simulationTraining(TIME_TEST_ID, "1000 metros")
        seedResult(time, value = 100.0, passed = true)
        // 140 puntos sobre un maximo de 30: el tope por prueba ya lo deja en 30,
        // pero el clamp protege igualmente cualquier baremo incoherente.
        seedScore(callId, TIME_TEST_ID, cut = 240.0, coefficient = 1.0, maxPoints = 30.0)

        val score = score(callId)

        assertEquals(10.0, score.estimatedGrade)
    }

    // =========================================================================
    // PRUEBA QUE MAS PENALIZA
    // =========================================================================

    @Test
    fun `worst test uses the lowest ratio when max points exist`() = runBlocking {
        val callId = createCall()
        val time = simulationTraining(TIME_TEST_ID, "1000 metros")
        val reps = simulationTraining(REPS_TEST_ID, "Flexiones")
        seedResult(time, value = 220.0, passed = true) // 20/30 = 0.67
        seedResult(reps, value = 12.0, passed = true)  // 2/10 = 0.20
        seedScore(callId, TIME_TEST_ID, cut = 240.0, coefficient = 1.0, maxPoints = 30.0)
        seedScore(callId, REPS_TEST_ID, cut = 10.0, coefficient = 1.0, maxPoints = 10.0)

        val score = score(callId)

        assertEquals(REPS_TEST_ID, score.worstTest?.physicalTestId)
    }

    @Test
    fun `worst test falls back to points when there is no max`() = runBlocking {
        val callId = createCall()
        val time = simulationTraining(TIME_TEST_ID, "1000 metros")
        val reps = simulationTraining(REPS_TEST_ID, "Flexiones")
        seedResult(time, value = 235.0, passed = true) // 5
        seedResult(reps, value = 8.0, passed = false)   // -2
        seedScore(callId, TIME_TEST_ID, cut = 240.0, coefficient = 1.0)
        seedScore(callId, REPS_TEST_ID, cut = 10.0, coefficient = 1.0)

        val score = score(callId)

        assertEquals(REPS_TEST_ID, score.worstTest?.physicalTestId)
    }

    // =========================================================================
    // PENDIENTES Y SIN BAREMO
    // =========================================================================

    @Test
    fun `test without result is pending and has no points`() = runBlocking {
        val callId = createCall()
        simulationTraining(TIME_TEST_ID, "1000 metros")
        seedScore(callId, TIME_TEST_ID, cut = 240.0, coefficient = 1.0, maxPoints = 30.0)

        val score = score(callId)

        val test = score.tests.single()
        assertEquals(TestScoreStatus.PENDING, test.status)
        assertNull(test.points)
        assertNull(test.rawValue)
        assertEquals(1, score.pendingTests)
        assertEquals(0.0, score.totalPoints)
        assertTrue(score.hasScoring)
    }

    @Test
    fun `test with result but no baremo is unscored and keeps generic distance`() = runBlocking {
        val callId = createCall() // convocatoria sin filas de baremo
        val training = simulationTraining(TIME_TEST_ID, "1000 metros")
        seedResult(training, value = 250.0, passed = false)

        val scoring = GetSimulationScoreUseCase(
            getCurrentUserUseCase = getCurrentUser,
            trainingRepository = trainingRepository,
            testResultRepository = testResultRepository,
            oppositionRepository = criteriaRepository(
                TIME_TEST_ID to PassingCriteria(maxValue = 240.0)
            ),
            oppositionCallRepository = callRepository,
            callScoringRepository = scoringRepository
        )
        val score = scoring(GetSimulationScoreUseCase.Params(groupId, callId)).getOrNull()!!

        val test = score.tests.single()
        assertEquals(TestScoreStatus.UNSCORED, test.status)
        assertFalse(score.hasScoring)
        assertNull(test.points)
        assertNull(test.coefficient)
        assertEquals(240.0, test.cutValue, "El corte generico sale del PassingCriteria")
        assertEquals(-10.0, test.rawDistanceToCut)
        assertEquals(1, score.unscoredTests)
        assertNull(score.estimatedGrade)
        assertEquals(0.0, score.deltaToCut)
        assertEquals(0.0, score.pointsMissing)
        assertNull(score.worstTest)
    }

    @Test
    fun `fallback without call shows apto and distance from passing criteria`() = runBlocking {
        val time = simulationTraining(TIME_TEST_ID, "1000 metros")
        val reps = simulationTraining(REPS_TEST_ID, "Flexiones")
        seedResult(time, value = 230.0, passed = true)
        seedResult(reps, value = 8.0, passed = false)

        val scoring = GetSimulationScoreUseCase(
            getCurrentUserUseCase = getCurrentUser,
            trainingRepository = trainingRepository,
            testResultRepository = testResultRepository,
            oppositionRepository = criteriaRepository(
                TIME_TEST_ID to PassingCriteria(maxValue = 240.0),
                REPS_TEST_ID to PassingCriteria(minValue = 10.0)
            ),
            oppositionCallRepository = callRepository,
            callScoringRepository = scoringRepository
        )
        val score = scoring(GetSimulationScoreUseCase.Params(groupId)).getOrNull()!!

        assertFalse(score.hasScoring)
        assertNull(score.callId)
        assertEquals(0.0, score.totalPoints)
        assertEquals(0.0, score.deltaToCut)
        assertEquals(0.0, score.pointsMissing)
        assertNull(score.estimatedGrade)
        assertEquals(1, score.passedCount)
        assertEquals(1, score.failedCount)

        val timeBreakdown = score.tests.first { it.physicalTestId == TIME_TEST_ID }
        assertEquals(10.0, timeBreakdown.rawDistanceToCut)
        assertTrue(timeBreakdown.passed)

        val repsBreakdown = score.tests.first { it.physicalTestId == REPS_TEST_ID }
        assertEquals(-2.0, repsBreakdown.rawDistanceToCut)
        assertFalse(repsBreakdown.passed)
    }

    // =========================================================================
    // CONVOCATORIA, GENERO Y EDAD
    // =========================================================================

    @Test
    fun `without call id picks the first future call of the opposition`() = runBlocking {
        val training = simulationTraining(TIME_TEST_ID, "1000 metros")
        seedResult(training, value = 230.0, passed = true)

        val pastCall = createCall("Pasada", LocalDate(2020, 1, 1))
        seedScore(pastCall, TIME_TEST_ID, cut = 240.0, coefficient = 1.0)
        val futureCall = createCall("Futura", LocalDate(2099, 1, 1))
        seedScore(futureCall, TIME_TEST_ID, cut = 240.0, coefficient = 2.0)

        val score = score(callId = null)

        assertEquals(futureCall, score.callId)
        assertEquals("Futura", score.callTitle)
        assertEquals(20.0, score.totalPoints)
    }

    @Test
    fun `explicit call id is used even when it is in the past`() = runBlocking {
        val training = simulationTraining(TIME_TEST_ID, "1000 metros")
        seedResult(training, value = 230.0, passed = true)

        val pastCall = createCall("Pasada", LocalDate(2020, 1, 1))
        seedScore(pastCall, TIME_TEST_ID, cut = 240.0, coefficient = 1.0)
        createCall("Futura", LocalDate(2099, 1, 1))

        val score = score(callId = pastCall)

        assertEquals(pastCall, score.callId)
        assertEquals(10.0, score.totalPoints)
    }

    @Test
    fun `no opposition or no calls means no scoring`() = runBlocking {
        userRepository.addUser(defaultUser().copy(oppositionId = null))
        val training = simulationTraining(TIME_TEST_ID, "1000 metros")
        seedResult(training, value = 230.0, passed = true)

        val score = score(callId = null)

        assertFalse(score.hasScoring)
        assertNull(score.callId)
        assertNull(score.estimatedGrade)
        assertEquals(TestScoreStatus.UNSCORED, score.tests.single().status)
        assertEquals(0.0, score.deltaToCut)
    }

    @Test
    fun `resolves the gender and age band of the client`() = runBlocking {
        val callId = createCall()
        val training = simulationTraining(TIME_TEST_ID, "1000 metros")
        seedResult(training, value = 240.0, passed = true)

        // Respaldo ALL: 0 puntos con este valor.
        seedScore(callId, TIME_TEST_ID, cut = 240.0, coefficient = 1.0, gender = ScoreGender.ALL)
        // Banda exacta para hombre de 30: 20 puntos.
        seedScore(
            callId,
            TIME_TEST_ID,
            cut = 250.0,
            coefficient = 2.0,
            gender = ScoreGender.MALE,
            ageMin = 30,
            ageMax = 39
        )

        val score = score(callId)

        assertEquals(20.0, score.totalPoints)
        assertEquals(250.0, score.tests.single().cutValue)
    }

    @Test
    fun `missing gender uses ALL rows`() = runBlocking {
        userRepository.addUser(defaultUser().copy(gender = null, age = 35))
        val callId = createCall()
        val training = simulationTraining(TIME_TEST_ID, "1000 metros")
        seedResult(training, value = 240.0, passed = true)

        seedScore(
            callId,
            TIME_TEST_ID,
            cut = 250.0,
            coefficient = 2.0,
            gender = ScoreGender.ALL,
            ageMin = 30,
            ageMax = 39
        )
        seedScore(callId, TIME_TEST_ID, cut = 240.0, coefficient = 1.0, gender = ScoreGender.ALL)

        val score = score(callId)

        assertEquals(20.0, score.totalPoints)
        assertTrue(score.hasScoring)
    }

    @Test
    fun `missing age cannot use an age restricted band`() = runBlocking {
        userRepository.addUser(defaultUser().copy(age = null))
        val callId = createCall()
        val training = simulationTraining(TIME_TEST_ID, "1000 metros")
        seedResult(training, value = 235.0, passed = true)

        seedScore(
            callId,
            TIME_TEST_ID,
            cut = 240.0,
            coefficient = 1.0,
            gender = ScoreGender.MALE,
            ageMin = 30,
            ageMax = 39
        )

        val score = score(callId)

        assertFalse(score.hasScoring, "Sin edad no se inventa una banda")
        assertEquals(TestScoreStatus.UNSCORED, score.tests.single().status)
        assertNull(score.tests.single().points)
    }

    // =========================================================================
    // ERRORES
    // =========================================================================

    @Test
    fun `rejects blank group id and missing session`() = runBlocking {
        val blank = useCase(GetSimulationScoreUseCase.Params("  "))
        assertTrue(blank.isError)
        assertTrue((blank as Result.Error).message!!.contains("simulacro"))

        val anonymous = GetSimulationScoreUseCase(
            getCurrentUserUseCase = GetCurrentUserUseCase(FakeAuthRepository(null), userRepository),
            trainingRepository = trainingRepository,
            testResultRepository = testResultRepository,
            oppositionRepository = oppositionRepository,
            oppositionCallRepository = callRepository,
            callScoringRepository = scoringRepository
        )
        val noSession = anonymous(GetSimulationScoreUseCase.Params(groupId))
        assertTrue(noSession.isError)
        assertTrue((noSession as Result.Error).message!!.contains("inicia sesion"))
    }

    @Test
    fun `fails when the group does not exist`() = runBlocking {
        val result = useCase(GetSimulationScoreUseCase.Params("grupo-inexistente"))

        assertTrue(result.isError)
        assertTrue((result as Result.Error).message!!.contains("No se encontro el simulacro"))
    }

    @Test
    fun `fails when an explicit call does not exist`() = runBlocking {
        simulationTraining(TIME_TEST_ID, "1000 metros")

        val result = useCase(GetSimulationScoreUseCase.Params(groupId, "call-inexistente"))

        assertTrue(result.isError)
        assertTrue((result as Result.Error).message!!.contains("No se encontro la convocatoria"))
    }

    @Test
    fun `propagates result and physical test read errors`() = runBlocking {
        simulationTraining(TIME_TEST_ID, "1000 metros")

        val failingResults = GetSimulationScoreUseCase(
            getCurrentUserUseCase = getCurrentUser,
            trainingRepository = trainingRepository,
            testResultRepository = FailingTestResultRepository(testResultRepository),
            oppositionRepository = oppositionRepository,
            oppositionCallRepository = callRepository,
            callScoringRepository = scoringRepository
        )
        val resultsError = failingResults(GetSimulationScoreUseCase.Params(groupId))
        assertTrue(resultsError.isError)
        assertTrue((resultsError as Result.Error).message!!.contains("resultados"))

        oppositionRepository.failGetPhysicalTestsByIds = Exception("boom")
        val testsError = useCase(GetSimulationScoreUseCase.Params(groupId))
        assertTrue(testsError.isError)
        assertTrue((testsError as Result.Error).message!!.contains("pruebas"))
    }

    @Test
    fun `propagates call scoring read errors`() = runBlocking {
        val callId = createCall()
        simulationTraining(TIME_TEST_ID, "1000 metros")
        scoringRepository.failGet = Exception("boom")

        val result = useCase(GetSimulationScoreUseCase.Params(groupId, callId))

        assertTrue(result.isError)
        assertTrue((result as Result.Error).message!!.contains("baremo"))
    }

    @Test
    fun `ignores trainings from other simulation groups`() = runBlocking {
        val callId = createCall()
        val mine = simulationTraining(TIME_TEST_ID, "1000 metros", group = groupId)
        val other = simulationTraining(REPS_TEST_ID, "Flexiones", group = "otro-grupo")
        seedResult(mine, value = 230.0, passed = true)
        seedResult(other, value = 20.0, passed = true)
        seedScore(callId, TIME_TEST_ID, cut = 240.0, coefficient = 1.0)
        seedScore(callId, REPS_TEST_ID, cut = 10.0, coefficient = 1.0)

        val score = score(callId)

        assertEquals(1, score.tests.size)
        assertEquals(TIME_TEST_ID, score.tests.single().physicalTestId)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun buildUseCase(): GetSimulationScoreUseCase = GetSimulationScoreUseCase(
        getCurrentUserUseCase = getCurrentUser,
        trainingRepository = trainingRepository,
        testResultRepository = testResultRepository,
        oppositionRepository = oppositionRepository,
        oppositionCallRepository = callRepository,
        callScoringRepository = scoringRepository
    )

    private suspend fun score(callId: String?): SimulationScore =
        useCase(GetSimulationScoreUseCase.Params(groupId, callId)).getOrNull()!!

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
        date: LocalDate = LocalDate(2099, 1, 1)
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
        maxPoints: Double? = null,
        gender: ScoreGender = ScoreGender.ALL,
        ageMin: Int? = null,
        ageMax: Int? = null
    ) {
        scoringRepository.seed(
            CallScore(
                id = "score-" + (nextScoreId++),
                callId = callId,
                physicalTestId = physicalTestId,
                gender = gender,
                ageMin = ageMin,
                ageMax = ageMax,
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
            description = "Simulacro de prueba",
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
     * indicadas, para probar el modo sin baremo sin cambiar el fake compartido.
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

    private class FailingTestResultRepository(
        private val delegate: TestResultRepository
    ) : TestResultRepository by delegate {
        override suspend fun getTestResultsByTrainingIds(
            trainingIds: List<String>
        ): Result<List<TestResult>> =
            Result.error(IllegalStateException("boom"), "Fallo simulado al cargar resultados")
    }

    private companion object {
        const val TIME_TEST_ID = "fake-physical-test-1"
        const val REPS_TEST_ID = "fake-physical-test-2"
    }
}
