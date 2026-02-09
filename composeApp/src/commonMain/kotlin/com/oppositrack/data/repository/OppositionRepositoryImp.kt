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
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Implementation of OppositionRepository using Supabase
 */
class OppositionRepositoryImp : OppositionRepository {

    private val supabase = SupabaseClientProvider.client
    private val postgrest = supabase.postgrest

    override suspend fun getAllOppositions(): Result<List<Opposition>> {
        return try {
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

            // Load physical tests for each opposition
            val oppositionsWithTests = oppositions.map { opposition ->
                loadPhysicalTestsForOpposition(opposition)
            }

            Result.success(oppositionsWithTests)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar oposiciones")
        }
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
            val oppositionWithTests = loadPhysicalTestsForOpposition(opposition)

            Result.success(oppositionWithTests)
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

            // Load physical tests for each opposition
            val oppositionsWithTests = oppositions.map { opposition ->
                loadPhysicalTestsForOpposition(opposition)
            }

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

            // Load physical tests for each opposition
            val oppositionsWithTests = oppositions.map { opposition ->
                loadPhysicalTestsForOpposition(opposition)
            }

            Result.success(oppositionsWithTests)
        } catch (e: Exception) {
            Result.error(e, "Error al buscar oposiciones")
        }
    }

    /**
     * Helper function to load physical tests for an opposition
     * Reuses getPhysicalTestsForOpposition to avoid code duplication
     */
    private suspend fun loadPhysicalTestsForOpposition(opposition: Opposition): Opposition {
        return when (val result = getPhysicalTestsForOpposition(opposition.id)) {
            is Result.Success -> opposition.copy(physicalTests = result.data)
            is Result.Error -> opposition.copy(physicalTests = emptyList())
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
            println("[CRITERIA-DEBUG] Parsing criteria for test: $name")
            println("[CRITERIA-DEBUG] Raw JSON: $passingCriteria")

            val criteriaMap = parsePassingCriteria(passingCriteria)

            println("[CRITERIA-DEBUG] Male criteria: ${criteriaMap["male"]}")
            println("[CRITERIA-DEBUG] Female criteria: ${criteriaMap["female"]}")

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
                println("[CRITERIA-DEBUG] Male JSON object: $maleJson")
                if (maleJson != null) {
                    result["male"] = PassingCriteria(
                        minValue = maleJson["min"]?.jsonPrimitive?.double,
                        maxValue = maleJson["max"]?.jsonPrimitive?.double,
                        targetValue = maleJson["target"]?.jsonPrimitive?.double
                    )
                } else {
                    result["male"] = null
                }

                // Parse female criteria
                val femaleJson = json["female"]?.jsonObject
                println("[CRITERIA-DEBUG] Female JSON object: $femaleJson")
                if (femaleJson != null) {
                    result["female"] = PassingCriteria(
                        minValue = femaleJson["min"]?.jsonPrimitive?.double,
                        maxValue = femaleJson["max"]?.jsonPrimitive?.double,
                        targetValue = femaleJson["target"]?.jsonPrimitive?.double
                    )
                } else {
                    result["female"] = null
                }
            } catch (e: Exception) {
                println("[CRITERIA-DEBUG] EXCEPTION in parsePassingCriteria: ${e.message}")
                // If parsing fails, return null criteria
                result["male"] = null
                result["female"] = null
            }

            return result
        }
    }
}
