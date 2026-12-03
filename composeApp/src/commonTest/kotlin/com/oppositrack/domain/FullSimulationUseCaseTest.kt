package com.oppositrack.domain

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeOppositionRepository
import com.oppositrack.data.repository.fake.FakeTestResultRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingExercise
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.usecase.opposition.GetPhysicalTestsForOppositionUseCase
import com.oppositrack.domain.usecase.simulation.CreateFullSimulationUseCase
import com.oppositrack.domain.usecase.simulation.GetFullSimulationSummaryUseCase
import com.oppositrack.domain.usecase.training.CreateTrainingUseCase
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * Tests de F-03 (crear simulacro completo) y F-04 (resumen global), con fakes
 * in-memory. No tocan Supabase.
 */
class FullSimulationUseCaseTest {

    private lateinit var trainingRepository: FakeTrainingRepository
    private lateinit var testResultRepository: FakeTestResultRepository
    private lateinit var oppositionRepository: FakeOppositionRepository
    private lateinit var getPhysicalTests: GetPhysicalTestsForOppositionUseCase
    private lateinit var createFullSimulation: CreateFullSimulationUseCase
    private lateinit var getSummary: GetFullSimulationSummaryUseCase

    private val clientId = "fake-client-1"
    private val oppositionId = "fake-opposition-1"
    private val scheduledDate: Instant = Instant.parse("2026-12-15T18:00:00Z")

    @BeforeTest
    fun setup() {
        trainingRepository = FakeTrainingRepository()
        // Aislamos los datos de ejemplo: ids y resultados previos no deben mezclarse.
        trainingRepository.clear()

        testResultRepository = FakeTestResultRepository()
        testResultRepository.clear()

        oppositionRepository = FakeOppositionRepository()
        getPhysicalTests = GetPhysicalTestsForOppositionUseCase(oppositionRepository)
        createFullSimulation = CreateFullSimulationUseCase(
            getPhysicalTestsForOpposition = getPhysicalTests,
            createTraining = CreateTrainingUseCase(trainingRepository)
        )
        getSummary = GetFullSimulationSummaryUseCase(
            trainingRepository = trainingRepository,
            testResultRepository = testResultRepository,
            oppositionRepository = oppositionRepository
        )
    }

    @AfterTest
    fun teardown() {
        trainingRepository.clear()
        testResultRepository.clear()
        oppositionRepository.clear()
    }

    // =========================================================================
    // F-03 · CreateFullSimulationUseCase
    // =========================================================================

    @Test
    fun `creates one TEST_SIMULATION per physical test, all in the same group`() = runBlocking {
        val tests = oppositionRepository.getAllPhysicalTests()

        val result = createFullSimulation(
            CreateFullSimulationUseCase.Params(
                clientId = clientId,
                trainerId = null,
                oppositionId = oppositionId,
                title = "Simulacro de diciembre",
                scheduledDate = scheduledDate
            )
        )

        assertTrue(result.isSuccess)
        val group = result.getOrNull()!!

        assertTrue(group.groupId.isNotBlank())
        assertEquals(oppositionId, group.oppositionId)
        assertEquals("Simulacro de diciembre", group.title)
        assertEquals(scheduledDate, group.scheduledDate)
        assertEquals(tests.size, group.total)
        assertTrue(group.isComplete)

        assertEquals(tests.map { it.id }, group.trainings.map { it.physicalTestId })
        assertEquals(tests.map { it.name }, group.trainings.map { it.title })
        group.trainings.forEach { training ->
            assertEquals(TrainingType.TEST_SIMULATION, training.trainingType)
            assertEquals(group.groupId, training.simulationGroupId)
            assertEquals("Simulacro de diciembre", training.description)
            assertEquals(scheduledDate, training.scheduledDate)
            assertTrue(training.exercises.isEmpty())
        }

        // Persistidos con el mismo grupo
        val stored = (trainingRepository.getTrainingsForClient(clientId) as Result.Success).data
        assertEquals(tests.size, stored.count { it.simulationGroupId == group.groupId })
    }

    @Test
    fun `each simulation gets a different group id`() = runBlocking {
        val params = CreateFullSimulationUseCase.Params(
            clientId = clientId,
            oppositionId = oppositionId,
            title = "Simulacro",
            scheduledDate = scheduledDate
        )

        val first = createFullSimulation(params).getOrNull()!!
        val second = createFullSimulation(params).getOrNull()!!

        assertNotEquals(first.groupId, second.groupId)
        assertEquals(first.total * 2, trainingRepository.getAllTrainings().size)
    }

    @Test
    fun `rejects blank ids and title`() = runBlocking {
        val base = CreateFullSimulationUseCase.Params(
            clientId = clientId,
            trainerId = null,
            oppositionId = oppositionId,
            title = "Simulacro",
            scheduledDate = scheduledDate
        )

        assertTrue(createFullSimulation(base.copy(clientId = "  ")).isError)
        assertTrue(createFullSimulation(base.copy(oppositionId = "")).isError)
        assertTrue(createFullSimulation(base.copy(title = "   ")).isError)
        assertTrue(createFullSimulation(base.copy(title = "x".repeat(101))).isError)
        assertEquals(0, trainingRepository.getAllTrainings().size)
    }

    @Test
    fun `fails clearly when the opposition has no physical tests`() = runBlocking {
        oppositionRepository.clear()

        val result = createFullSimulation(
            CreateFullSimulationUseCase.Params(
                clientId = clientId,
                oppositionId = oppositionId,
                title = "Simulacro",
                scheduledDate = scheduledDate
            )
        )

        assertTrue(result.isError)
        val error = result as Result.Error
        assertTrue(error.message!!.contains("no tiene pruebas físicas"))
        assertEquals(0, trainingRepository.getAllTrainings().size)
    }

    @Test
    fun `a failing insert returns an error and leaves a partial group without rollback`() = runBlocking {
        val tests = oppositionRepository.getAllPhysicalTests()
        val failingRepository = FailingTrainingRepository(trainingRepository, tests[1].id)
        val useCase = CreateFullSimulationUseCase(
            getPhysicalTestsForOpposition = getPhysicalTests,
            createTraining = CreateTrainingUseCase(failingRepository)
        )

        val result = useCase(
            CreateFullSimulationUseCase.Params(
                clientId = clientId,
                oppositionId = oppositionId,
                title = "Simulacro",
                scheduledDate = scheduledDate
            )
        )

        assertTrue(result.isError)
        val message = (result as Result.Error).message!!
        assertTrue(message.contains("1 de ${tests.size} pruebas creadas"))
        assertTrue(message.contains("Fallo simulado"))

        // Sin rollback: la primera prueba queda persistida con el grupo.
        val stored = trainingRepository.getAllTrainings().filter { it.simulationGroupId != null }
        assertEquals(1, stored.size)
    }

    // =========================================================================
    // F-04 · GetFullSimulationSummaryUseCase
    // =========================================================================

    @Test
    fun `summary counts passed, failed and pending tests`() = runBlocking {
        // 4 pruebas: 2 aptos, 1 suspenso, 1 pendiente
        oppositionRepository.addPhysicalTest("Natación 50 m", TestUnit.TIME, orderIndex = 4)
        val group = createFullSimulation(
            CreateFullSimulationUseCase.Params(
                clientId = clientId,
                trainerId = null,
                oppositionId = oppositionId,
                title = "Simulacro completo",
                scheduledDate = scheduledDate
            )
        ).getOrNull()!!

        recordResult(group.trainings[0], value = 210.0, passed = true)
        recordResult(group.trainings[1], value = 30.0, passed = true)
        recordResult(group.trainings[2], value = 180.0, passed = false)
        // group.trainings[3] sin resultado → pendiente

        val summary = getSummary(
            GetFullSimulationSummaryUseCase.Params(clientId, group.groupId)
        ).getOrNull()!!

        assertEquals(group.groupId, summary.groupId)
        assertEquals("Simulacro completo", summary.title)
        assertEquals(scheduledDate, summary.scheduledDate)
        assertEquals(4, summary.total)
        assertEquals(2, summary.passedCount)
        assertEquals(1, summary.failedCount)
        assertEquals(1, summary.pendingCount)
        assertFalse(summary.isCompleted)
        assertFalse(summary.isAllPassed)

        assertEquals(group.trainings.map { it.title }, summary.tests.map { it.testName })
        assertEquals(group.trainings.map { it.physicalTestId }, summary.tests.map { it.testId })

        assertTrue(summary.tests[0].hasResult)
        assertEquals(210.0, summary.tests[0].resultValue)
        assertEquals(true, summary.tests[0].passed)

        assertTrue(summary.tests[2].hasResult)
        assertEquals(false, summary.tests[2].passed)

        val pending = summary.tests[3]
        assertFalse(pending.hasResult)
        assertNull(pending.passed)
        assertNull(pending.resultValue)
    }

    @Test
    fun `summary links each test with its training and measurement unit`() = runBlocking {
        val group = createFullSimulation(
            CreateFullSimulationUseCase.Params(
                clientId = clientId,
                oppositionId = oppositionId,
                title = "Simulacro enlazado",
                scheduledDate = scheduledDate
            )
        ).getOrNull()!!

        val summary = getSummary(
            GetFullSimulationSummaryUseCase.Params(clientId, group.groupId)
        ).getOrNull()!!

        assertEquals(group.trainings.map { it.id }, summary.tests.map { it.trainingId })
        assertTrue(
            summary.tests.all { it.measurementUnit != null },
            "Todas las pruebas del simulacro deben traer su unidad desde el batch"
        )
    }

    @Test
    fun `summary is completed when every test has a result`() = runBlocking {
        val group = createFullSimulation(
            CreateFullSimulationUseCase.Params(
                clientId = clientId,
                oppositionId = oppositionId,
                title = "Simulacro",
                scheduledDate = scheduledDate
            )
        ).getOrNull()!!

        group.trainings.forEach { recordResult(it, value = 200.0, passed = true) }

        val summary = getSummary(
            GetFullSimulationSummaryUseCase.Params(clientId, group.groupId)
        ).getOrNull()!!

        assertEquals(group.total, summary.passedCount)
        assertEquals(0, summary.pendingCount)
        assertTrue(summary.isCompleted)
        assertTrue(summary.isAllPassed)
    }

    @Test
    fun `summary ignores trainings from other groups and other clients`() = runBlocking {
        val group = createFullSimulation(
            CreateFullSimulationUseCase.Params(
                clientId = clientId,
                oppositionId = oppositionId,
                title = "Simulacro",
                scheduledDate = scheduledDate
            )
        ).getOrNull()!!

        trainingRepository.createTraining(
            clientId = clientId,
            trainerId = null,
            groupId = null,
            trainingType = TrainingType.FREE,
            title = "Entrenamiento suelto",
            description = null,
            physicalTestId = null,
            scheduledDate = scheduledDate,
            exercises = emptyList()
        )

        val summary = getSummary(
            GetFullSimulationSummaryUseCase.Params(clientId, group.groupId)
        ).getOrNull()!!

        assertEquals(group.total, summary.total)
        assertTrue(summary.tests.none { it.testName == "Entrenamiento suelto" })
    }

    @Test
    fun `summary fails for unknown or invalid groups`() = runBlocking {
        val group = createFullSimulation(
            CreateFullSimulationUseCase.Params(
                clientId = clientId,
                oppositionId = oppositionId,
                title = "Simulacro",
                scheduledDate = scheduledDate
            )
        ).getOrNull()!!

        val unknown = getSummary(
            GetFullSimulationSummaryUseCase.Params(clientId, "grupo-inexistente")
        )
        assertTrue(unknown.isError)
        assertTrue((unknown as Result.Error).message!!.contains("No se encontró el simulacro"))

        assertTrue(getSummary(GetFullSimulationSummaryUseCase.Params("", group.groupId)).isError)
        assertTrue(getSummary(GetFullSimulationSummaryUseCase.Params(clientId, " ")).isError)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private suspend fun recordResult(training: Training, value: Double, passed: Boolean) {
        val physicalTestId = assertNotNull(training.physicalTestId)
        testResultRepository.recordTestResult(
            clientId = clientId,
            physicalTestId = physicalTestId,
            trainingId = training.id,
            value = value,
            passed = passed,
            notes = null
        )
    }

    /**
     * Delega en [FakeTrainingRepository] y falla al crear la prueba indicada, para
     * comprobar el comportamiento ante un grupo parcial.
     */
    private class FailingTrainingRepository(
        private val delegate: TrainingRepository,
        private val failOnPhysicalTestId: String
    ) : TrainingRepository by delegate {

        override suspend fun createTraining(
            clientId: String,
            trainerId: String?,
            groupId: String?,
            trainingType: TrainingType,
            title: String,
            description: String?,
            physicalTestId: String?,
            templateId: String?,
            difficulty: TemplateDifficulty?,
            category: TemplateCategory?,
            estimatedDuration: Int?,
            scheduledDate: Instant,
            exercises: List<TrainingExercise>,
            color: String?,
            simulationGroupId: String?
        ): Result<Training> {
            if (physicalTestId == failOnPhysicalTestId) {
                return Result.error(Exception("Fallo simulado"), "Fallo simulado al crear la prueba")
            }
            return delegate.createTraining(
                clientId = clientId,
                trainerId = trainerId,
                groupId = groupId,
                trainingType = trainingType,
                title = title,
                description = description,
                physicalTestId = physicalTestId,
                templateId = templateId,
                difficulty = difficulty,
                category = category,
                estimatedDuration = estimatedDuration,
                scheduledDate = scheduledDate,
                exercises = exercises,
                color = color,
                simulationGroupId = simulationGroupId
            )
        }
    }
}
