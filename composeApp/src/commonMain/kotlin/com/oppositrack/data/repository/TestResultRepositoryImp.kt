package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.PagedResult
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.*
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.util.ProgressCalculator
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Count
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

    override suspend fun getTestResultsForClientPage(
        clientId: String,
        physicalTestId: String?,
        limit: Int,
        offset: Int
    ): Result<PagedResult<TestResult>> {
        return try {
            val safeLimit = limit.coerceAtLeast(1)
            val safeOffset = offset.coerceAtLeast(0)

            val response = postgrest
                .from("test_results")
                .select {
                    filter {
                        eq("client_id", clientId)
                        if (physicalTestId != null) eq("physical_test_id", physicalTestId)
                    }
                    order(column = "recorded_date", order = Order.DESCENDING)
                    range(safeOffset.toLong(), (safeOffset + safeLimit - 1).toLong())
                    count(Count.EXACT)
                }

            Result.success(
                PagedResult(
                    items = response.decodeList<TestResultData>().map { it.toDomain() },
                    total = response.countOrNull()?.toInt()
                )
            )
        } catch (e: Exception) {
            Result.error(e, "Error al cargar los resultados del cliente")
        }
    }

    override suspend fun getPhysicalTestIdsForClientResults(
        clientId: String
    ): Result<List<String>> {
        return try {
            val rows = postgrest
                .from("test_results")
                .select(columns = Columns.list("physical_test_id")) {
                    filter { eq("client_id", clientId) }
                    // Mantiene el orden de los chips: pruebas con resultados más
                    // recientes primero, como hacía el historial completo.
                    order(column = "recorded_date", order = Order.DESCENDING)
                }
                .decodeList<TestResultPhysicalTestIdData>()

            Result.success(rows.map { it.physicalTestId }.distinct())
        } catch (e: Exception) {
            Result.error(e, "Error al cargar las pruebas con resultados")
        }
    }

    override suspend fun getTestResultsForClients(
        clientIds: List<String>
    ): Result<Map<String, List<TestResult>>> {
        if (clientIds.isEmpty()) return Result.success(emptyMap())
        return try {
            val resultsData = postgrest
                .from("test_results")
                .select {
                    filter {
                        isIn("client_id", clientIds)
                    }
                    order(column = "recorded_date", order = Order.DESCENDING)
                }
                .decodeList<TestResultData>()

            val resultsByClient = resultsData
                .map { it.toDomain() }
                .groupBy { it.clientId }

            Result.success(resultsByClient)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar resultados de los clientes")
        }
    }

    override suspend fun getTestResultsByTrainingIds(
        trainingIds: List<String>
    ): Result<List<TestResult>> {
        if (trainingIds.isEmpty()) return Result.success(emptyList())
        return try {
            val resultsData = postgrest
                .from("test_results")
                .select {
                    filter {
                        isIn("training_id", trainingIds)
                    }
                    order(column = "recorded_date", order = Order.ASCENDING)
                }
                .decodeList<TestResultData>()

            Result.success(resultsData.map { it.toDomain() })
        } catch (e: Exception) {
            Result.error(e, "Error al cargar resultados de los entrenamientos")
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
                ProgressCalculator.calculateStatistics(
                    results = testResults,
                    measurementUnit = measurementUnit,
                    lastUpdated = Clock.System.now()
                )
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

    /** DTO mínimo: solo la prueba asociada a un resultado. */
    @Serializable
    private data class TestResultPhysicalTestIdData(
        @SerialName("physical_test_id") val physicalTestId: String
    )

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
