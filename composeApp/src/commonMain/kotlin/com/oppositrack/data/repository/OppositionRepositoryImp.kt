package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.OppositionCategory
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.PassingCriteria
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.repository.OppositionRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Cache metrics for monitoring performance
 */
data class CacheMetrics(
    var hits: Long = 0,
    var misses: Long = 0
) {
    val hitRate: Double
        get() = if (hits + misses == 0L) 0.0 else hits.toDouble() / (hits + misses)

    fun recordHit() {
        hits++
    }

    fun recordMiss() {
        misses++
    }

    fun reset() {
        hits = 0
        misses = 0
    }
}

/**
 * Implementation of OppositionRepository using Supabase
 *
 * CACHE STRATEGY (MVP):
 * - In-memory cache for oppositions list
 * - TTL: 10 minutes (configurable)
 * - Manual invalidation via invalidateCache()
 * - Includes cache metrics for monitoring
 *
 * TODO (Production):
 * - Migrate to Jetpack DataStore for persistence
 * - Background sync with WorkManager
 * - Offline-first architecture
 */
class OppositionRepositoryImp : OppositionRepository {

    private val supabase = SupabaseClientProvider.client
    private val postgrest = supabase.postgrest

    // In-memory cache for MVP
    private var cachedOppositions: List<Opposition>? = null
    private var lastFetchTime: Instant? = null
    private val cacheValidityDuration = 10.minutes // Configurable

    // Cache metrics
    val cacheMetrics = CacheMetrics()

    override suspend fun getAllOppositions(): Result<List<Opposition>> {
        return try {
            // Check if cache is valid
            val now = Clock.System.now()
            if (cachedOppositions != null && lastFetchTime != null) {
                val cacheAge = now - lastFetchTime!!
                if (cacheAge < cacheValidityDuration) {
                    cacheMetrics.recordHit()
                    return Result.success(cachedOppositions!!)
                }
            }

            // Cache miss - fetch fresh data
            cacheMetrics.recordMiss()

            val oppositionsData = postgrest
                .from("opposition_types")
                .select {
                    filter {
                        eq("active", true)
                    }
                    order(column = "name", order = Order.ASCENDING)
                }
                .decodeList<OppositionTypeData>()

            val oppositions = oppositionsData.map { it.toDomain() }

            // Batch-fetch all physical tests in a single query
            val oppositionsWithTests = batchLoadPhysicalTests(oppositions)

            // Update cache
            cachedOppositions = oppositionsWithTests
            lastFetchTime = now

            Result.success(oppositionsWithTests)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar oposiciones")
        }
    }

    /**
     * Invalidate the oppositions cache
     * Call this when opposition data changes (e.g., after admin updates)
     */
    fun invalidateCache() {
        cachedOppositions = null
        lastFetchTime = null
    }

    override suspend fun getOppositionById(oppositionId: String): Result<Opposition> {
        return try {
            val oppositionData = postgrest
                .from("opposition_types")
                .select {
                    filter {
                        eq("id", oppositionId)
                    }
                }
                .decodeSingle<OppositionTypeData>()

            val opposition = oppositionData.toDomain()
            val results = batchLoadPhysicalTests(listOf(opposition))

            Result.success(results.first())
        } catch (e: Exception) {
            Result.error(e, "Error al cargar oposición")
        }
    }

    override suspend fun getOppositionsByCategory(
        category: OppositionCategory
    ): Result<List<Opposition>> {
        return try {
            val oppositionsData = postgrest
                .from("opposition_types")
                .select {
                    filter {
                        eq("category", category.name)
                        eq("active", true)
                    }
                    order(column = "name", order = Order.ASCENDING)
                }
                .decodeList<OppositionTypeData>()

            val oppositions = oppositionsData.map { it.toDomain() }

            // Batch-fetch all physical tests in a single query
            val oppositionsWithTests = batchLoadPhysicalTests(oppositions)

            Result.success(oppositionsWithTests)
        } catch (e: Exception) {
            Result.error(e, "Error al filtrar oposiciones por categoría")
        }
    }

    override suspend fun getPhysicalTestsForOpposition(
        oppositionId: String
    ): Result<List<PhysicalTest>> {
        return try {
            val testsData = postgrest
                .from("physical_tests")
                .select {
                    filter {
                        eq("opposition_type_id", oppositionId)
                    }
                    order(column = "order_index", order = Order.ASCENDING)
                }
                .decodeList<PhysicalTestData>()

            val tests = testsData.map { it.toDomain() }
            Result.success(tests)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar pruebas físicas")
        }
    }

    override suspend fun getPhysicalTestById(testId: String): Result<PhysicalTest> {
        return try {
            val testData = postgrest
                .from("physical_tests")
                .select {
                    filter {
                        eq("id", testId)
                    }
                }
                .decodeSingle<PhysicalTestData>()

            val test = testData.toDomain()
            Result.success(test)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar prueba física")
        }
    }

    override suspend fun searchOppositions(query: String): Result<List<Opposition>> {
        return try {
            if (query.isBlank()) {
                return getAllOppositions()
            }

            val oppositionsData = postgrest
                .from("opposition_types")
                .select {
                    filter {
                        ilike("name", "%$query%")
                        eq("active", true)
                    }
                    order(column = "name", order = Order.ASCENDING)
                }
                .decodeList<OppositionTypeData>()

            val oppositions = oppositionsData.map { it.toDomain() }

            // Batch-fetch all physical tests in a single query
            val oppositionsWithTests = batchLoadPhysicalTests(oppositions)

            Result.success(oppositionsWithTests)
        } catch (e: Exception) {
            Result.error(e, "Error al buscar oposiciones")
        }
    }

    override suspend fun getPhysicalTestsByIds(ids: List<String>): Result<Map<String, PhysicalTest>> {
        if (ids.isEmpty()) return Result.success(emptyMap())
        return try {
            val tests = postgrest
                .from("physical_tests")
                .select {
                    filter { isIn("id", ids) }
                }
                .decodeList<PhysicalTestData>()
                .map { it.toDomain() }
                .associateBy { it.id }
            Result.success(tests)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar pruebas físicas")
        }
    }

    /**
     * Batch-fetches physical tests for a list of oppositions in a single DB query.
     * Replaces the previous per-opposition loop (N queries → 1 query).
     */
    private suspend fun batchLoadPhysicalTests(oppositions: List<Opposition>): List<Opposition> {
        if (oppositions.isEmpty()) return oppositions
        val ids = oppositions.map { it.id }
        return try {
            val allTests = postgrest
                .from("physical_tests")
                .select {
                    filter {
                        isIn("opposition_type_id", ids)
                    }
                    order(column = "order_index", order = Order.ASCENDING)
                }
                .decodeList<PhysicalTestData>()

            val testsByOppositionId = allTests.groupBy { it.oppositionTypeId }
            oppositions.map { opposition ->
                opposition.copy(
                    physicalTests = testsByOppositionId[opposition.id]
                        ?.map { it.toDomain() } ?: emptyList()
                )
            }
        } catch (_: Exception) {
            oppositions.map { it.copy(physicalTests = emptyList()) }
        }
    }

    /**
     * Internal data class representing opposition_types table in Supabase
     */
    @Serializable
    private data class OppositionTypeData(
        @SerialName("id")
        val id: String,
        @SerialName("name")
        val name: String,
        @SerialName("description")
        val description: String? = null,
        @SerialName("category")
        val category: String,
        @SerialName("image_url")
        val imageUrl: String? = null,
        @SerialName("requirements")
        val requirements: String? = null,
        @SerialName("active")
        val active: Boolean = true
    ) {
        fun toDomain(): Opposition {
            return Opposition(
                id = id,
                name = name,
                description = description,
                category = OppositionCategory.valueOf(category),
                imageUrl = imageUrl,
                requirements = requirements,
                active = active,
                physicalTests = emptyList() // Will be populated separately
            )
        }
    }

    /**
     * Internal data class representing physical_tests table in Supabase
     */
    @Serializable
    private data class PhysicalTestData(
        @SerialName("id")
        val id: String,
        @SerialName("opposition_type_id")
        val oppositionTypeId: String,
        @SerialName("name")
        val name: String,
        @SerialName("description")
        val description: String? = null,
        @SerialName("measurement_unit")
        val measurementUnit: String,
        @SerialName("passing_criteria")
        val passingCriteria: JsonObject,
        @SerialName("order_index")
        val orderIndex: Int = 0,
        @SerialName("is_eliminatory")
        val isEliminatory: Boolean = false
    ) {
        fun toDomain(): PhysicalTest {
            val criteriaMap = parsePassingCriteria(passingCriteria)

            return PhysicalTest(
                id = id,
                oppositionTypeId = oppositionTypeId,
                name = name,
                description = description,
                measurementUnit = TestUnit.valueOf(measurementUnit),
                passingCriteriaMale = criteriaMap["male"],
                passingCriteriaFemale = criteriaMap["female"],
                orderIndex = orderIndex,
                isEliminatory = isEliminatory
            )
        }

        /**
         * Parse passing criteria JSON to PassingCriteria objects
         * Expected JSON structure:
         * {
         *   "male": { "min": 10.0, "max": null, "target": 12.0 },
         *   "female": { "min": 8.0, "max": null, "target": 10.0 }
         * }
         */
        private fun parsePassingCriteria(json: JsonObject): Map<String, PassingCriteria?> {
            val result = mutableMapOf<String, PassingCriteria?>()

            try {
                // Parse male criteria
                val maleJson = json["male"]?.jsonObject
                if (maleJson != null) {
                    result["male"] = PassingCriteria(
                        minValue = maleJson["min"]?.jsonPrimitive?.doubleOrNull,
                        maxValue = maleJson["max"]?.jsonPrimitive?.doubleOrNull,
                        targetValue = maleJson["target"]?.jsonPrimitive?.doubleOrNull
                    )
                } else {
                    result["male"] = null
                }

                // Parse female criteria
                val femaleJson = json["female"]?.jsonObject
                if (femaleJson != null) {
                    result["female"] = PassingCriteria(
                        minValue = femaleJson["min"]?.jsonPrimitive?.doubleOrNull,
                        maxValue = femaleJson["max"]?.jsonPrimitive?.doubleOrNull,
                        targetValue = femaleJson["target"]?.jsonPrimitive?.doubleOrNull
                    )
                } else {
                    result["female"] = null
                }
            } catch (_: Exception) {
                // If parsing fails, return null criteria
                result["male"] = null
                result["female"] = null
            }

            return result
        }
    }
}
