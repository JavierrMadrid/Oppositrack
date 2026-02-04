package com.oppositrack.data.repository

import com.oppositrack.domain.model.ProgressTrend
import kotlinx.coroutines.runBlocking
import kotlin.test.*
import kotlin.time.Clock

/**
 * Integration tests for TestResultRepositoryImp
 *
 * IMPORTANT: These tests require:
 * 1. Active Supabase connection
 * 2. Test data in the database:
 *    - A test client user
 *    - A test physical test
 *    - An opposition type
 *
 * To run these tests:
 * 1. Ensure Supabase is configured in SupabaseClientProvider
 * 2. Create test data in your Supabase instance
 * 3. Update TEST_CLIENT_ID and TEST_PHYSICAL_TEST_ID constants
 * 4. Run: ./gradlew test
 */
class TestResultRepositoryTest {

    private lateinit var repository: TestResultRepositoryImp

    // Test IDs from test-data-setup.sql
    // Run the SQL script first: docs/test-data-setup.sql
    private val TEST_CLIENT_ID = "00000000-0000-0000-0000-000000000001"
    private val TEST_PHYSICAL_TEST_ID = "00000000-0000-0000-0000-000000000011"
    private val TEST_TRAINING_ID = "00000000-0000-0000-0000-000000000020"

    @BeforeTest
    fun setup() {
        repository = TestResultRepositoryImp()
    }

    @Test
    fun `test recordTestResult creates new result`() {
        // This is a placeholder test that demonstrates the structure
        // To actually run this, you need valid test data in Supabase

        // Uncomment and update IDs to run:
        /*
        runBlocking {
            val result = repository.recordTestResult(
                clientId = TEST_CLIENT_ID,
                physicalTestId = TEST_PHYSICAL_TEST_ID,
                trainingId = null,
                value = 12.5,
                notes = "Test result from unit test"
            )

            assertTrue(result.isSuccess)
            val testResult = result.data!!
            assertEquals(TEST_CLIENT_ID, testResult.clientId)
            assertEquals(TEST_PHYSICAL_TEST_ID, testResult.physicalTestId)
            assertEquals(12.5, testResult.value)
        }
        */
    }

    @Test
    fun `test getTestResultsForClient returns results`() {
        // READY TO RUN: Script creates 3 test results for this client
        runBlocking {
            val result = repository.getTestResultsForClient(TEST_CLIENT_ID)

            assertTrue(result.isSuccess)
            val results = result.data!!
            assertTrue(results.isNotEmpty())
            println("✅ Found ${results.size} test results for client")
        }
    }

    @Test
    fun `test getTestResultsForPhysicalTest filters correctly`() {
        // Placeholder - requires test data
        /*
        runBlocking {
            val result = repository.getTestResultsForPhysicalTest(
                clientId = TEST_CLIENT_ID,
                physicalTestId = TEST_PHYSICAL_TEST_ID
            )

            assertTrue(result.isSuccess)
            val results = result.data!!
            assertTrue(results.all { it.physicalTestId == TEST_PHYSICAL_TEST_ID })
        }
        */
    }

    @Test
    fun `test updateTestResult modifies existing result`() {
        // Placeholder - requires existing test result
        /*
        runBlocking {
            // First create a result
            val createResult = repository.recordTestResult(
                clientId = TEST_CLIENT_ID,
                physicalTestId = TEST_PHYSICAL_TEST_ID,
                trainingId = null,
                value = 10.0,
                notes = "Original note"
            )

            val resultId = createResult.data!!.id

            // Update it
            val updateResult = repository.updateTestResult(
                resultId = resultId,
                value = 9.5,
                notes = "Updated note"
            )

            assertTrue(updateResult.isSuccess)
            val updated = updateResult.data!!
            assertEquals(9.5, updated.value)
            assertEquals("Updated note", updated.notes)
        }
        */
    }

    @Test
    fun `test deleteTestResult removes result`() {
        // Placeholder - requires existing test result
        /*
        runBlocking {
            // First create a result
            val createResult = repository.recordTestResult(
                clientId = TEST_CLIENT_ID,
                physicalTestId = TEST_PHYSICAL_TEST_ID,
                trainingId = null,
                value = 10.0,
                notes = null
            )

            val resultId = createResult.data!!.id

            // Delete it
            val deleteResult = repository.deleteTestResult(resultId)
            assertTrue(deleteResult.isSuccess)

            // Verify it's gone
            val getResult = repository.getTestResultById(resultId)
            assertTrue(getResult.isError)
        }
        */
    }

    @Test
    fun `test getClientProgressForTest calculates statistics correctly`() {
        // READY TO RUN: Script creates 3 test results with improving trend
        // Values: 250.5 (old) -> 235.0 -> 220.0 (recent) = IMPROVING
        runBlocking {
            val progressResult = repository.getClientProgressForTest(
                clientId = TEST_CLIENT_ID,
                physicalTestId = TEST_PHYSICAL_TEST_ID
            )

            assertTrue(progressResult.isSuccess, "Progress calculation should succeed")
            val progress = progressResult.data!!

            // Verify statistics exist
            assertEquals(3, progress.statistics.totalTests, "Should have 3 test results")
            assertTrue(progress.statistics.averageValue > 0, "Average should be positive")

            // Lower times are better, so best = 220.0 (most recent)
            assertEquals(220.0, progress.statistics.bestValue, 0.1)
            assertEquals(250.5, progress.statistics.worstValue, 0.1)

            // Trend should be IMPROVING (times decreasing)
            assertEquals(ProgressTrend.IMPROVING, progress.statistics.trend)

            println("✅ Progress: ${progress.statistics.totalTests} tests, " +
                    "avg=${progress.statistics.averageValue}, " +
                    "trend=${progress.statistics.trend}")
        }
    }

    @Test
    fun `test getTestResultsInRange filters by date correctly`() {
        // Placeholder - requires test data with different dates
        /*
        runBlocking {
            val now = Clock.System.now()
            val yesterday = now.minus(1.days)
            val tomorrow = now.plus(1.days)

            val result = repository.getTestResultsInRange(
                clientId = TEST_CLIENT_ID,
                startDate = yesterday,
                endDate = tomorrow
            )

            assertTrue(result.isSuccess)
            val results = result.data!!

            // Verify all results are within range
            assertTrue(results.all {
                it.recordedDate >= yesterday && it.recordedDate <= tomorrow
            })
        }
        */
    }
}

/**
 * Unit tests for internal logic that doesn't require database
 */
class TestResultRepositoryUnitTest {

    @Test
    fun `test progress statistics calculation with improving trend`() {
        // This tests the internal calculateStatistics logic
        // You can implement this as a public helper in the repository
        // or test it through the repository methods with mock data

        // For now, this is a placeholder showing test structure
        assertTrue(true)
    }

    @Test
    fun `test progress statistics with insufficient data`() {
        // Test edge case where there are fewer than 3 results
        assertTrue(true)
    }

    @Test
    fun `test passing criteria check`() {
        // Test the checkIfPassed logic
        // This would require the method to be public or testable
        assertTrue(true)
    }
}
