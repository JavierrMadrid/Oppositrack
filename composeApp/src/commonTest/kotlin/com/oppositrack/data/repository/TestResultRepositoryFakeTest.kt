package com.oppositrack.data.repository

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeTestResultRepository
import com.oppositrack.domain.model.ProgressTrend
import kotlinx.coroutines.runBlocking
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/**
 * Tests using FakeTestResultRepository.
 *
 * ✅ NO DATABASE CONNECTION REQUIRED
 * ✅ NO SUPABASE QUOTA CONSUMED
 * ✅ FAST EXECUTION
 * ✅ COMPLETELY ISOLATED
 *
 * Run with: ./gradlew test --tests "TestResultRepositoryFakeTest"
 */
class TestResultRepositoryFakeTest {

    private lateinit var repository: FakeTestResultRepository

    @BeforeTest
    fun setup() {
        repository = FakeTestResultRepository()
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
        val results = result.getOrNull()!!
        assertEquals(3, results.size, "Should have 3 pre-populated results")

        println("✅ Found ${results.size} test results")
    }

    @Test
    fun `getTestResultsForClient returns empty for unknown client`() = runBlocking {
        val result = repository.getTestResultsForClient("unknown-client")

        assertTrue(result.isSuccess)
        val results = result.getOrNull()!!
        assertTrue(results.isEmpty(), "Should return empty list for unknown client")
    }

    @Test
    fun `getTestResultsForPhysicalTest filters correctly`() = runBlocking {
        val result = repository.getTestResultsForPhysicalTest(
            clientId = "fake-client-1",
            physicalTestId = "fake-physical-test-1"
        )

        assertTrue(result.isSuccess)
        val results = result.getOrNull()!!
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
        val testResult = result.getOrNull()!!
        assertEquals("fake-result-1", testResult.id)
        assertEquals(250.5, testResult.value)
    }

    @Test
    fun `getTestResultById returns error for non-existent result`() = runBlocking {
        val result = repository.getTestResultById("non-existent-id")

        assertTrue(result.isError, "Should return error for non-existent ID")
    }

    @Test
    fun `getTestResultByTrainingId finds result linked to training`() = runBlocking {
        // Pre-populated result-2 is linked to fake-training-2
        val result = repository.getTestResultByTrainingId("fake-training-2")

        assertTrue(result.isSuccess)
        val testResult = result.getOrNull()!!
        assertEquals("fake-training-2", testResult.trainingId)
    }

    @Test
    fun `getTestResultByTrainingId returns error when no result linked`() = runBlocking {
        val result = repository.getTestResultByTrainingId("non-existent-training")

        assertTrue(result.isError)
    }

    // =========================================================================
    // CREATE OPERATIONS TESTS
    // =========================================================================

    @Test
    fun `recordTestResult creates new result with passed=true`() = runBlocking {
        val result = repository.recordTestResult(
            clientId = "test-client-2",
            physicalTestId = "fake-physical-test-1",
            trainingId = null,
            value = 225.5,
            passed = true,
            notes = "New test result"
        )

        assertTrue(result.isSuccess, "Should create result successfully")
        val testResult = result.getOrNull()!!
        assertEquals("test-client-2", testResult.clientId)
        assertEquals(225.5, testResult.value)
        assertEquals("New test result", testResult.notes)
        assertTrue(testResult.passed, "Should be marked as passed")

        println("✅ Created test result with ID: ${testResult.id}")
    }

    @Test
    fun `recordTestResult creates new result with passed=false`() = runBlocking {
        val result = repository.recordTestResult(
            clientId = "test-client-3",
            physicalTestId = "fake-physical-test-1",
            trainingId = null,
            value = 250.0,
            passed = false,
            notes = null
        )

        assertTrue(result.isSuccess)
        val testResult = result.getOrNull()!!
        assertFalse(testResult.passed, "Should be marked as failed")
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
        val updated = updateResult.getOrNull()!!
        assertEquals(245.0, updated.value)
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
        val beforeDelete = repository.getTestResultById("fake-result-1")
        assertTrue(beforeDelete.isSuccess)

        val deleteResult = repository.deleteTestResult("fake-result-1")
        assertTrue(deleteResult.isSuccess)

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
        val progress = progressResult.getOrNull()!!

        assertEquals(3, progress.testResults.size, "Should have 3 results")

        val stats = progress.statistics
        assertEquals(3, stats.totalTests)
        assertEquals(2, stats.passedTests, "2 out of 3 should have passed")
        assertEquals(1, stats.failedTests)

        assertEquals(220.0, stats.bestValue, "Best should be 220.0")
        assertEquals(250.5, stats.worstValue, "Worst should be 250.5")

        val expectedAvg = (250.5 + 235.0 + 220.0) / 3
        assertEquals(expectedAvg, stats.averageValue, "Average should be computed correctly")

        assertEquals(ProgressTrend.IMPROVING, stats.trend)

        val expectedPassRate = (2.0 / 3.0) * 100
        assertEquals(expectedPassRate, stats.passRate)

        println(
            "✅ Progress: ${stats.totalTests} tests, " +
                "avg=${stats.averageValue}, trend=${stats.trend}, pass rate=${stats.passRate}%"
        )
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
        val twentyDaysAgo = now - 20.days
        val tenDaysAgo = now - 10.days

        val result = repository.getTestResultsInRange(
            clientId = "fake-client-1",
            startDate = twentyDaysAgo,
            endDate = tenDaysAgo
        )

        assertTrue(result.isSuccess)
        val results = result.getOrNull()!!

        // Only the result from 15 days ago should be in range
        assertEquals(1, results.size, "Should have 1 result in this date range")
        assertEquals(235.0, results[0].value)
    }

    @Test
    fun `getTestResultsInRange returns empty when no results in range`() = runBlocking {
        val now = Clock.System.now()
        val twoYearsAgo = now - 730.days
        val oneYearAgo = now - 365.days

        val result = repository.getTestResultsInRange(
            clientId = "fake-client-1",
            startDate = twoYearsAgo,
            endDate = oneYearAgo
        )

        assertTrue(result.isSuccess)
        assertTrue(result.getOrNull()!!.isEmpty(), "Should be empty for out-of-range dates")
    }

    // =========================================================================
    // EDGE CASES AND VALIDATION
    // =========================================================================

    @Test
    fun `progress trend is INSUFFICIENT_DATA with less than 3 results`() = runBlocking {
        repository.recordTestResult(
            clientId = "new-client",
            physicalTestId = "fake-physical-test-1",
            trainingId = null,
            value = 200.0,
            passed = true,
            notes = null
        )

        val progressResult = repository.getClientProgressForTest(
            clientId = "new-client",
            physicalTestId = "fake-physical-test-1"
        )

        assertTrue(progressResult.isSuccess)
        val progress = progressResult.getOrNull()!!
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
            passed = true,
            notes = "Initial"
        )
        assertTrue(createResult.isSuccess)
        val resultId = createResult.getOrNull()!!.id

        // Read
        val getResult = repository.getTestResultById(resultId)
        assertTrue(getResult.isSuccess)

        // Update
        val updateResult = repository.updateTestResult(resultId, 225.0, "Updated")
        assertTrue(updateResult.isSuccess)
        assertEquals(225.0, updateResult.getOrNull()!!.value)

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
        repository.clear()
        var results = repository.getTestResultsForClient("fake-client-1").getOrNull()!!
        assertTrue(results.isEmpty(), "Should be empty after clear")

        repository.reset()
        results = repository.getTestResultsForClient("fake-client-1").getOrNull()!!
        assertEquals(3, results.size, "Should have 3 results after reset")
    }

    @Test
    fun `getClientProgressForOpposition returns progress via first physical test`() = runBlocking {
        val result = repository.getClientProgressForOpposition(
            clientId = "fake-client-1",
            oppositionTypeId = "fake-opposition-1"
        )

        assertTrue(result.isSuccess, "Should return progress for opposition")
        val progress = result.getOrNull()!!
        assertEquals(3, progress.testResults.size)
    }
}
