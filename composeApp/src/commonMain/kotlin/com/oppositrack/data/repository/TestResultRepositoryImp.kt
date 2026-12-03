package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.*
import com.oppositrack.domain.repository.TestResultRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.doubleOrNull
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
            val updates = buildJsonObject {
                value?.let {
                    put("value", it)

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

                    put("passed", checkIfPassed(it, physicalTestData, existingResult.clientId))
                }
                notes?.let { put("notes", it) }
            }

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
            // Get physical test info first
            val physicalTestData = postgrest
                .from("physical_tests")
                .select {
                    filter {
                        eq("id", physicalTestId)
                    }
                }
                .decodeSingle<PhysicalTestData>()

            // Get all test results for this client and test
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

            val testResults = resultsData.map { it.toDomain() }

            // Parse measurement unit
            val measurementUnit = try {
                TestUnit.valueOf(physicalTestData.measurementUnit)
            } catch (e: Exception) {
                TestUnit.REPETITIONS // Default fallback
            }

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
                calculateStatistics(testResults, measurementUnit)
            }

            val progress = ClientProgress(
                clientId = clientId,
                physicalTestId = physicalTestId,
                oppositionTypeId = physicalTestData.oppositionTypeId,
                testResults = testResults,
                statistics = statistics
            )

            Result.success(progress)
        } catch (e: Exception) {
            Result.error(e, "Error al calcular progreso")
        }
    }

    // =========================================================================
    // HELPER FUNCTIONS
    // =========================================================================

    /**
     * Check if a test result passes based on criteria
     * Properly checks gender-based criteria
     */
    private suspend fun checkIfPassed(
        value: Double,
        physicalTest: PhysicalTestData,
        userId: String
    ): Boolean {
        try {
            // Get user's gender
            val userData = postgrest
                .from("users")
                .select {
                    filter {
                        eq("id", userId)
                    }
                }
                .decodeSingle<UserGenderData>()

            // Parse passing criteria
            val criteriaMap = parsePassingCriteriaSimple(physicalTest.passingCriteria)

            // Select criteria based on gender
            val criteria = when (userData.gender?.lowercase()) {
                "male" -> criteriaMap["male"]
                "female" -> criteriaMap["female"]
                else -> criteriaMap["male"] // Default to male if gender not specified
            } ?: return value > 0 // Fallback if no criteria

            // Check based on measurement unit
            val measurementUnit = TestUnit.valueOf(physicalTest.measurementUnit.uppercase())
            return when (measurementUnit) {
                TestUnit.TIME -> {
                    // For time-based tests, lower is better (must be under maxValue)
                    criteria.maxValue?.let { value <= it } ?: true
                }
                else -> {
                    // For reps, distance, points, cm - higher is better (must exceed minValue)
                    criteria.minValue?.let { value >= it } ?: true
                }
            }
        } catch (e: Exception) {
            // If anything fails, use simple heuristic
            return value > 0
        }
    }

    /**
     * Parse passing criteria JSON to map of male/female criteria
     */
    private fun parsePassingCriteriaSimple(json: JsonObject): Map<String, PassingCriteria> {
        val result = mutableMapOf<String, PassingCriteria>()

        try {
            // Parse male criteria
            json["male"]?.jsonObject?.let { maleJson ->
                result["male"] = PassingCriteria(
                    minValue = maleJson["min"]?.jsonPrimitive?.doubleOrNull,
                    maxValue = maleJson["max"]?.jsonPrimitive?.doubleOrNull,
                    targetValue = maleJson["target"]?.jsonPrimitive?.doubleOrNull
                )
            }

            // Parse female criteria
            json["female"]?.jsonObject?.let { femaleJson ->
                result["female"] = PassingCriteria(
                    minValue = femaleJson["min"]?.jsonPrimitive?.doubleOrNull,
                    maxValue = femaleJson["max"]?.jsonPrimitive?.doubleOrNull,
                    targetValue = femaleJson["target"]?.jsonPrimitive?.doubleOrNull
                )
            }
        } catch (_: Exception) {
            // Return empty map on parse failure
        }

        return result
    }

    /**
     * Determine if a test is "lower is better" (time-based) or "higher is better" (reps/distance)
     * Based on the measurement unit from the database
     */
    private fun isLowerBetter(measurementUnit: TestUnit): Boolean {
        return when (measurementUnit) {
            TestUnit.TIME -> true              // Lower time is better
            TestUnit.REPETITIONS -> false      // More reps is better
            TestUnit.DISTANCE -> false         // More distance is better (salto, lanzamiento)
            TestUnit.CENTIMETERS -> false      // More centimeters is better (salto, flexibilidad)
            TestUnit.POINTS -> false           // More points is better
        }
    }

    /**
     * Calculate progress statistics from test results with improved trend algorithm
     */
    private fun calculateStatistics(testResults: List<TestResult>, measurementUnit: TestUnit): ProgressStatistics {
        val totalTests = testResults.size
        val passedTests = testResults.count { it.passed }
        val failedTests = totalTests - passedTests

        val values = testResults.map { it.value }
        val averageValue = values.average()

        val lowerIsBetter = isLowerBetter(measurementUnit)

        val bestValue = if (lowerIsBetter) {
            values.minOrNull() ?: 0.0
        } else {
            values.maxOrNull() ?: 0.0
        }

        val worstValue = if (lowerIsBetter) {
            values.maxOrNull() ?: 0.0
        } else {
            values.minOrNull() ?: 0.0
        }

        // Calculate trend using linear regression for more accurate trend detection
        val trend = if (testResults.size < 3) {
            ProgressTrend.INSUFFICIENT_DATA
        } else {
            calculateTrendWithRegression(values, lowerIsBetter)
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

    /**
     * Calculate trend using linear regression for more accurate trend detection
     * Returns IMPROVING/STABLE/DECLINING based on the slope of the trend line
     */
    private fun calculateTrendWithRegression(values: List<Double>, lowerIsBetter: Boolean): ProgressTrend {
        val n = values.size

        // Calculate linear regression: y = mx + b
        // where x is the index (0, 1, 2, ...) and y is the value
        val xValues = List(n) { it.toDouble() }
        val yValues = values

        val xMean = xValues.average()
        val yMean = yValues.average()

        var numerator = 0.0
        var denominator = 0.0

        for (i in 0 until n) {
            numerator += (xValues[i] - xMean) * (yValues[i] - yMean)
            denominator += (xValues[i] - xMean) * (xValues[i] - xMean)
        }

        val slope = if (denominator != 0.0) numerator / denominator else 0.0

        // Calculate the percentage change per result
        val percentageChangePerResult = if (yMean != 0.0) {
            (slope / yMean) * 100
        } else {
            0.0
        }

        // Threshold: 2% change per result is considered significant
        val threshold = 2.0

        return when {
            lowerIsBetter -> {
                // For time-based tests, negative slope is improvement
                when {
                    percentageChangePerResult < -threshold -> ProgressTrend.IMPROVING
                    percentageChangePerResult > threshold -> ProgressTrend.DECLINING
                    else -> ProgressTrend.STABLE
                }
            }
            else -> {
                // For reps/distance tests, positive slope is improvement
                when {
                    percentageChangePerResult > threshold -> ProgressTrend.IMPROVING
                    percentageChangePerResult < -threshold -> ProgressTrend.DECLINING
                    else -> ProgressTrend.STABLE
                }
            }
        }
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
        @SerialName("measurement_unit") val measurementUnit: String,
        @SerialName("passing_criteria") val passingCriteria: JsonObject
    )

    @Serializable
    private data class UserGenderData(
        @SerialName("id") val id: String,
        @SerialName("gender") val gender: String?
    )
}
