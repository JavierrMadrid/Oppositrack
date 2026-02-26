package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.OppositionCategory
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.PhysicalTest

/**
 * Repository for opposition types and physical tests
 */
interface OppositionRepository {

    /**
     * Get all available opposition types
     */
    suspend fun getAllOppositions(): Result<List<Opposition>>

    /**
     * Get opposition by ID
     */
    suspend fun getOppositionById(oppositionId: String): Result<Opposition>

    /**
     * Get oppositions by category
     */
    suspend fun getOppositionsByCategory(category: OppositionCategory): Result<List<Opposition>>

    /**
     * Get physical tests for a specific opposition
     */
    suspend fun getPhysicalTestsForOpposition(oppositionId: String): Result<List<PhysicalTest>>

    /**
     * Get physical test by ID
     */
    suspend fun getPhysicalTestById(testId: String): Result<PhysicalTest>

    /**
     * Search oppositions by name
     */
    suspend fun searchOppositions(query: String): Result<List<Opposition>>

    /**
     * Batch-fetch physical tests by their IDs. Returns map of testId → PhysicalTest.
     * Used to resolve test names without N+1 queries.
     */
    suspend fun getPhysicalTestsByIds(ids: List<String>): Result<Map<String, PhysicalTest>>
}
