/*
package com.oppositrack.data.repository

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeTestResultRepository
import com.oppositrack.domain.model.ProgressTrend
import kotlinx.coroutines.runBlocking
import kotlin.test.*
import kotlin.time.Clock

*/
/**
 * Tests using FakeTestResultRepository
 *
 * ✅ NO DATABASE CONNECTION REQUIRED
 * ✅ NO SUPABASE QUOTA CONSUMED
 * ✅ FAST EXECUTION
 * ✅ COMPLETELY ISOLATED
 *
 * Run with: ./gradlew test --tests "TestResultRepositoryFakeTest"
 *//*

class TestResultRepositoryFakeTest {

    private lateinit var repository: FakeTestResultRepository

    @BeforeTest
    fun setup() {
        repository = FakeTestResultRepository()
        // Repository comes pre-populated with sample data
    }

    @AfterTest
    fun teardown() {
        repository.clear()
    }

    // =========================================================================
    // READ OPERATIONS TESTS
    // =========================================================================

    @Test
    fun `getTestResultsForClient returns pre-populated results`() = runBlocking {
        val result = repository.getTestResultsForClient("fake-client-1")

        assertTrue(result.isSuccess, "Should fetch results successfully")
        val results = result.data!!
        assertEquals(3, results.size, "Should have 3 pre-populated results")

        println("✅ Found ${results.size} test results")
    }

    @Test
    fun `getTestResultsForClient returns empty for unknown client`() = runBlocking {
        val result = repository.getTestResultsForClient("unknown-client")

        assertTrue(result.isSuccess)
        val results = result.data!!
        assertTrue(results.isEmpty(), "Should return empty list for unknown client")
    }

    @Test
    fun `getTestResultsForPhysicalTest filters correctly`() = runBlocking {
        val result = repository.getTestResultsForPhysicalTest(
            clientId = "fake-client-1",
            physicalTestId = "fake-physical-test-1"
        )

        assertTrue(result.isSuccess)
        val results = result.data!!
        assertEquals(3, results.size)
        assertTrue(
            results.all { it.physicalTestId == "fake-physical-test-1" },
            "All results should be for the specified physical test"
        )
    }

    @Test
    fun `getTestResultById finds existing result`() = runBlocking {
        val result = repository.getTestResultById("fake-result-1")

        assertTrue(result.isSuccess)
        val testResult = result.data!!
        assertEquals("fake-result-1", testResult.id)
        assertEquals(250.5, testResult.value, 0.01)
    }

    @Test
    fun `getTestResultById returns error for non-existent result`() = runBlocking {
        val result = repository.getTestResultById("non-existent-id")

        assertTrue(result.isError, "Should return error for non-existent ID")
    }

    // =========================================================================
    // CREATE OPERATIONS TESTS
    // =========================================================================

    @Test
    fun `recordTestResult creates new result`() = runBlocking {
        val result = repository.recordTestResult(
            clientId = "test-client-2",
            physicalTestId = "fake-physical-test-1",
            trainingId = null,
            value = 225.5,
            notes = "New test result"
        )

        assertTrue(result.isSuccess, "Should create result successfully")
        val testResult = result.data!!
        assertEquals("test-client-2", testResult.clientId)
        assertEquals(225.5, testResult.value, 0.01)
        assertEquals("New test result", testResult.notes)
        assertTrue(testResult.passed, "Should be marked as passed (< 240s)")

        println("✅ Created test result with ID: ${testResult.id}")
    }

    @Test
    fun `recordTestResult marks as failed when over threshold`() = runBlocking {
        val result = repository.recordTestResult(
            clientId = "test-client-3",
            physicalTestId = "fake-physical-test-1",
            trainingId = null,
            value = 250.0, // Over 240s threshold
            notes = null
        )

        assertTrue(result.isSuccess)
        val testResult = result.data!!
        assertFalse(testResult.passed, "Should be marked as failed (>= 240s)")
    }

    // =========================================================================
    // UPDATE OPERATIONS TESTS
    // =========================================================================

    @Test
    fun `updateTestResult modifies existing result`() = runBlocking {
        val updateResult = repository.updateTestResult(
            resultId = "fake-result-1",
            value = 245.0,
            notes = "Updated note"
        )

        assertTrue(updateResult.isSuccess)
        val updated = updateResult.data!!
        assertEquals(245.0, updated.value, 0.01)
        assertEquals("Updated note", updated.notes)
    }

    @Test
    fun `updateTestResult returns error for non-existent result`() = runBlocking {
        val result = repository.updateTestResult(
            resultId = "non-existent",
            value = 100.0,
            notes = null
        )

        assertTrue(result.isError)
    }

    // =========================================================================
    // DELETE OPERATIONS TESTS
    // =========================================================================

    @Test
    fun `deleteTestResult removes result`() = runBlocking {
        // Verify it exists first
        val beforeDelete = repository.getTestResultById("fake-result-1")
        assertTrue(beforeDelete.isSuccess)

        // Delete it
        val deleteResult = repository.deleteTestResult("fake-result-1")
        assertTrue(deleteResult.isSuccess)

        // Verify it's gone
        val afterDelete = repository.getTestResultById("fake-result-1")
        assertTrue(afterDelete.isError, "Result should no longer exist")
    }

    @Test
    fun `deleteTestResult returns error for non-existent result`() = runBlocking {
        val result = repository.deleteTestResult("non-existent")
        assertTrue(result.isError)
    }

    // =========================================================================
    // PROGRESS TRACKING TESTS
    // =========================================================================

    @Test
    fun `getClientProgressForTest calculates statistics correctly`() = runBlocking {
        val progressResult = repository.getClientProgressForTest(
            clientId = "fake-client-1",
            physicalTestId = "fake-physical-test-1"
        )

        assertTrue(progressResult.isSuccess, "Progress calculation should succeed")
        val progress = progressResult.data!!

        // Verify test results
        assertEquals(3, progress.testResults.size, "Should have 3 results")

        // Verify statistics
        val stats = progress.statistics
        assertEquals(3, stats.totalTests)
        assertEquals(2, stats.passedTests, "2 out of 3 should have passed")
        assertEquals(1, stats.failedTests)

        // Verify values (lower is better)
        assertEquals(220.0, stats.bestValue, 0.01, "Best should be 220.0")
        assertEquals(250.5, stats.worstValue, 0.01, "Worst should be 250.5")

        // Verify average
        val expectedAvg = (250.5 + 235.0 + 220.0) / 3
        assertEquals(expectedAvg, stats.averageValue, 0.01)

        // Verify trend (values decreasing = improving)
        assertEquals(ProgressTrend.IMPROVING, stats.trend)

        // Verify pass rate
        val expectedPassRate = (2.0 / 3.0) * 100
        assertEquals(expectedPassRate, stats.passRate, 0.01)

        println("✅ Progress: ${stats.totalTests} tests, " +
                "avg=${stats.averageValue}, " +
                "trend=${stats.trend}, " +
                "pass rate=${stats.passRate}%")
    }

    @Test
    fun `getClientProgressForTest returns error when no results`() = runBlocking {
        val result = repository.getClientProgressForTest(
            clientId = "client-with-no-results",
            physicalTestId = "fake-physical-test-1"
        )

        assertTrue(result.isError, "Should return error when no results exist")
    }

    // =========================================================================
    // DATE RANGE TESTS
    // =========================================================================

    @Test
    fun `getTestResultsInRange filters by date correctly`() = runBlocking {
        val now = Clock.System.now()
        val twentyDaysAgo = now.minus(kotlinx.datetime.DateTimeUnit.DAY, 20)
        val tenDaysAgo = now.minus(kotlinx.datetime.DateTimeUnit.DAY, 10)

        val result = repository.getTestResultsInRange(
            clientId = "fake-client-1",
            startDate = twentyDaysAgo,
            endDate = tenDaysAgo
        )

        assertTrue(result.isSuccess)
        val results = result.data!!

        // Should only include the result from 15 days ago (within range)
        assertEquals(1, results.size, "Should have 1 result in this date range")
        assertEquals(235.0, results[0].value, 0.01)
    }

    // =========================================================================
    // EDGE CASES AND VALIDATION
    // =========================================================================

    @Test
    fun `progress trend is INSUFFICIENT_DATA with less than 3 results`() = runBlocking {
        // Create new client with only 1 result
        repository.recordTestResult(
            clientId = "new-client",
            physicalTestId = "fake-physical-test-1",
            trainingId = null,
            value = 200.0,
            notes = null
        )

        val progressResult = repository.getClientProgressForTest(
            clientId = "new-client",
            physicalTestId = "fake-physical-test-1"
        )

        assertTrue(progressResult.isSuccess)
        val progress = progressResult.data!!
        assertEquals(
            ProgressTrend.INSUFFICIENT_DATA,
            progress.statistics.trend,
            "Trend should be INSUFFICIENT_DATA with less than 3 results"
        )
    }

    @Test
    fun `multiple operations work correctly in sequence`() = runBlocking {
        // Create
        val createResult = repository.recordTestResult(
            clientId = "sequence-test-client",
            physicalTestId = "fake-physical-test-1",
            trainingId = null,
            value = 230.0,
            notes = "Initial"
        )
        assertTrue(createResult.isSuccess)
        val resultId = createResult.data!!.id

        // Read
        val getResult = repository.getTestResultById(resultId)
        assertTrue(getResult.isSuccess)

        // Update
        val updateResult = repository.updateTestResult(resultId, 225.0, "Updated")
        assertTrue(updateResult.isSuccess)
        assertEquals(225.0, updateResult.data!!.value, 0.01)

        // Delete
        val deleteResult = repository.deleteTestResult(resultId)
        assertTrue(deleteResult.isSuccess)

        // Verify deletion
        val getAfterDelete = repository.getTestResultById(resultId)
        assertTrue(getAfterDelete.isError)

        println("✅ CRUD sequence completed successfully")
    }

    // =========================================================================
    // REPOSITORY STATE MANAGEMENT
    // =========================================================================

    @Test
    fun `reset restores initial sample data`() = runBlocking {
        // Clear all data
        repository.clear()
        var results = repository.getTestResultsForClient("fake-client-1").data!!
        assertTrue(results.isEmpty(), "Should be empty after clear")

        // Reset to sample data
        repository.reset()
        results = repository.getTestResultsForClient("fake-client-1").data!!
        assertEquals(3, results.size, "Should have 3 results after reset")
    }
}
*/
