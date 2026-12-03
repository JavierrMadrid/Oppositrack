package com.oppositrack.domain

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeOppositionRepository
import com.oppositrack.data.repository.fake.FakeTestResultRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.ProgressTrend
import com.oppositrack.domain.usecase.progress.GetStatsOverviewUseCase
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Verifica que el caso de uso batch construye el mismo progreso que el cálculo
 * original y que agrupa todos los resultados por prueba.
 */
class GetStatsOverviewUseCaseTest {

    private lateinit var testResultRepository: FakeTestResultRepository
    private lateinit var oppositionRepository: FakeOppositionRepository
    private lateinit var userRepository: FakeUserRepository
    private lateinit var getStatsOverview: GetStatsOverviewUseCase

    private val clientId = "fake-client-1"
    private val oppositionId = "fake-opposition-1"

    @BeforeTest
    fun setup() {
        testResultRepository = FakeTestResultRepository()
        oppositionRepository = FakeOppositionRepository()
        userRepository = FakeUserRepository()
        getStatsOverview = GetStatsOverviewUseCase(
            testResultRepository = testResultRepository,
            oppositionRepository = oppositionRepository,
            userRepository = userRepository
        )
    }

    @AfterTest
    fun teardown() {
        testResultRepository.clear()
        oppositionRepository.clear()
        userRepository.clear()
    }

    @Test
    fun `builds progress from the latest result and groups every result ascending`() = runBlocking {
        userRepository.updateOpposition(
            userId = clientId,
            oppositionId = oppositionId,
            gender = Gender.MALE,
            age = 25
        )

        val result = getStatsOverview(
            GetStatsOverviewUseCase.Params(clientId = clientId, oppositionId = oppositionId)
        )

        assertTrue(result.isSuccess)
        val overview = result.getOrNull()!!

        // Solo la prueba 1 tiene resultados; las demás se omiten del progreso.
        assertEquals(1, overview.progress.size)
        val progress = overview.progress.first()
        assertEquals("fake-physical-test-1", progress.testId)
        assertEquals(220.0, progress.currentValue)
        assertEquals(220.0, progress.bestValue)
        assertEquals(3, progress.totalAttempts)
        assertEquals(ProgressTrend.IMPROVING, progress.trend)
        // El fake no define criterios de aprobado en la prueba física.
        assertNull(progress.passingThreshold)

        val results = overview.resultsByTestId.getValue("fake-physical-test-1")
        assertEquals(listOf(250.5, 235.0, 220.0), results.map { it.value })
    }

    @Test
    fun `groups results for several tests and omits tests without results`() = runBlocking {
        testResultRepository.recordTestResult(
            clientId = clientId,
            physicalTestId = "fake-physical-test-2",
            trainingId = "training-2",
            value = 30.0,
            passed = true,
            notes = null
        )

        val overview = getStatsOverview(
            GetStatsOverviewUseCase.Params(clientId = clientId, oppositionId = oppositionId)
        ).getOrNull()!!

        assertEquals(2, overview.progress.size)
        assertEquals(2, overview.resultsByTestId.size)
        assertEquals(1, overview.resultsByTestId.getValue("fake-physical-test-2").size)
    }

    @Test
    fun `ignores results from tests outside the current opposition`() = runBlocking {
        testResultRepository.recordTestResult(
            clientId = clientId,
            physicalTestId = "test-from-another-opposition",
            trainingId = null,
            value = 99.0,
            passed = true,
            notes = null
        )

        val overview = getStatsOverview(
            GetStatsOverviewUseCase.Params(clientId = clientId, oppositionId = oppositionId)
        ).getOrNull()!!

        assertNull(overview.resultsByTestId["test-from-another-opposition"])
        assertTrue(overview.resultsByTestId.keys.all { it.startsWith("fake-physical-test-") })
    }

    @Test
    fun `continues with null gender when the user cannot be loaded`() = runBlocking {
        userRepository.clear()

        val result = getStatsOverview(
            GetStatsOverviewUseCase.Params(clientId = "unknown-client", oppositionId = oppositionId)
        )

        // No hay resultados para ese cliente, pero el caso de uso no falla.
        assertTrue(result.isSuccess)
        assertTrue(result.getOrNull()!!.progress.isEmpty())
    }

    @Test
    fun `rejects blank identifiers`() = runBlocking {
        assertTrue(getStatsOverview(GetStatsOverviewUseCase.Params("", oppositionId)).isError)
        assertTrue(getStatsOverview(GetStatsOverviewUseCase.Params(clientId, " ")).isError)
    }
}
