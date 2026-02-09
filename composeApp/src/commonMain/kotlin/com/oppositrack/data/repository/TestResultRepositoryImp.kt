package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.*
import com.oppositrack.domain.repository.TestResultRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Implementation of TestResultRepository using Supabase
 * Handles test results recording and progress tracking
 */
class TestResultRepositoryImp : TestResultRepository {

    private val supabase = SupabaseClientProvider.client
    private val postgrest = supabase.postgrest

    // =========================================================================
    // CREATE OPERATIONS
    // =========================================================================

    override suspend fun recordTestResult(
        clientId: String,
        physicalTestId: String,
        trainingId: String?,
        value: Double,
        passed: Boolean,
        notes: String?
    ): Result<TestResult> {
        return try {
            val newResult = TestResultInsert(
                clientId = clientId,
                physicalTestId = physicalTestId,
                trainingId = trainingId,
                value = value,
                passed = passed,
                recordedDate = Clock.System.now().toString(),
                notes = notes
            )

            val resultData = postgrest
                .from("test_results")
                .insert(newResult) {
                    select()
                }
                .decodeSingle<TestResultData>()

            Result.success(resultData.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al registrar resultado")
        }
    }

    // =========================================================================
    // READ OPERATIONS
    // =========================================================================

    override suspend fun getTestResultsForClient(clientId: String): Result<List<TestResult>> {
        return try {
            val resultsData = postgrest
                .from("test_results")
                .select {
                    filter {
                        eq("client_id", clientId)
                    }
                    order(column = "recorded_date", order = Order.DESCENDING)
                }
                .decodeList<TestResultData>()

            val results = resultsData.map { it.toDomain() }
            Result.success(results)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar resultados del cliente")
        }
    }

    override suspend fun getTestResultsForPhysicalTest(
        clientId: String,
        physicalTestId: String
    ): Result<List<TestResult>> {
        return try {
            val resultsData = postgrest
                .from("test_results")
                .select {
                    filter {
                        eq("client_id", clientId)
                        eq("physical_test_id", physicalTestId)
                    }
                    order(column = "recorded_date", order = Order.ASCENDING)
                }
                .decodeList<TestResultData>()

            val results = resultsData.map { it.toDomain() }
            Result.success(results)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar resultados de la prueba")
        }
    }

    override suspend fun getTestResultById(resultId: String): Result<TestResult> {
        return try {
            val resultData = postgrest
                .from("test_results")
                .select {
                    filter {
                        eq("id", resultId)
                    }
                }
                .decodeSingle<TestResultData>()

            Result.success(resultData.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al cargar resultado")
        }
    }

    override suspend fun getTestResultByTrainingId(trainingId: String): Result<TestResult> {
        return try {
            val resultData = postgrest
                .from("test_results")
                .select {
                    filter {
                        eq("training_id", trainingId)
                    }
                }
                .decodeSingle<TestResultData>()

            Result.success(resultData.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al cargar resultado del entrenamiento")
        }
    }

    override suspend fun getTestResultsInRange(
        clientId: String,
        startDate: Instant,
        endDate: Instant
    ): Result<List<TestResult>> {
        return try {
            val resultsData = postgrest
                .from("test_results")
                .select {
                    filter {
                        eq("client_id", clientId)
                        gte("recorded_date", startDate.toString())
                        lte("recorded_date", endDate.toString())
                    }
                    order(column = "recorded_date", order = Order.ASCENDING)
                }
                .decodeList<TestResultData>()

            val results = resultsData.map { it.toDomain() }
            Result.success(results)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar resultados en rango de fechas")
        }
    }

    // =========================================================================
    // UPDATE OPERATIONS
    // =========================================================================

    override suspend fun updateTestResult(
        resultId: String,
        value: Double?,
        notes: String?
    ): Result<TestResult> {
        return try {
            val updates = mutableMapOf<String, Any?>()
            value?.let {
                updates["value"] = it

                // If value changes, recalculate passed status
                val existingResult = postgrest
                    .from("test_results")
                    .select {
                        filter {
                            eq("id", resultId)
                        }
                    }
                    .decodeSingle<TestResultData>()

                val physicalTestData = postgrest
                    .from("physical_tests")
                    .select {
                        filter {
                            eq("id", existingResult.physicalTestId)
                        }
                    }
                    .decodeSingle<PhysicalTestData>()

                updates["passed"] = checkIfPassed(it, physicalTestData)
            }
            notes?.let { updates["notes"] = it }

            val updatedResult = postgrest
                .from("test_results")
                .update(updates) {
                    filter {
                        eq("id", resultId)
                    }
                    select()
                }
                .decodeSingle<TestResultData>()

            Result.success(updatedResult.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar resultado")
        }
    }

    // =========================================================================
    // DELETE OPERATIONS
    // =========================================================================

    override suspend fun deleteTestResult(resultId: String): Result<Unit> {
        return try {
            postgrest
                .from("test_results")
                .delete {
                    filter {
                        eq("id", resultId)
                    }
                }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al eliminar resultado")
        }
    }

    // =========================================================================
    // PROGRESS TRACKING OPERATIONS
    // =========================================================================

    override suspend fun getClientProgressForOpposition(
        clientId: String,
        oppositionTypeId: String
    ): Result<ClientProgress> {
        return try {
            // Get all physical tests for this opposition
            val physicalTests = postgrest
                .from("physical_tests")
                .select {
                    filter {
                        eq("opposition_type_id", oppositionTypeId)
                    }
                }
                .decodeList<PhysicalTestData>()

            if (physicalTests.isEmpty()) {
                return Result.error(
                    IllegalArgumentException("No tests found"),
                    "No se encontraron pruebas para esta oposición"
                )
            }

            // For simplicity, return progress for the first test
            // In a real app, you might want to aggregate all tests
            val firstTest = physicalTests.first()
            return getClientProgressForTest(clientId, firstTest.id)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar progreso de oposición")
        }
    }

    override suspend fun getClientProgressForTest(
        clientId: String,
        physicalTestId: String
    ): Result<ClientProgress> {
        return try {
            println("[TEST-RESULT-DEBUG] Getting progress for client: $clientId, test: $physicalTestId")

            // Get physical test info first
            val physicalTestData = try {
                postgrest
                    .from("physical_tests")
                    .select {
                        filter {
                            eq("id", physicalTestId)
                        }
                    }
                    .decodeSingle<PhysicalTestData>()
            } catch (e: Exception) {
                println("[TEST-RESULT-DEBUG] Error getting physical test: ${e.message}")
                throw e
            }

            println("[TEST-RESULT-DEBUG] Physical test found: ${physicalTestData.name}, opposition: ${physicalTestData.oppositionTypeId}")

            // Get all test results for this client and test
            val resultsData = try {
                postgrest
                    .from("test_results")
                    .select {
                        filter {
                            eq("client_id", clientId)
                            eq("physical_test_id", physicalTestId)
                        }
                        order(column = "recorded_date", order = Order.ASCENDING)
                    }
                    .decodeList<TestResultData>()
            } catch (e: Exception) {
                println("[TEST-RESULT-DEBUG] Error querying test_results: ${e.message}")
                throw e
            }

            println("[TEST-RESULT-DEBUG] Found ${resultsData.size} test results")

            val testResults = resultsData.map { it.toDomain() }

            // If no results, return empty progress instead of error
            val statistics = if (testResults.isEmpty()) {
                ProgressStatistics(
                    totalTests = 0,
                    passedTests = 0,
                    failedTests = 0,
                    averageValue = 0.0,
                    bestValue = 0.0,
                    worstValue = 0.0,
                    trend = ProgressTrend.INSUFFICIENT_DATA,
                    lastUpdated = Clock.System.now()
                )
            } else {
                calculateStatistics(testResults)
            }

            val progress = ClientProgress(
                clientId = clientId,
                physicalTestId = physicalTestId,
                oppositionTypeId = physicalTestData.oppositionTypeId,
                testResults = testResults,
                statistics = statistics
            )

            println("[TEST-RESULT-DEBUG] Returning progress with ${statistics.totalTests} total tests")

            Result.success(progress)
        } catch (e: Exception) {
            println("[TEST-RESULT-DEBUG] EXCEPTION in getClientProgressForTest: ${e.message}")
            println("[TEST-RESULT-DEBUG] Exception type: ${e::class.simpleName}")
            Result.error(e, "Error al calcular progreso")
        }
    }

    // =========================================================================
    // HELPER FUNCTIONS
    // =========================================================================

    /**
     * Check if a test result passes based on criteria
     * TODO: Implement proper gender-based criteria checking
     */
    private fun checkIfPassed(value: Double, physicalTest: PhysicalTestData): Boolean {
        // Simplified logic - in reality you'd parse passing_criteria JSON
        // and check against gender-specific thresholds
        return value > 0 // Placeholder
    }

    /**
     * Calculate progress statistics from test results
     */
    private fun calculateStatistics(testResults: List<TestResult>): ProgressStatistics {
        val totalTests = testResults.size
        val passedTests = testResults.count { it.passed }
        val failedTests = totalTests - passedTests

        val values = testResults.map { it.value }
        val averageValue = values.average()
        val bestValue = values.minOrNull() ?: 0.0
        val worstValue = values.maxOrNull() ?: 0.0

        // Calculate trend
        val trend = if (testResults.size < 3) {
            ProgressTrend.INSUFFICIENT_DATA
        } else {
            val recentResults = testResults.takeLast(3)
            val olderResults = testResults.dropLast(3).takeLast(3)

            if (olderResults.isEmpty()) {
                ProgressTrend.INSUFFICIENT_DATA
            } else {
                val recentAvg = recentResults.map { it.value }.average()
                val olderAvg = olderResults.map { it.value }.average()

                when {
                    recentAvg < olderAvg * 0.95 -> ProgressTrend.IMPROVING // Lower is better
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

    // =========================================================================
    // PRIVATE DATA CLASSES (Supabase DTOs)
    // =========================================================================

    @Serializable
    private data class TestResultData(
        @SerialName("id") val id: String,
        @SerialName("client_id") val clientId: String,
        @SerialName("physical_test_id") val physicalTestId: String,
        @SerialName("training_id") val trainingId: String? = null,
        @SerialName("value") val value: Double,
        @SerialName("passed") val passed: Boolean,
        @SerialName("recorded_date") val recordedDate: String,
        @SerialName("notes") val notes: String? = null,
        @SerialName("created_at") val createdAt: String
    ) {
        fun toDomain(): TestResult {
            return TestResult(
                id = id,
                clientId = clientId,
                physicalTestId = physicalTestId,
                trainingId = trainingId,
                value = value,
                passed = passed,
                recordedDate = Instant.parse(recordedDate),
                notes = notes,
                createdAt = Instant.parse(createdAt)
            )
        }
    }

    @Serializable
    private data class TestResultInsert(
        @SerialName("client_id") val clientId: String,
        @SerialName("physical_test_id") val physicalTestId: String,
        @SerialName("training_id") val trainingId: String?,
        @SerialName("value") val value: Double,
        @SerialName("passed") val passed: Boolean,
        @SerialName("recorded_date") val recordedDate: String,
        @SerialName("notes") val notes: String?
    )

    @Serializable
    private data class PhysicalTestData(
        @SerialName("id") val id: String,
        @SerialName("opposition_type_id") val oppositionTypeId: String,
        @SerialName("name") val name: String,
        @SerialName("test_type") val testType: String,
        @SerialName("unit") val unit: String,
        @SerialName("passing_criteria") val passingCriteria: String? = null
    )
}
