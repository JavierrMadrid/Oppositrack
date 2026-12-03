package com.oppositrack.data.repository

import com.oppositrack.data.repository.fake.FakeTestGoalRepository
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tests for FakeTestGoalRepository's contract (F-02).
 */
class TestGoalRepositoryFakeTest {

    private lateinit var repository: FakeTestGoalRepository

    @BeforeTest
    fun setup() {
        repository = FakeTestGoalRepository()
    }

    @AfterTest
    fun teardown() {
        repository.clear()
    }

    @Test
    fun `setTestGoal creates a new goal`() = runBlocking {
        val result = repository.setTestGoal(
            clientId = "client-1",
            physicalTestId = "test-1",
            targetValue = 12.5
        )

        assertTrue(result.isSuccess)
        val goal = result.getOrNull()!!
        assertEquals("client-1", goal.clientId)
        assertEquals("test-1", goal.physicalTestId)
        assertEquals(12.5, goal.targetValue)
        assertEquals(1, repository.getAll().size)
    }

    @Test
    fun `setTestGoal updates the existing goal without duplicating`() = runBlocking {
        val created = repository.setTestGoal("client-1", "test-1", 10.0).getOrNull()!!

        val updated = repository.setTestGoal("client-1", "test-1", 15.0).getOrNull()!!

        assertEquals(created.id, updated.id, "The same row must be updated")
        assertEquals(15.0, updated.targetValue)
        assertEquals(1, repository.getAll().size, "There must be no duplicate row")
    }

    @Test
    fun `getTestGoals returns only the client's goals`() = runBlocking {
        repository.setTestGoal("client-1", "test-1", 10.0)
        repository.setTestGoal("client-1", "test-2", 20.0)
        repository.setTestGoal("client-2", "test-1", 30.0)

        val result = repository.getTestGoals("client-1")

        assertTrue(result.isSuccess)
        val goals = result.getOrNull()!!
        assertEquals(2, goals.size)
        assertTrue(goals.all { it.clientId == "client-1" })
    }

    @Test
    fun `getTestGoals returns an empty list for an unknown client`() = runBlocking {
        val result = repository.getTestGoals("unknown-client")

        assertTrue(result.isSuccess)
        assertTrue(result.getOrNull()!!.isEmpty())
    }

    @Test
    fun `deleteTestGoal removes the goal`() = runBlocking {
        repository.setTestGoal("client-1", "test-1", 10.0)

        val result = repository.deleteTestGoal("client-1", "test-1")

        assertTrue(result.isSuccess)
        assertTrue(repository.getTestGoals("client-1").getOrNull()!!.isEmpty())
    }

    @Test
    fun `deleteTestGoal does not remove another client's goal`() = runBlocking {
        repository.setTestGoal("client-1", "test-1", 10.0)
        repository.setTestGoal("client-2", "test-1", 20.0)

        repository.deleteTestGoal("client-1", "test-1")

        val remaining = repository.getTestGoals("client-2").getOrNull()!!
        assertEquals(1, remaining.size)
        assertEquals(20.0, remaining.first().targetValue)
    }
}
