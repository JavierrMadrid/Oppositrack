package com.oppositrack.data.repository

import com.oppositrack.core.data.AppCacheManager
import com.oppositrack.core.data.CacheKeys
import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.AgeSpecificCriteria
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
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Production implementation of OppositionRepository using Supabase + AppCacheManager.
 *
 * Cache strategy:
 *  - Cache-first: serve from L1/L2 if data is younger than TTL_24H.
 *  - Network: fetch from Supabase on cache miss / expiry.
 *  - Offline-first: on network error, fall back to stale (expired) cache.
 *
 * All per-opposition lookups (getOppositionById, getPhysicalTestsForOpposition,
 * searchOppositions, getOppositionsByCategory, getPhysicalTestsByIds) try to
 * serve from the cached full list first, avoiding redundant round-trips.
 */
class OppositionRepositoryImp(
    private val cache: AppCacheManager
) : OppositionRepository {

    private val supabase = SupabaseClientProvider.client
    private val postgrest = supabase.postgrest

    private val oppositionsSerializer = ListSerializer(Opposition.serializer())

    override suspend fun getAllOppositions(): Result<List<Opposition>> {
        // Cache-first
        cache.get(CacheKeys.ALL_OPPOSITIONS, oppositionsSerializer, CacheKeys.TTL_24H)
            ?.let { return Result.success(it) }

        // Cache miss — fetch from network
        return try {
            val oppositionsData = postgrest
                .from("opposition_types")
                .select {
                    filter { eq("active", true) }
                    order(column = "name", order = Order.ASCENDING)
                }
                .decodeList<OppositionTypeData>()

            val oppositions = oppositionsData.map { it.toDomain() }
            val oppositionsWithTests = batchLoadPhysicalTests(oppositions)

            cache.put(CacheKeys.ALL_OPPOSITIONS, oppositionsWithTests, oppositionsSerializer)
            Result.success(oppositionsWithTests)
        } catch (e: Exception) {
            // Offline-first fallback: serve stale data if available
            val stale = cache.getStale(CacheKeys.ALL_OPPOSITIONS, oppositionsSerializer)
            if (stale != null) Result.success(stale)
            else Result.error(e, "Error al cargar oposiciones")
        }
    }

    /** Invalidate the oppositions cache (call after admin updates). */
    fun invalidateCache() {
        cache.invalidate(CacheKeys.ALL_OPPOSITIONS)
    }

    override suspend fun getOppositionById(oppositionId: String): Result<Opposition> {
        // Try serving from cached full list first
        cache.get(CacheKeys.ALL_OPPOSITIONS, oppositionsSerializer, CacheKeys.TTL_24H)
            ?.find { it.id == oppositionId }
            ?.let { return Result.success(it) }

        return try {
            val oppositionData = postgrest
                .from("opposition_types")
                .select { filter { eq("id", oppositionId) } }
                .decodeSingle<OppositionTypeData>()

            val opposition = oppositionData.toDomain()
            val results = batchLoadPhysicalTests(listOf(opposition))
            Result.success(results.first())
        } catch (e: Exception) {
            // Offline fallback from stale list
            cache.getStale(CacheKeys.ALL_OPPOSITIONS, oppositionsSerializer)
                ?.find { it.id == oppositionId }
                ?.let { return Result.success(it) }
            Result.error(e, "Error al cargar oposición")
        }
    }

    override suspend fun getOppositionsByCategory(
        category: OppositionCategory
    ): Result<List<Opposition>> {
        // Try serving from cached full list
        cache.get(CacheKeys.ALL_OPPOSITIONS, oppositionsSerializer, CacheKeys.TTL_24H)
            ?.filter { it.category == category }
            ?.let { return Result.success(it) }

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
            val oppositionsWithTests = batchLoadPhysicalTests(oppositions)
            Result.success(oppositionsWithTests)
        } catch (e: Exception) {
            cache.getStale(CacheKeys.ALL_OPPOSITIONS, oppositionsSerializer)
                ?.filter { it.category == category }
                ?.let { return Result.success(it) }
            Result.error(e, "Error al filtrar oposiciones por categoría")
        }
    }

    override suspend fun getPhysicalTestsForOpposition(
        oppositionId: String
    ): Result<List<PhysicalTest>> {
        // Try serving from cached full list
        cache.get(CacheKeys.ALL_OPPOSITIONS, oppositionsSerializer, CacheKeys.TTL_24H)
            ?.find { it.id == oppositionId }
            ?.let { return Result.success(it.physicalTests) }

        return try {
            val testsData = postgrest
                .from("physical_tests")
                .select {
                    filter { eq("opposition_type_id", oppositionId) }
                    order(column = "order_index", order = Order.ASCENDING)
                }
                .decodeList<PhysicalTestData>()

            Result.success(testsData.map { it.toDomain() })
        } catch (e: Exception) {
            cache.getStale(CacheKeys.ALL_OPPOSITIONS, oppositionsSerializer)
                ?.find { it.id == oppositionId }
                ?.let { return Result.success(it.physicalTests) }
            Result.error(e, "Error al cargar pruebas físicas")
        }
    }

    override suspend fun getPhysicalTestById(testId: String): Result<PhysicalTest> {
        // Try serving from cached full list
        cache.get(CacheKeys.ALL_OPPOSITIONS, oppositionsSerializer, CacheKeys.TTL_24H)
            ?.flatMap { it.physicalTests }
            ?.find { it.id == testId }
            ?.let { return Result.success(it) }

        return try {
            val testData = postgrest
                .from("physical_tests")
                .select { filter { eq("id", testId) } }
                .decodeSingle<PhysicalTestData>()

            Result.success(testData.toDomain())
        } catch (e: Exception) {
            cache.getStale(CacheKeys.ALL_OPPOSITIONS, oppositionsSerializer)
                ?.flatMap { it.physicalTests }
                ?.find { it.id == testId }
                ?.let { return Result.success(it) }
            Result.error(e, "Error al cargar prueba física")
        }
    }

    override suspend fun searchOppositions(query: String): Result<List<Opposition>> {
        if (query.isBlank()) return getAllOppositions()

        // Try serving from cached full list (client-side filter)
        cache.get(CacheKeys.ALL_OPPOSITIONS, oppositionsSerializer, CacheKeys.TTL_24H)
            ?.filter { it.name.contains(query, ignoreCase = true) }
            ?.let { return Result.success(it) }

        return try {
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
            val oppositionsWithTests = batchLoadPhysicalTests(oppositions)
            Result.success(oppositionsWithTests)
        } catch (e: Exception) {
            cache.getStale(CacheKeys.ALL_OPPOSITIONS, oppositionsSerializer)
                ?.filter { it.name.contains(query, ignoreCase = true) }
                ?.let { return Result.success(it) }
            Result.error(e, "Error al buscar oposiciones")
        }
    }

    override suspend fun getPhysicalTestsByIds(ids: List<String>): Result<Map<String, PhysicalTest>> {
        if (ids.isEmpty()) return Result.success(emptyMap())

        // Try serving from cached full list
        val cached = cache.get(CacheKeys.ALL_OPPOSITIONS, oppositionsSerializer, CacheKeys.TTL_24H)
        if (cached != null) {
            val allTests = cached.flatMap { it.physicalTests }.associateBy { it.id }
            val found = allTests.filterKeys { it in ids }
            if (found.keys.containsAll(ids)) return Result.success(found)
        }

        return try {
            val tests = postgrest
                .from("physical_tests")
                .select { filter { isIn("id", ids) } }
                .decodeList<PhysicalTestData>()
                .map { it.toDomain() }
                .associateBy { it.id }
            Result.success(tests)
        } catch (e: Exception) {
            // Offline fallback
            val stale = cache.getStale(CacheKeys.ALL_OPPOSITIONS, oppositionsSerializer)
            if (stale != null) {
                val allTests = stale.flatMap { it.physicalTests }.associateBy { it.id }
                return Result.success(allTests.filterKeys { it in ids })
            }
            Result.error(e, "Error al cargar pruebas físicas")
        }
    }

    /**
     * Batch-fetches physical tests for a list of oppositions in a single DB query.
     */
    private suspend fun batchLoadPhysicalTests(oppositions: List<Opposition>): List<Opposition> {
        if (oppositions.isEmpty()) return oppositions
        val ids = oppositions.map { it.id }
        return try {
            val allTests = postgrest
                .from("physical_tests")
                .select {
                    filter { isIn("opposition_type_id", ids) }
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

    @Serializable
    private data class OppositionTypeData(
        @SerialName("id") val id: String,
        @SerialName("name") val name: String,
        @SerialName("description") val description: String? = null,
        @SerialName("category") val category: String,
        @SerialName("image_url") val imageUrl: String? = null,
        @SerialName("requirements") val requirements: String? = null,
        @SerialName("active") val active: Boolean = true
    ) {
        fun toDomain(): Opposition = Opposition(
            id = id,
            name = name,
            description = description,
            category = OppositionCategory.valueOf(category),
            imageUrl = imageUrl,
            requirements = requirements,
            active = active,
            physicalTests = emptyList()
        )
    }

    @Serializable
    private data class PhysicalTestData(
        @SerialName("id") val id: String,
        @SerialName("opposition_type_id") val oppositionTypeId: String,
        @SerialName("name") val name: String,
        @SerialName("description") val description: String? = null,
        @SerialName("measurement_unit") val measurementUnit: String,
        @SerialName("passing_criteria") val passingCriteria: JsonObject,
        @SerialName("order_index") val orderIndex: Int = 0,
        @SerialName("is_eliminatory") val isEliminatory: Boolean = false
    ) {
        fun toDomain(): PhysicalTest {
            val (defaultMale, ageMale) = parseGenderCriteria(passingCriteria["male"]?.jsonObject)
            val (defaultFemale, ageFemale) = parseGenderCriteria(passingCriteria["female"]?.jsonObject)

            return PhysicalTest(
                id = id,
                oppositionTypeId = oppositionTypeId,
                name = name,
                description = description,
                measurementUnit = TestUnit.valueOf(measurementUnit),
                passingCriteriaMale = defaultMale,
                passingCriteriaFemale = defaultFemale,
                ageCriteriaMale = ageMale,
                ageCriteriaFemale = ageFemale,
                orderIndex = orderIndex,
                isEliminatory = isEliminatory
            )
        }

        private fun parseGenderCriteria(
            genderJson: JsonObject?
        ): Pair<PassingCriteria?, List<AgeSpecificCriteria>> {
            if (genderJson == null) return null to emptyList()
            return try {
                val defaultCriteria = PassingCriteria(
                    minValue = genderJson["min"]?.jsonPrimitive?.doubleOrNull,
                    maxValue = genderJson["max"]?.jsonPrimitive?.doubleOrNull,
                    targetValue = genderJson["target"]?.jsonPrimitive?.doubleOrNull
                )
                val ageRanges = genderJson["ageRanges"]?.jsonArray
                    ?.mapNotNull { element ->
                        runCatching {
                            val obj = element.jsonObject
                            val from = obj["from"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                            AgeSpecificCriteria(
                                fromAge = from,
                                toAge = obj["to"]?.jsonPrimitive?.intOrNull,
                                criteria = PassingCriteria(
                                    minValue = obj["min"]?.jsonPrimitive?.doubleOrNull,
                                    maxValue = obj["max"]?.jsonPrimitive?.doubleOrNull,
                                    targetValue = obj["target"]?.jsonPrimitive?.doubleOrNull
                                )
                            )
                        }.getOrNull()
                    } ?: emptyList()
                defaultCriteria to ageRanges
            } catch (_: Exception) {
                null to emptyList()
            }
        }
    }
}
