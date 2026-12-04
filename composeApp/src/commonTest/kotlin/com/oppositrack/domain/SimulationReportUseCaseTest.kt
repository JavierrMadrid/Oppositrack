package com.oppositrack.domain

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
import com.oppositrack.domain.model.ScoreGender
import com.oppositrack.domain.model.SimulationReport
import com.oppositrack.domain.model.SimulationReportStatus
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.simulation.ConvertPriorityToTrainingUseCase
import com.oppositrack.domain.usecase.simulation.GenerateSimulationReportUseCase
import com.oppositrack.domain.usecase.simulation.GetSimulationReportUseCase
import com.oppositrack.domain.usecase.simulation.GetSimulationScoreUseCase
import com.oppositrack.domain.usecase.simulation.SignSimulationReportUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * P-15 · Informe post-simulacro: generación, firma y conversión de prioridades.
 *
 * Todo con fakes in-memory. La RLS real no se simula; los casos de uso validan
 * sesión, rol, propiedad del cliente y autoría del informe.
 */
class SimulationReportUseCaseTest {

    private val clientId = "report-client"
    private val trainerId = "fake-trainer-1"
    private val otherTrainerId = "fake-trainer-2"
    private val oppositionId = "fake-opposition-1"
    private val groupId = "report-sim-group"

    private val now: Instant = Instant.parse("2026-12-04T10:00:00Z")
    private val scheduledDate: Instant = Instant.parse("2026-12-15T18:00:00Z")

    private lateinit var userRepository: FakeUserRepository
    private lateinit var groupRepository: FakeGroupRepository
    private lateinit var trainingRepository: FakeTrainingRepository
    private lateinit var testResultRepository: FakeTestResultRepository
    private lateinit var oppositionRepository: FakeOppositionRepository
    private lateinit var callRepository: FakeOppositionCallRepository
    private lateinit var scoringRepository: FakeCallScoringRepository
    private lateinit var reportRepository: FakeSimulationReportRepository
    private lateinit var scoreUseCase: GetSimulationScoreUseCase

    private var nextScoreId = 1

    @BeforeTest
    fun setup() {
        userRepository = FakeUserRepository()
        userRepository.clear()
        userRepository.addUser(client())
        userRepository.addUser(trainer(trainerId))
        userRepository.addUser(trainer(otherTrainerId))

        groupRepository = FakeGroupRepository()
        groupRepository.clear()

        trainingRepository = FakeTrainingRepository()
        trainingRepository.clear()

        testResultRepository = FakeTestResultRepository()
        testResultRepository.clear()

        // Se conservan las tres pruebas por defecto (tiempo, repeticiones y
        // centimetros) para que la nota use sus unidades reales.
        oppositionRepository = FakeOppositionRepository()

        callRepository = FakeOppositionCallRepository()
        callRepository.clear()

        scoringRepository = FakeCallScoringRepository()
        scoringRepository.clear()

        reportRepository = FakeSimulationReportRepository()
        reportRepository.clear()

        scoreUseCase = GetSimulationScoreUseCase(
            getCurrentUserUseCase = getCurrentUser(trainerId),
            trainingRepository = trainingRepository,
            testResultRepository = testResultRepository,
            oppositionRepository = oppositionRepository,
            oppositionCallRepository = callRepository,
            callScoringRepository = scoringRepository
        )
        nextScoreId = 1
    }

    @AfterTest
    fun tearDown() {
        trainingRepository.clear()
        testResultRepository.clear()
        oppositionRepository.clear()
        callRepository.clear()
        scoringRepository.clear()
        reportRepository.clear()
    }

    // =========================================================================
    // GENERACION
    // =========================================================================

    @Test
    fun `generates two priorities from the worst scored tests`() = runBlocking {
        val callId = createCall()
        val time = simulationTraining(TEST_TIME_ID)
        val reps = simulationTraining(TEST_REPS_ID)
        val jump = simulationTraining(TEST_JUMP_ID)

        seedResult(time, value = 260.0, passed = false)
        seedResult(reps, value = 8.0, passed = false)
        seedResult(jump, value = 200.0, passed = true)
        seedScore(callId, TEST_TIME_ID, cut = 240.0, coefficient = 2.0, maxPoints = 30.0)
        seedScore(callId, TEST_REPS_ID, cut = 10.0, coefficient = 1.0, maxPoints = 10.0)
        seedScore(callId, TEST_JUMP_ID, cut = 150.0, coefficient = 1.0, maxPoints = 30.0)

        val report = generate(trainerId)(GenerateSimulationReportUseCase.Params(groupId))
            .getOrNull()!!

        assertEquals(SimulationReportStatus.DRAFT, report.status)
        assertEquals(groupId, report.simulationGroupId)
        assertEquals(clientId, report.clientId)
        assertEquals(trainerId, report.trainerId)
        assertEquals(callId, report.callId)
        assertEquals(2, report.priorities.size)
        assertEquals(listOf(0, 1), report.priorities.map { it.sortOrder })

        val first = report.priorities[0]
        assertEquals("Mejorar 1000 metros lisos", first.title)
        assertEquals(TEST_TIME_ID, first.physicalTestId)
        assertEquals(240.0, first.targetValue)
        assertTrue(first.reason.contains("por debajo del corte"))
        assertTrue(first.reason.contains("faltan"))
        assertTrue(first.suggestedAction.contains("Trabajo específico de 1000 metros lisos"))
        assertTrue(first.suggestedAction.contains("alcanzar el corte"))

        val second = report.priorities[1]
        assertEquals("Mejorar Flexiones", second.title)
        assertEquals(TEST_REPS_ID, second.physicalTestId)
    }

    @Test
    fun `returns the existing report without creating another one`() = runBlocking {
        reportRepository.seed(
            SimulationReport(
                id = "",
                simulationGroupId = groupId,
                clientId = clientId,
                trainerId = trainerId,
                status = SimulationReportStatus.DRAFT,
                priorities = emptyList(),
                createdAt = now
            )
        )
        simulationTraining(TEST_TIME_ID)

        val result = generate(trainerId)(GenerateSimulationReportUseCase.Params(groupId))

        assertTrue(result.isSuccess)
        assertEquals(0, reportRepository.createCalls)
        assertEquals(groupId, result.getOrNull()?.simulationGroupId)
    }

    @Test
    fun `generates only the available priority when the simulation has one test`() = runBlocking {
        simulationTraining(TEST_TIME_ID)

        val report = generate(trainerId)(GenerateSimulationReportUseCase.Params(groupId))
            .getOrNull()!!

        assertEquals(1, report.priorities.size)
        val priority = report.priorities.single()
        assertEquals(TEST_TIME_ID, priority.physicalTestId)
        assertTrue(priority.reason.contains("Sin marca"))
        assertNull(priority.targetValue, "Sin baremo no se inventa un objetivo")
    }

    @Test
    fun `completes with a pending test when fewer than two tests are scored`() = runBlocking {
        val callId = createCall()
        val scored = simulationTraining(TEST_TIME_ID)
        simulationTraining(TEST_REPS_ID)
        seedResult(scored, value = 230.0, passed = true)
        seedScore(callId, TEST_TIME_ID, cut = 240.0, coefficient = 1.0, maxPoints = 30.0)
        seedScore(callId, TEST_REPS_ID, cut = 10.0, coefficient = 1.0, maxPoints = 10.0)

        val report = generate(trainerId)(GenerateSimulationReportUseCase.Params(groupId))
            .getOrNull()!!

        assertEquals(2, report.priorities.size)
        assertEquals(TEST_TIME_ID, report.priorities[0].physicalTestId)
        assertEquals(TEST_REPS_ID, report.priorities[1].physicalTestId)
        assertTrue(report.priorities[1].reason.contains("Sin marca"))
        assertEquals(10.0, report.priorities[1].targetValue)
    }

    @Test
    fun `without baremo uses generic distance and does not invent points`() = runBlocking {
        val time = simulationTraining(TEST_TIME_ID)
        val reps = simulationTraining(TEST_REPS_ID)
        seedResult(time, value = 230.0, passed = true)
        seedResult(reps, value = 8.0, passed = false)

        val report = generate(trainerId)(GenerateSimulationReportUseCase.Params(groupId))
            .getOrNull()!!

        assertEquals(2, report.priorities.size)
        report.priorities.forEach { priority ->
            assertTrue(priority.reason.contains("Sin baremo"))
            assertNull(priority.targetValue)
        }
        assertEquals(TEST_REPS_ID, report.priorities[0].physicalTestId)
    }

    @Test
    fun `fails when the simulation has no physical tests`() = runBlocking {
        trainingRepository.createTraining(
            clientId = clientId,
            trainerId = null,
            groupId = null,
            trainingType = TrainingType.TEST_SIMULATION,
            title = "Sin prueba",
            description = null,
            physicalTestId = null,
            scheduledDate = scheduledDate,
            exercises = emptyList(),
            simulationGroupId = groupId
        )

        val result = generate(trainerId)(GenerateSimulationReportUseCase.Params(groupId))

        assertTrue(result.isError)
        assertTrue((result as Result.Error).message!!.contains("pruebas físicas"))
    }

    @Test
    fun `propagates report creation errors`() = runBlocking {
        simulationTraining(TEST_TIME_ID)
        reportRepository.failCreate = Exception("boom")

        val result = generate(trainerId)(GenerateSimulationReportUseCase.Params(groupId))

        assertTrue(result.isError)
        assertTrue((result as Result.Error).message!!.contains("informe"))
    }

    // =========================================================================
    // PERMISOS Y ERRORES
    // =========================================================================

    @Test
    fun `only a trainer of the client can generate the report`() = runBlocking {
        simulationTraining(TEST_TIME_ID)

        val asClient = generate(clientId)(GenerateSimulationReportUseCase.Params(groupId))
        assertTrue(asClient.isError)
        assertTrue((asClient as Result.Error).message!!.contains("Solo un entrenador"))

        val asOtherTrainer = generate(otherTrainerId)(GenerateSimulationReportUseCase.Params(groupId))
        assertTrue(asOtherTrainer.isError)
        assertTrue((asOtherTrainer as Result.Error).message!!.contains("no es tuyo"))

        val anonymous = generate(null)(GenerateSimulationReportUseCase.Params(groupId))
        assertTrue(anonymous.isError)
        assertTrue((anonymous as Result.Error).message!!.contains("inicia sesión"))
    }

    @Test
    fun `fails when the simulation does not exist`() = runBlocking {
        val result = generate(trainerId)(
            GenerateSimulationReportUseCase.Params("simulacro-inexistente")
        )

        assertTrue(result.isError)
        assertTrue((result as Result.Error).message!!.contains("No se encontró el simulacro"))
    }

    @Test
    fun `validates the simulation id and the repository read error`() = runBlocking {
        val blank = generate(trainerId)(GenerateSimulationReportUseCase.Params("  "))
        assertTrue(blank.isError)

        reportRepository.failGet = Exception("boom")
        simulationTraining(TEST_TIME_ID)
        val failed = generate(trainerId)(GenerateSimulationReportUseCase.Params(groupId))
        assertTrue(failed.isError)
        assertTrue((failed as Result.Error).message!!.contains("informe"))
    }

    // =========================================================================
    // FIRMA
    // =========================================================================

    @Test
    fun `signs a draft report and is idempotent`() = runBlocking {
        val report = generateReportWithData()

        val signed = sign(trainerId)(SignSimulationReportUseCase.Params(report.id))
            .getOrNull()!!

        assertEquals(SimulationReportStatus.SIGNED, signed.status)
        assertEquals(trainerId, signed.signedBy)
        assertNotNull(signed.signedAt)
        assertEquals(1, reportRepository.signCalls)

        val again = sign(trainerId)(SignSimulationReportUseCase.Params(report.id))
        assertTrue(again.isSuccess)
        assertEquals(1, reportRepository.signCalls, "Firmar dos veces no vuelve a escribir")
    }

    @Test
    fun `only the author trainer can sign`() = runBlocking {
        val report = generateReportWithData()

        val asClient = sign(clientId)(SignSimulationReportUseCase.Params(report.id))
        assertTrue(asClient.isError)
        assertTrue((asClient as Result.Error).message!!.contains("Solo un entrenador"))

        val asOther = sign(otherTrainerId)(SignSimulationReportUseCase.Params(report.id))
        assertTrue(asOther.isError)
        assertTrue((asOther as Result.Error).message!!.contains("entrenador autor"))

        val anonymous = sign(null)(SignSimulationReportUseCase.Params(report.id))
        assertTrue(anonymous.isError)
        assertTrue((anonymous as Result.Error).message!!.contains("inicia sesión"))
    }

    @Test
    fun `fails to sign an unknown report or when the repository fails`() = runBlocking {
        val unknown = sign(trainerId)(SignSimulationReportUseCase.Params("nope"))
        assertTrue(unknown.isError)
        assertTrue((unknown as Result.Error).message!!.contains("No se encontró"))

        val report = generateReportWithData()
        reportRepository.failSign = Exception("boom")
        val failed = sign(trainerId)(SignSimulationReportUseCase.Params(report.id))
        assertTrue(failed.isError)
        assertTrue((failed as Result.Error).message!!.contains("firmar"))
    }

    // =========================================================================
    // CONVERSION
    // =========================================================================

    @Test
    fun `converts a priority into a trainer assigned training and marks it`() = runBlocking {
        val report = generateReportWithData()
        val priority = report.priorities.first()
        val date = LocalDate(2030, 1, 7)

        val training = convert(trainerId)(
            ConvertPriorityToTrainingUseCase.Params(priority.id, date, 18)
        ).getOrNull()!!

        assertEquals(TrainingType.TRAINER_ASSIGNED, training.trainingType)
        assertEquals(clientId, training.clientId)
        assertEquals(trainerId, training.trainerId)
        assertEquals(priority.physicalTestId, training.physicalTestId)
        assertEquals(priority.title, training.title)
        assertTrue(training.description!!.contains(priority.reason))

        val local = training.scheduledDate.toLocalDateTime(APP_TIME_ZONE)
        assertEquals(date, local.date)
        assertEquals(18, local.hour)
        assertEquals(0, local.minute)

        val updated = reportRepository.getPriorities(report.id).first { it.id == priority.id }
        assertEquals(training.id, updated.convertedTrainingId)
        assertTrue(updated.isConverted)
    }

    @Test
    fun `does not duplicate a priority already converted`() = runBlocking {
        val report = generateReportWithData()
        val priority = report.priorities.first()

        val first = convert(trainerId)(
            ConvertPriorityToTrainingUseCase.Params(priority.id, LocalDate(2030, 1, 7))
        ).getOrNull()!!
        val second = convert(trainerId)(
            ConvertPriorityToTrainingUseCase.Params(priority.id, LocalDate(2030, 1, 14))
        ).getOrNull()!!

        assertEquals(first.id, second.id)
        assertEquals(
            1,
            trainingRepository.getAllTrainings().count {
                it.trainingType == TrainingType.TRAINER_ASSIGNED
            }
        )
    }

    @Test
    fun `uses next Monday at 18 by default`() = runBlocking {
        val report = generateReportWithData()
        val priority = report.priorities.first()

        val training = convert(trainerId)(
            ConvertPriorityToTrainingUseCase.Params(priority.id)
        ).getOrNull()!!

        val local = training.scheduledDate.toLocalDateTime(APP_TIME_ZONE)
        assertEquals(DayOfWeek.MONDAY, local.date.dayOfWeek)
        assertEquals(18, local.hour)
    }

    @Test
    fun `only the author trainer can convert a priority`() = runBlocking {
        val report = generateReportWithData()
        val priority = report.priorities.first()

        val asClient = convert(clientId)(
            ConvertPriorityToTrainingUseCase.Params(priority.id)
        )
        assertTrue(asClient.isError)
        assertTrue((asClient as Result.Error).message!!.contains("Solo un entrenador"))

        val asOther = convert(otherTrainerId)(
            ConvertPriorityToTrainingUseCase.Params(priority.id)
        )
        assertTrue(asOther.isError)
        assertTrue((asOther as Result.Error).message!!.contains("entrenador autor"))
    }

    @Test
    fun `removes the created training when marking the priority fails`() = runBlocking {
        val report = generateReportWithData()
        val priority = report.priorities.first()
        reportRepository.failMarkConverted = Exception("boom")

        val result = convert(trainerId)(
            ConvertPriorityToTrainingUseCase.Params(priority.id)
        )

        assertTrue(result.isError)
        assertTrue((result as Result.Error).message!!.contains("marcar"))
        assertEquals(
            0,
            trainingRepository.getAllTrainings().count {
                it.trainingType == TrainingType.TRAINER_ASSIGNED
            }
        )
    }

    @Test
    fun `validates the priority id and hour`() = runBlocking {
        val report = generateReportWithData()
        val priority = report.priorities.first()

        val blank = convert(trainerId)(ConvertPriorityToTrainingUseCase.Params(" "))
        assertTrue(blank.isError)

        val badHour = convert(trainerId)(
            ConvertPriorityToTrainingUseCase.Params(priority.id, LocalDate(2030, 1, 7), 24)
        )
        assertTrue(badHour.isError)
        assertTrue((badHour as Result.Error).message!!.contains("hora"))

        val unknown = convert(trainerId)(
            ConvertPriorityToTrainingUseCase.Params("prioridad-inexistente")
        )
        assertTrue(unknown.isError)
        assertTrue((unknown as Result.Error).message!!.contains("No se encontró la prioridad"))
    }

    // =========================================================================
    // LECTURA
    // =========================================================================

    @Test
    fun `reads the report of a simulation and validates the session`() = runBlocking {
        assertNull(
            getReport(trainerId)(GetSimulationReportUseCase.Params(groupId)).getOrNull()
        )

        val created = generateReportWithData()
        val loaded = getReport(trainerId)(GetSimulationReportUseCase.Params(groupId))
            .getOrNull()

        assertEquals(created.id, loaded?.id)
        assertEquals(2, loaded?.priorities?.size)

        val blank = getReport(trainerId)(GetSimulationReportUseCase.Params(" "))
        assertTrue(blank.isError)

        val anonymous = getReport(null)(GetSimulationReportUseCase.Params(groupId))
        assertTrue(anonymous.isError)
        assertTrue((anonymous as Result.Error).message!!.contains("inicia sesión"))
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private suspend fun generateReportWithData(): SimulationReport {
        val callId = createCall()
        val time = simulationTraining(TEST_TIME_ID)
        val reps = simulationTraining(TEST_REPS_ID)
        seedResult(time, value = 260.0, passed = false)
        seedResult(reps, value = 8.0, passed = false)
        seedScore(callId, TEST_TIME_ID, cut = 240.0, coefficient = 2.0, maxPoints = 30.0)
        seedScore(callId, TEST_REPS_ID, cut = 10.0, coefficient = 1.0, maxPoints = 10.0)

        return generate(trainerId)(GenerateSimulationReportUseCase.Params(groupId)).getOrNull()!!
    }

    private fun getCurrentUser(userId: String?): GetCurrentUserUseCase =
        GetCurrentUserUseCase(FakeAuthRepository(userId), userRepository)

    private fun generate(userId: String?) = GenerateSimulationReportUseCase(
        getCurrentUserUseCase = getCurrentUser(userId),
        simulationReportRepository = reportRepository,
        trainingRepository = trainingRepository,
        userRepository = userRepository,
        groupRepository = groupRepository,
        getSimulationScoreUseCase = scoreUseCase
    )

    private fun getReport(userId: String?) = GetSimulationReportUseCase(
        getCurrentUserUseCase = getCurrentUser(userId),
        simulationReportRepository = reportRepository
    )

    private fun sign(userId: String?) = SignSimulationReportUseCase(
        getCurrentUserUseCase = getCurrentUser(userId),
        simulationReportRepository = reportRepository
    )

    private fun convert(userId: String?) = ConvertPriorityToTrainingUseCase(
        getCurrentUserUseCase = getCurrentUser(userId),
        simulationReportRepository = reportRepository,
        trainingRepository = trainingRepository,
        createTrainingUseCase = com.oppositrack.domain.usecase.training.CreateTrainingUseCase(
            trainingRepository
        )
    )

    private fun client(): User = User(
        id = clientId,
        email = "report.client@test.com",
        name = "Report Client",
        role = UserRole.CLIENT,
        subscriptionType = SubscriptionType.FREE,
        oppositionId = oppositionId,
        gender = Gender.MALE,
        age = 30,
        trainerId = trainerId,
        createdAt = now,
        updatedAt = now
    )

    private fun trainer(id: String): User = User(
        id = id,
        email = id + "@test.com",
        name = "Trainer " + id,
        role = UserRole.TRAINER,
        subscriptionType = SubscriptionType.TRAINER_PRO,
        createdAt = now,
        updatedAt = now
    )

    private suspend fun createCall(): String {
        val result = callRepository.createCall(
            oppositionId = oppositionId,
            title = "Convocatoria de prueba",
            callDate = LocalDate(2099, 1, 1),
            registrationStart = null,
            registrationEnd = null,
            sourceUrl = null,
            notes = null,
            createdBy = trainerId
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
                id = "score-" + (nextScoreId++),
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

    private suspend fun simulationTraining(physicalTestId: String): Training {
        val result = trainingRepository.createTraining(
            clientId = clientId,
            trainerId = null,
            groupId = null,
            trainingType = TrainingType.TEST_SIMULATION,
            title = physicalTestId,
            description = "Simulacro de prueba",
            physicalTestId = physicalTestId,
            scheduledDate = scheduledDate,
            exercises = emptyList(),
            simulationGroupId = groupId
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

    private companion object {
        const val TEST_TIME_ID = "fake-physical-test-1"
        const val TEST_REPS_ID = "fake-physical-test-2"
        const val TEST_JUMP_ID = "fake-physical-test-3"
    }
}
