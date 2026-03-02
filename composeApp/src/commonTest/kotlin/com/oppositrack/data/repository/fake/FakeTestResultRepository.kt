package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.*
import com.oppositrack.domain.repository.TestResultRepository
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Fake implementation of TestResultRepository for testing.
 * No database connection required — all data stored in memory.
 */
class FakeTestResultRepository : TestResultRepository {

    // In-memory storage
    private val testResults = mutableListOf<TestResult>()
    val physicalTests = mutableMapOf<String, PhysicalTest>()

    // Auto-increment ID generator
    private var nextId = 1

    init {
        setupSampleData()
    }

    // =========================================================================
    // CREATE
    // =========================================================================

    override suspend fun recordTestResult(
        clientId: String,
        physicalTestId: String,
        trainingId: String?,
        value: Double,
        passed: Boolean,
        notes: String?
    ): Result<TestResult> {
        val newResult = TestResult(
            id = generateId(),
            clientId = clientId,
            physicalTestId = physicalTestId,
            trainingId = trainingId,
            value = value,
            passed = passed,
            recordedDate = Clock.System.now(),
            notes = notes,
            createdAt = Clock.System.now()
        )
        testResults.add(newResult)
        return Result.success(newResult)
    }

    // =========================================================================
    // READ
    // =========================================================================

    override suspend fun getTestResultsForClient(clientId: String): Result<List<TestResult>> {
        val results = testResults
            .filter { it.clientId == clientId }
            .sortedByDescending { it.recordedDate }
        return Result.success(results)
    }

    override suspend fun getTestResultsForPhysicalTest(
        clientId: String,
        physicalTestId: String
    ): Result<List<TestResult>> {
        val results = testResults
            .filter { it.clientId == clientId && it.physicalTestId == physicalTestId }
            .sortedBy { it.recordedDate }
        return Result.success(results)
    }

    override suspend fun getTestResultById(resultId: String): Result<TestResult> {
        val result = testResults.find { it.id == resultId }
        return if (result != null) {
            Result.success(result)
        } else {
            Result.error(Exception("Not found"), "Resultado no encontrado")
        }
    }

    override suspend fun getTestResultByTrainingId(trainingId: String): Result<TestResult> {
        val result = testResults.find { it.trainingId == trainingId }
        return if (result != null) {
            Result.success(result)
        } else {
            Result.error(Exception("Not found"), "Resultado no encontrado para ese entrenamiento")
        }
    }

    override suspend fun getTestResultsInRange(
        clientId: String,
        startDate: Instant,
        endDate: Instant
    ): Result<List<TestResult>> {
        val results = testResults
            .filter {
                it.clientId == clientId &&
                    it.recordedDate >= startDate &&
                    it.recordedDate <= endDate
            }
            .sortedBy { it.recordedDate }
        return Result.success(results)
    }

    // =========================================================================
    // UPDATE
    // =========================================================================

    override suspend fun updateTestResult(
        resultId: String,
        value: Double?,
        notes: String?
    ): Result<TestResult> {
        val index = testResults.indexOfFirst { it.id == resultId }
        if (index == -1) {
            return Result.error(Exception("Not found"), "Resultado no encontrado")
        }
        val existing = testResults[index]
        val updated = existing.copy(
            value = value ?: existing.value,
            notes = notes ?: existing.notes,
            passed = (value ?: existing.value) < 240.0
        )
        testResults[index] = updated
        return Result.success(updated)
    }

    // =========================================================================
    // DELETE
    // =========================================================================

    override suspend fun deleteTestResult(resultId: String): Result<Unit> {
        val removed = testResults.removeAll { it.id == resultId }
        return if (removed) {
            Result.success(Unit)
        } else {
            Result.error(Exception("Not found"), "Resultado no encontrado")
        }
    }

    // =========================================================================
    // PROGRESS
    // =========================================================================

    override suspend fun getClientProgressForOpposition(
        clientId: String,
        oppositionTypeId: String
    ): Result<ClientProgress> {
        val firstTest = physicalTests.values.firstOrNull()
            ?: return Result.error(Exception("No tests"), "No hay pruebas disponibles")
        return getClientProgressForTest(clientId, firstTest.id)
    }

    override suspend fun getClientProgressForTest(
        clientId: String,
        physicalTestId: String
    ): Result<ClientProgress> {
        val results = testResults
            .filter { it.clientId == clientId && it.physicalTestId == physicalTestId }
            .sortedBy { it.recordedDate }

        if (results.isEmpty()) {
            return Result.error(
                IllegalStateException("No results"),
                "No hay resultados registrados"
            )
        }

        val statistics = calculateStatistics(results)
        val progress = ClientProgress(
            clientId = clientId,
            physicalTestId = physicalTestId,
            oppositionTypeId = "fake-opposition-id",
            testResults = results,
            statistics = statistics
        )
        return Result.success(progress)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun calculateStatistics(results: List<TestResult>): ProgressStatistics {
        val totalTests = results.size
        val passedTests = results.count { it.passed }
        val failedTests = totalTests - passedTests

        val values = results.map { it.value }
        val averageValue = values.average()
        val bestValue = values.minOrNull() ?: 0.0
        val worstValue = values.maxOrNull() ?: 0.0

        val trend = if (results.size < 3) {
            ProgressTrend.INSUFFICIENT_DATA
        } else {
            val recentResults = results.takeLast(3)
            val olderResults = results.dropLast(3).takeLast(3)
            if (olderResults.isEmpty()) {
                ProgressTrend.INSUFFICIENT_DATA
            } else {
                val recentAvg = recentResults.map { it.value }.average()
                val olderAvg = olderResults.map { it.value }.average()
                when {
                    recentAvg < olderAvg * 0.95 -> ProgressTrend.IMPROVING
                    recentAvg > olderAvg * 1.05 -> ProgressTrend.DECLINING
                    else -> ProgressTrend.STABLE
                }
            }
        }

        return ProgressStatistics(
            totalTests = totalTests,
            passedTests = passedTests,
            failedTests = failedTests,
            averageValue = averageValue,
            bestValue = bestValue,
            worstValue = worstValue,
            trend = trend,
            lastUpdated = Clock.System.now()
        )
    }

    private fun generateId(): String = "fake-test-result-${nextId++}"

    // =========================================================================
    // TEST HELPERS
    // =========================================================================

    private fun setupSampleData() {
        val now = Clock.System.now()

        physicalTests["fake-physical-test-1"] = PhysicalTest(
            id = "fake-physical-test-1",
            oppositionTypeId = "fake-opposition-1",
            name = "1000 metros lisos",
            description = "Carrera de 1000m",
            measurementUnit = TestUnit.TIME,
            passingCriteriaMale = PassingCriteria(minValue = null, maxValue = 240.0),
            passingCriteriaFemale = PassingCriteria(minValue = null, maxValue = 270.0),
            orderIndex = 1,
            isEliminatory = true
        )

        // 3 results with improving trend
        testResults.add(
            TestResult(
                id = "fake-result-1",
                clientId = "fake-client-1",
                physicalTestId = "fake-physical-test-1",
                trainingId = null,
                value = 250.5,
                passed = false,
                recordedDate = now - 30.days,
                notes = "Primer intento",
                createdAt = now - 30.days
            )
        )
        testResults.add(
            TestResult(
                id = "fake-result-2",
                clientId = "fake-client-1",
                physicalTestId = "fake-physical-test-1",
                trainingId = "fake-training-2",
                value = 235.0,
                passed = true,
                recordedDate = now - 15.days,
                notes = "Mejoría notable",
                createdAt = now - 15.days
            )
        )
        testResults.add(
            TestResult(
                id = "fake-result-3",
                clientId = "fake-client-1",
                physicalTestId = "fake-physical-test-1",
                trainingId = null,
                value = 220.0,
                passed = true,
                recordedDate = now - 5.days,
                notes = "Excelente progreso",
                createdAt = now - 5.days
            )
        )
    }

    /** Remove all data — useful for complete test isolation. */
    fun clear() {
        testResults.clear()
        physicalTests.clear()
        nextId = 1
    }

    /** Reset to the initial sample data. */
    fun reset() {
        clear()
        setupSampleData()
    }
}
