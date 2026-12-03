package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TestGoal
import com.oppositrack.domain.repository.TestGoalRepository
import kotlin.time.Clock

/**
 * In-memory fake for TestGoalRepository (F-02).
 *
 * Enforces the same uniqueness as the database: one goal per
 * (clientId, physicalTestId). Validation lives in the use cases, not here.
 */
class FakeTestGoalRepository : TestGoalRepository {

    private val goals = mutableMapOf<Pair<String, String>, TestGoal>()
    private var nextId = 1

    override suspend fun getTestGoals(clientId: String): Result<List<TestGoal>> {
        val clientGoals = goals.values
            .filter { it.clientId == clientId }
            .sortedBy { it.physicalTestId }
        return Result.success(clientGoals)
    }

    override suspend fun setTestGoal(
        clientId: String,
        physicalTestId: String,
        targetValue: Double
    ): Result<TestGoal> {
        val key = clientId to physicalTestId
        val existing = goals[key]
        val now = Clock.System.now()

        val goal = TestGoal(
            id = existing?.id ?: "fake-goal-${nextId++}",
            clientId = clientId,
            physicalTestId = physicalTestId,
            targetValue = targetValue,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )

        goals[key] = goal
        return Result.success(goal)
    }

    override suspend fun deleteTestGoal(
        clientId: String,
        physicalTestId: String
    ): Result<Unit> {
        goals.remove(clientId to physicalTestId)
        return Result.success(Unit)
    }

    // =========================================================================
    // TEST HELPERS
    // =========================================================================

    fun getAll(): List<TestGoal> = goals.values.toList()

    fun clear() {
        goals.clear()
        nextId = 1
    }
}
