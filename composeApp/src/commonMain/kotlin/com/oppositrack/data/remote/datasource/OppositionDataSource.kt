package com.oppositrack.data.remote.datasource

import com.oppositrack.data.remote.dto.OppositionTypeDto
import com.oppositrack.data.remote.dto.PhysicalTestDto
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns

/**
 * Data source for Opposition-related operations with Supabase
 */
class OppositionDataSource(
    private val supabase: SupabaseClient
) {
    private val postgrest = supabase.postgrest

    /**
     * Get all opposition types
     * Only returns active oppositions
     */
    suspend fun getAllOppositions(): List<OppositionTypeDto> {
        return postgrest
            .from("opposition_types")
            .select() {
                filter {
                    eq("active", true)
                }
                order(column = "name", ascending = true)
            }
            .decodeList<OppositionTypeDto>()
    }

    /**
     * Get opposition type by ID
     */
    suspend fun getOppositionById(oppositionId: String): OppositionTypeDto {
        return postgrest
            .from("opposition_types")
            .select() {
                filter {
                    eq("id", oppositionId)
                }
            }
            .decodeSingle<OppositionTypeDto>()
    }

    /**
     * Get oppositions by category
     */
    suspend fun getOppositionsByCategory(category: String): List<OppositionTypeDto> {
        return postgrest
            .from("opposition_types")
            .select() {
                filter {
                    eq("category", category)
                    eq("active", true)
                }
                order(column = "name", ascending = true)
            }
            .decodeList<OppositionTypeDto>()
    }

    /**
     * Search oppositions by name
     */
    suspend fun searchOppositions(query: String): List<OppositionTypeDto> {
        return postgrest
            .from("opposition_types")
            .select() {
                filter {
                    ilike("name", "%$query%")
                    eq("active", true)
                }
                order(column = "name", ascending = true)
            }
            .decodeList<OppositionTypeDto>()
    }

    /**
     * Get all physical tests for an opposition
     */
    suspend fun getPhysicalTestsForOpposition(oppositionId: String): List<PhysicalTestDto> {
        return postgrest
            .from("physical_tests")
            .select() {
                filter {
                    eq("opposition_type_id", oppositionId)
                }
                order(column = "order_index", ascending = true)
            }
            .decodeList<PhysicalTestDto>()
    }

    /**
     * Get physical test by ID
     */
    suspend fun getPhysicalTestById(testId: String): PhysicalTestDto {
        return postgrest
            .from("physical_tests")
            .select() {
                filter {
                    eq("id", testId)
                }
            }
            .decodeSingle<PhysicalTestDto>()
    }

    /**
     * Get all physical tests (useful for admin/debugging)
     */
    suspend fun getAllPhysicalTests(): List<PhysicalTestDto> {
        return postgrest
            .from("physical_tests")
            .select() {
                order(column = "opposition_type_id", ascending = true)
                order(column = "order_index", ascending = true)
            }
            .decodeList<PhysicalTestDto>()
    }
}
