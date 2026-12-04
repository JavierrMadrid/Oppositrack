package com.oppositrack.domain

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeAdjustmentRequestRepository
import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeOppositionRepository
import com.oppositrack.data.repository.fake.FakeTestResultRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.AdjustmentReason
import com.oppositrack.domain.model.AdjustmentRequest
import com.oppositrack.domain.model.AdjustmentRequestContext
import com.oppositrack.domain.model.AdjustmentRequestWithContext
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.adjustment.GetPendingAdjustmentsWithContextUseCase
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn

/**
 * Tests de [GetPendingAdjustmentsWithContextUseCase] (P-11) con fakes
 * in-memory. El reloj está fijado para que la ventana de 14 días y los días
 * hasta el examen sean deterministas.
 */
class GetPendingAdjustmentsWithContextUseCaseTest {

    private lateinit var adjustmentRepository: FakeAdjustmentRequestRepository
    private lateinit var trainingRepository: FakeTrainingRepository
    private lateinit var testResultRepository: FakeTestResultRepository
    private lateinit var userRepository: FakeUserRepository
    private lateinit var oppositionRepository: FakeOppositionRepository

    private fun useCase(
        sessionUserId: String? = TRAINER_ID,
        clock: Clock = FixedClock(FIXED_NOW)
    ): GetPendingAdjustmentsWithContextUseCase =
        GetPendingAdjustmentsWithContextUseCase(
            getCurrentUserUseCase = GetCurrentUserUseCase(
                authRepository = FakeAuthRepository(sessionUserId),
                userRepository = userRepository
            ),
            adjustmentRequestRepository = adjustmentRepository,
            trainingRepository = trainingRepository,
            testResultRepository = testResultRepository,
            userRepository = userRepository,
            oppositionRepository = oppositionRepository,
            clock = clock
        )

    @BeforeTest
    fun setup() {
        adjustmentRepository = FakeAdjustmentRequestRepository()
        trainingRepository = FakeTrainingRepository()
        testResultRepository = FakeTestResultRepository()
        userRepository = FakeUserRepository()
        oppositionRepository = FakeOppositionRepository()

        // Aislar los datos de ejemplo de los fakes.
        trainingRepository.clear()
        testResultRepository.clear()
        userRepository.clear()
        oppositionRepository.reset()

        userRepository.addUser(trainerUser(TRAINER_ID))
        userRepository.addUser(clientUser(CLIENT_ID, examDate = LocalDate(2026, 12, 31)))
    }

    @AfterTest
    fun teardown() {
        adjustmentRepository.clear()
        trainingRepository.clear()
        testResultRepository.clear()
        userRepository.clear()
        oppositionRepository.clear()
    }

    // =========================================================================
    // VENTANA Y ADHERENCIA
    // =========================================================================

    @Test
    fun emptyQueueReturnsEmptyListWithoutExtraQueries() = runBlocking {
        val result = useCase()()

        assertTrue(result.isSuccess)
        assertTrue(result.getOrNull()!!.isEmpty())
        assertEquals(1, adjustmentRepository.getPendingForTrainerCalls)
        assertEquals(0, trainingRepository.getTrainingsForClientsCalls)
        assertEquals(0, testResultRepository.getTestResultsForClientsCalls)
        assertEquals(0, userRepository.getUsersByIdsCalls)
        assertEquals(0, oppositionRepository.getPhysicalTestsByIdsCalls)
    }

    @Test
    fun adherenceIsZeroWhenNothingIsCompleted() = runBlocking {
        seedRequest()
        trainingRepository.seed(training("t1", CLIENT_ID, date(2026, 12, 3), TrainingStatus.SCHEDULED))
        trainingRepository.seed(training("t2", CLIENT_ID, date(2026, 11, 25), TrainingStatus.MISSED))

        val context = contextOf(useCase()())

        assertEquals(0, context.adherencePercent)
        assertEquals(0, context.completedTrainings14d)
        assertEquals(2, context.scheduledTrainings14d)
    }

    @Test
    fun adherenceIsHundredWhenEverythingIsCompleted() = runBlocking {
        seedRequest()
        trainingRepository.seed(training("t1", CLIENT_ID, date(2026, 12, 4), TrainingStatus.COMPLETED))
        trainingRepository.seed(training("t2", CLIENT_ID, date(2026, 12, 1), TrainingStatus.COMPLETED))
        trainingRepository.seed(training("t3", CLIENT_ID, date(2026, 11, 21), TrainingStatus.COMPLETED))

        val context = contextOf(useCase()())

        assertEquals(100, context.adherencePercent)
        assertEquals(3, context.completedTrainings14d)
        assertEquals(3, context.scheduledTrainings14d)
    }

    @Test
    fun adherenceRoundsToTheNearestInteger() = runBlocking {
        seedRequest()
        trainingRepository.seed(training("t1", CLIENT_ID, date(2026, 12, 4), TrainingStatus.COMPLETED))
        trainingRepository.seed(training("t2", CLIENT_ID, date(2026, 12, 3), TrainingStatus.COMPLETED))
        trainingRepository.seed(training("t3", CLIENT_ID, date(2026, 12, 2), TrainingStatus.MISSED))

        val context = contextOf(useCase()())

        // 2/3 = 66,66... -> 67
        assertEquals(67, context.adherencePercent)
    }

    @Test
    fun adherenceIsNullWithoutScheduledTrainings() = runBlocking {
        seedRequest()
        // Nota dentro de la ventana: no cuenta.
        trainingRepository.seed(
            training(
                id = "note",
                clientId = CLIENT_ID,
                scheduledDate = date(2026, 12, 3),
                status = TrainingStatus.COMPLETED,
                type = TrainingType.NOTE,
                title = "Descanso"
            )
        )
        // Cancelado dentro de la ventana: no cuenta.
        trainingRepository.seed(training("cancelled", CLIENT_ID, date(2026, 12, 2), TrainingStatus.CANCELLED))
        // Fuera de la ventana: no cuenta.
        trainingRepository.seed(training("old", CLIENT_ID, date(2026, 11, 20), TrainingStatus.COMPLETED))

        val context = contextOf(useCase()())

        assertNull(context.adherencePercent)
        assertEquals(0, context.completedTrainings14d)
        assertEquals(0, context.scheduledTrainings14d)
    }

    @Test
    fun windowIncludesBothTodayAndThirteenDaysAgo() = runBlocking {
        seedRequest()
        trainingRepository.seed(training("today", CLIENT_ID, date(2026, 12, 4), TrainingStatus.COMPLETED))
        trainingRepository.seed(training("boundary", CLIENT_ID, date(2026, 11, 21), TrainingStatus.COMPLETED))
        trainingRepository.seed(training("outside", CLIENT_ID, date(2026, 11, 20), TrainingStatus.COMPLETED))

        val context = contextOf(useCase()())

        assertEquals(2, context.scheduledTrainings14d)
        assertEquals(2, context.completedTrainings14d)
    }

    // =========================================================================
    // RPE MEDIO
    // =========================================================================

    @Test
    fun averageRpeIgnoresNullsAndNonCompletedTrainings() = runBlocking {
        seedRequest()
        trainingRepository.seed(training("t1", CLIENT_ID, date(2026, 12, 4), TrainingStatus.COMPLETED, rpe = 6))
        trainingRepository.seed(training("t2", CLIENT_ID, date(2026, 12, 3), TrainingStatus.COMPLETED, rpe = 8))
        // Completado sin RPE: no entra en la media.
        trainingRepository.seed(training("t3", CLIENT_ID, date(2026, 12, 2), TrainingStatus.COMPLETED, rpe = null))
        // No completado con RPE: no entra.
        trainingRepository.seed(training("t4", CLIENT_ID, date(2026, 12, 1), TrainingStatus.SCHEDULED, rpe = 10))

        val context = contextOf(useCase()())

        assertEquals(7.0, context.averageRpe)
    }

    @Test
    fun averageRpeIsRoundedToOneDecimal() = runBlocking {
        seedRequest()
        trainingRepository.seed(training("t1", CLIENT_ID, date(2026, 12, 4), TrainingStatus.COMPLETED, rpe = 7))
        trainingRepository.seed(training("t2", CLIENT_ID, date(2026, 12, 3), TrainingStatus.COMPLETED, rpe = 8))
        trainingRepository.seed(training("t3", CLIENT_ID, date(2026, 12, 2), TrainingStatus.COMPLETED, rpe = 8))

        val context = contextOf(useCase()())

        // 7,666... -> 7,7
        assertEquals(7.7, context.averageRpe)
    }

    @Test
    fun averageRpeIsNullWithoutData() = runBlocking {
        seedRequest()
        trainingRepository.seed(training("t1", CLIENT_ID, date(2026, 12, 4), TrainingStatus.COMPLETED))
        trainingRepository.seed(training("t2", CLIENT_ID, date(2026, 12, 3), TrainingStatus.MISSED, rpe = 9))

        val context = contextOf(useCase()())

        assertNull(context.averageRpe)
    }

    // =========================================================================
    // ÚLTIMA MARCA
    // =========================================================================

    @Test
    fun lastResultPicksTheMostRecentAndResolvesNameAndUnit() = runBlocking {
        seedRequest()
        testResultRepository.seed(result("r1", "fake-physical-test-1", 250.0, false, "2026-11-20T10:00:00Z"))
        testResultRepository.seed(result("r2", "fake-physical-test-2", 45.0, true, "2026-12-02T10:00:00Z"))
        testResultRepository.seed(result("r3", "fake-physical-test-1", 230.0, true, "2026-11-28T10:00:00Z"))

        val context = contextOf(useCase()())

        val last = assertNotNull(context.lastResult)
        assertEquals("Flexiones", last.physicalTestName)
        assertEquals(45.0, last.value)
        assertEquals(TestUnit.REPETITIONS, last.unit)
        assertTrue(last.passed)
        assertEquals(Instant.parse("2026-12-02T10:00:00Z"), last.recordedDate)
    }

    @Test
    fun lastResultIgnoresOtherClientsResults() = runBlocking {
        userRepository.addUser(clientUser(OTHER_CLIENT_ID))
        seedRequest()
        testResultRepository.seed(result("mine", "fake-physical-test-2", 30.0, true, "2026-11-25T10:00:00Z"))
        testResultRepository.seed(
            result("other", "fake-physical-test-1", 200.0, true, "2026-12-03T10:00:00Z", clientId = OTHER_CLIENT_ID)
        )

        val context = contextOf(useCase()())

        assertEquals("Flexiones", assertNotNull(context.lastResult).physicalTestName)
    }

    @Test
    fun lastResultIsNullWithoutResults() = runBlocking {
        seedRequest()

        val context = contextOf(useCase()())

        assertNull(context.lastResult)
    }

    @Test
    fun lastResultIsNullWhenThePhysicalTestIsUnknown() = runBlocking {
        seedRequest()
        testResultRepository.seed(result("r1", "deleted-test", 10.0, true, "2026-12-02T10:00:00Z"))

        val context = contextOf(useCase()())

        assertNull(context.lastResult)
    }

    // =========================================================================
    // DÍAS HASTA EL EXAMEN
    // =========================================================================

    @Test
    fun daysToExamIsPositiveForAFutureExam() = runBlocking {
        seedRequest()

        val context = contextOf(useCase()())

        // 2026-12-31 - 2026-12-04
        assertEquals(27, context.daysToExam)
    }

    @Test
    fun daysToExamIsNegativeWhenTheExamAlreadyPassed() = runBlocking {
        userRepository.addUser(clientUser(CLIENT_ID, examDate = LocalDate(2026, 11, 30)))
        seedRequest()

        val context = contextOf(useCase()())

        assertEquals(-4, context.daysToExam)
    }

    @Test
    fun daysToExamIsNullWithoutDate() = runBlocking {
        userRepository.addUser(clientUser(CLIENT_ID, examDate = null))
        seedRequest()

        val context = contextOf(useCase()())

        assertNull(context.daysToExam)
    }

    @Test
    fun daysToExamUsesMadridLocalDate() = runBlocking {
        // 2026-12-04 23:30 UTC = 2026-12-05 00:30 en Madrid.
        val lateNightClock = FixedClock(Instant.parse("2026-12-04T23:30:00Z"))
        userRepository.addUser(clientUser(CLIENT_ID, examDate = LocalDate(2026, 12, 6)))
        seedRequest()

        val context = contextOf(useCase(clock = lateNightClock)())

        assertEquals(1, context.daysToExam)
    }

    // =========================================================================
    // SESIÓN ANCLA
    // =========================================================================

    @Test
    fun anchorTrainingResolvesTitleAndDate() = runBlocking {
        val anchor = training(
            id = "anchor",
            clientId = CLIENT_ID,
            scheduledDate = date(2026, 12, 2),
            status = TrainingStatus.SCHEDULED,
            title = "Series 400 m"
        )
        trainingRepository.seed(anchor)
        seedRequest(trainingId = "anchor")

        val context = contextOf(useCase()())

        assertEquals("Series 400 m", context.trainingTitle)
        assertEquals(anchor.scheduledDate, context.trainingDate)
    }

    @Test
    fun requestWithoutAnchorHasNoTrainingData() = runBlocking {
        seedRequest(trainingId = null)
        trainingRepository.seed(training("other", CLIENT_ID, date(2026, 12, 2), TrainingStatus.SCHEDULED))

        val context = contextOf(useCase()())

        assertNull(context.trainingTitle)
        assertNull(context.trainingDate)
    }

    // =========================================================================
    // ORDEN, AISLAMIENTO ENTRE CLIENTES Y N+1
    // =========================================================================

    @Test
    fun requestsAreOrderedNewestFirst() = runBlocking {
        adjustmentRepository.seed(request("older", createdAt = "2026-12-04T09:00:00Z"))
        adjustmentRepository.seed(request("newer", createdAt = "2026-12-04T11:00:00Z"))

        val items = useCase()().getOrNull()!!

        assertEquals(listOf("newer", "older"), items.map { it.request.id })
    }

    @Test
    fun eachRequestGetsItsOwnClientsContext() = runBlocking {
        userRepository.addUser(clientUser(OTHER_CLIENT_ID, examDate = LocalDate(2026, 12, 10)))
        adjustmentRepository.seed(request("a", clientId = CLIENT_ID))
        adjustmentRepository.seed(request("b", clientId = OTHER_CLIENT_ID))
        trainingRepository.seed(training("a1", CLIENT_ID, date(2026, 12, 4), TrainingStatus.COMPLETED))
        trainingRepository.seed(training("b1", OTHER_CLIENT_ID, date(2026, 12, 4), TrainingStatus.MISSED))
        trainingRepository.seed(training("b2", OTHER_CLIENT_ID, date(2026, 12, 3), TrainingStatus.MISSED))

        val items = useCase()().getOrNull()!!.associateBy { it.request.id }

        assertEquals(100, items.getValue("a").context.adherencePercent)
        assertEquals(27, items.getValue("a").context.daysToExam)
        assertEquals(0, items.getValue("b").context.adherencePercent)
        assertEquals(2, items.getValue("b").context.scheduledTrainings14d)
        assertEquals(6, items.getValue("b").context.daysToExam)
    }

    @Test
    fun batchesDataPerClientInsteadOfPerRequest() = runBlocking {
        userRepository.addUser(clientUser(OTHER_CLIENT_ID))
        repeat(3) { index ->
            adjustmentRepository.seed(
                request("a-$index", clientId = CLIENT_ID, createdAt = "2026-12-04T1$index:00:00Z")
            )
        }
        adjustmentRepository.seed(request("b-0", clientId = OTHER_CLIENT_ID))
        trainingRepository.seed(training("a1", CLIENT_ID, date(2026, 12, 4), TrainingStatus.COMPLETED))
        trainingRepository.seed(training("b1", OTHER_CLIENT_ID, date(2026, 12, 4), TrainingStatus.COMPLETED))
        testResultRepository.seed(result("ra", "fake-physical-test-1", 240.0, true, "2026-12-01T10:00:00Z"))
        testResultRepository.seed(
            result("rb", "fake-physical-test-2", 40.0, true, "2026-12-01T10:00:00Z", clientId = OTHER_CLIENT_ID)
        )

        val result = useCase()()

        assertTrue(result.isSuccess)
        assertEquals(4, result.getOrNull()!!.size)
        // Una sola llamada por lote, independientemente del número de solicitudes.
        assertEquals(1, adjustmentRepository.getPendingForTrainerCalls)
        assertEquals(1, trainingRepository.getTrainingsForClientsCalls)
        assertEquals(1, testResultRepository.getTestResultsForClientsCalls)
        assertEquals(1, userRepository.getUsersByIdsCalls)
        assertEquals(1, oppositionRepository.getPhysicalTestsByIdsCalls)
    }

    // =========================================================================
    // ERRORES
    // =========================================================================

    @Test
    fun rejectsAClientSession() = runBlocking {
        userRepository.addUser(clientUser(CLIENT_ID))

        val result = useCase(sessionUserId = CLIENT_ID)()

        assertTrue(result.isError)
        assertEquals(0, adjustmentRepository.getPendingForTrainerCalls)
    }

    @Test
    fun rejectsAMissingSession() = runBlocking {
        assertTrue(useCase(sessionUserId = null)().isError)
    }

    @Test
    fun propagatesQueueErrors() = runBlocking {
        adjustmentRepository.failGetPending = IllegalStateException("fallo simulado")

        assertTrue(useCase()().isError)
    }

    @Test
    fun propagatesUserBatchErrors() = runBlocking {
        seedRequest()
        userRepository.failGetUsersByIds = IllegalStateException("fallo simulado")

        assertContextError(useCase()())
    }

    @Test
    fun propagatesTrainingBatchErrors() = runBlocking {
        seedRequest()
        trainingRepository.failGetTrainingsForClients = IllegalStateException("fallo simulado")

        assertContextError(useCase()())
    }

    @Test
    fun propagatesResultBatchErrors() = runBlocking {
        seedRequest()
        testResultRepository.failGetTestResultsForClients = IllegalStateException("fallo simulado")

        assertContextError(useCase()())
    }

    @Test
    fun propagatesPhysicalTestBatchErrors() = runBlocking {
        seedRequest()
        testResultRepository.seed(result("r1", "fake-physical-test-1", 240.0, true, "2026-12-01T10:00:00Z"))
        oppositionRepository.failGetPhysicalTestsByIds = IllegalStateException("fallo simulado")

        val outcome = useCase()()
        assertEquals(1, testResultRepository.getTestResultsForClientsCalls)
        assertEquals(1, oppositionRepository.getPhysicalTestsByIdsCalls)
        assertContextError(outcome)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun assertContextError(result: Result<List<AdjustmentRequestWithContext>>) {
        assertTrue(result.isError)
        assertTrue((result as Result.Error).message?.contains("contexto") == true)
    }

    private fun contextOf(
        result: Result<List<AdjustmentRequestWithContext>>
    ): AdjustmentRequestContext = result.getOrNull()!!.single().context

    private fun seedRequest(
        id: String = "request-1",
        clientId: String = CLIENT_ID,
        trainingId: String? = null,
        createdAt: String = "2026-12-04T10:00:00Z"
    ) {
        adjustmentRepository.seed(
            AdjustmentRequest(
                id = id,
                clientId = clientId,
                trainerId = TRAINER_ID,
                trainingId = trainingId,
                clientName = "Cliente",
                reason = AdjustmentReason.PAIN,
                message = null,
                createdAt = Instant.parse(createdAt)
            )
        )
    }

    private fun request(
        id: String,
        clientId: String = CLIENT_ID,
        createdAt: String = "2026-12-04T10:00:00Z"
    ) = AdjustmentRequest(
        id = id,
        clientId = clientId,
        trainerId = TRAINER_ID,
        reason = AdjustmentReason.PAIN,
        createdAt = Instant.parse(createdAt)
    )

    private fun training(
        id: String,
        clientId: String,
        scheduledDate: LocalDate,
        status: TrainingStatus,
        type: TrainingType = TrainingType.FREE,
        rpe: Int? = null,
        title: String = "Sesión $id"
    ): Training {
        val now = Instant.parse("2026-11-01T10:00:00Z")
        return Training(
            id = id,
            clientId = clientId,
            trainerId = TRAINER_ID,
            trainingType = type,
            title = title,
            scheduledDate = scheduledDate.atStartOfDayIn(APP_TIME_ZONE),
            status = status,
            createdAt = now,
            updatedAt = now,
            rpe = rpe
        )
    }

    private fun result(
        id: String,
        physicalTestId: String,
        value: Double,
        passed: Boolean,
        recordedDate: String,
        clientId: String = CLIENT_ID
    ): TestResult {
        val instant = Instant.parse(recordedDate)
        return TestResult(
            id = id,
            clientId = clientId,
            physicalTestId = physicalTestId,
            value = value,
            passed = passed,
            recordedDate = instant,
            createdAt = instant
        )
    }

    private fun date(year: Int, month: Int, day: Int): LocalDate = LocalDate(year, month, day)

    private fun trainerUser(id: String): User {
        val now = Instant.parse("2026-01-01T00:00:00Z")
        return User(
            id = id,
            email = id + "@test.com",
            name = "Entrenador",
            role = UserRole.TRAINER,
            subscriptionType = SubscriptionType.TRAINER_PRO,
            createdAt = now,
            updatedAt = now
        )
    }

    private fun clientUser(id: String, examDate: LocalDate? = null): User {
        val now = Instant.parse("2026-01-01T00:00:00Z")
        return User(
            id = id,
            email = id + "@test.com",
            name = "Cliente " + id,
            role = UserRole.CLIENT,
            subscriptionType = SubscriptionType.FREE,
            gender = Gender.MALE,
            examDate = examDate,
            trainerId = TRAINER_ID,
            createdAt = now,
            updatedAt = now
        )
    }

    private class FixedClock(private val instant: Instant) : Clock {
        override fun now(): Instant = instant
    }

    private companion object {
        val FIXED_NOW: Instant = Instant.parse("2026-12-04T12:00:00Z")

        const val TRAINER_ID = "test-trainer"
        const val CLIENT_ID = "test-client"
        const val OTHER_CLIENT_ID = "test-client-2"
    }
}
