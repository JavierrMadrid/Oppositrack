package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TestGoal

/**
 * Repository for per-client personal goals on physical tests (F-02).
 */
interface TestGoalRepository {

    /**
     * Get all personal goals of a client.
     */
    suspend fun getTestGoals(clientId: String): Result<List<TestGoal>>

    /**
     * Create or replace the client's goal for a physical test.
     *
     * The (clientId, physicalTestId) pair is unique, so this behaves as an
     * upsert.
     */
    suspend fun setTestGoal(
        clientId: String,
        physicalTestId: String,
        targetValue: Double
    ): Result<TestGoal>

    /**
     * Delete the client's goal for a physical test, if it exists.
     */
    suspend fun deleteTestGoal(clientId: String, physicalTestId: String): Result<Unit>
}
