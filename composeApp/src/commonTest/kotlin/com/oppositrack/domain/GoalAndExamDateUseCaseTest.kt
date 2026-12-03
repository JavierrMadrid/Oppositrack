package com.oppositrack.domain

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeTestGoalRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.usecase.goal.DeleteTestGoalUseCase
import com.oppositrack.domain.usecase.goal.GetTestGoalsUseCase
import com.oppositrack.domain.usecase.goal.SetTestGoalUseCase
import com.oppositrack.domain.usecase.user.UpdateExamDateUseCase
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Validation tests for F-01 (exam date) and F-02 (test goals) use cases.
 *
 * Uses in-memory fakes: no network, no Supabase.
 */
class GoalAndExamDateUseCaseTest {

    private lateinit var goalRepository: FakeTestGoalRepository
    private lateinit var userRepository: FakeUserRepository

    @BeforeTest
    fun setup() {
        goalRepository = FakeTestGoalRepository()
        userRepository = FakeUserRepository()
    }

    @AfterTest
    fun teardown() {
        goalRepository.clear()
        userRepository.reset()
    }

    // =========================================================================
    // SET TEST GOAL
    // =========================================================================

    @Test
    fun `SetTestGoalUseCase saves a valid goal`() = runBlocking {
        val useCase = SetTestGoalUseCase(goalRepository)

        val result = useCase(
            SetTestGoalUseCase.Params(
                clientId = "client-1",
                physicalTestId = "test-1",
                targetValue = 42.0
            )
        )

        assertTrue(result.isSuccess)
        assertEquals(42.0, result.getOrNull()!!.targetValue)
    }

    @Test
    fun `SetTestGoalUseCase rejects a blank clientId`() = runBlocking {
        val useCase = SetTestGoalUseCase(goalRepository)

        val result = useCase(SetTestGoalUseCase.Params("  ", "test-1", 10.0))

        assertTrue(result.isError)
        assertNotNull((result as Result.Error).message)
        assertTrue(goalRepository.getAll().isEmpty())
    }

    @Test
    fun `SetTestGoalUseCase rejects a blank physicalTestId`() = runBlocking {
        val useCase = SetTestGoalUseCase(goalRepository)

        val result = useCase(SetTestGoalUseCase.Params("client-1", "", 10.0))

        assertTrue(result.isError)
        assertNotNull((result as Result.Error).message)
        assertTrue(goalRepository.getAll().isEmpty())
    }

    @Test
    fun `SetTestGoalUseCase rejects zero`() = runBlocking {
        val useCase = SetTestGoalUseCase(goalRepository)

        val result = useCase(SetTestGoalUseCase.Params("client-1", "test-1", 0.0))

        assertTrue(result.isError)
    }

    @Test
    fun `SetTestGoalUseCase rejects a negative value`() = runBlocking {
        val useCase = SetTestGoalUseCase(goalRepository)

        val result = useCase(SetTestGoalUseCase.Params("client-1", "test-1", -5.0))

        assertTrue(result.isError)
    }

    @Test
    fun `SetTestGoalUseCase rejects NaN`() = runBlocking {
        val useCase = SetTestGoalUseCase(goalRepository)

        val result = useCase(SetTestGoalUseCase.Params("client-1", "test-1", Double.NaN))

        assertTrue(result.isError)
    }

    @Test
    fun `SetTestGoalUseCase rejects infinity`() = runBlocking {
        val useCase = SetTestGoalUseCase(goalRepository)

        val result = useCase(
            SetTestGoalUseCase.Params("client-1", "test-1", Double.POSITIVE_INFINITY)
        )

        assertTrue(result.isError)
    }

    // =========================================================================
    // GET / DELETE TEST GOALS
    // =========================================================================

    @Test
    fun `GetTestGoalsUseCase returns the client's goals`() = runBlocking {
        val setUseCase = SetTestGoalUseCase(goalRepository)
        setUseCase(SetTestGoalUseCase.Params("client-1", "test-1", 10.0))
        setUseCase(SetTestGoalUseCase.Params("client-1", "test-2", 20.0))
        setUseCase(SetTestGoalUseCase.Params("client-2", "test-1", 30.0))

        val result = GetTestGoalsUseCase(goalRepository)(
            GetTestGoalsUseCase.Params("client-1")
        )

        assertTrue(result.isSuccess)
        assertEquals(2, result.getOrNull()!!.size)
    }

    @Test
    fun `GetTestGoalsUseCase rejects a blank clientId`() = runBlocking {
        val result = GetTestGoalsUseCase(goalRepository)(
            GetTestGoalsUseCase.Params("")
        )

        assertTrue(result.isError)
    }

    @Test
    fun `DeleteTestGoalUseCase deletes a valid goal`() = runBlocking {
        SetTestGoalUseCase(goalRepository)(
            SetTestGoalUseCase.Params("client-1", "test-1", 10.0)
        )

        val result = DeleteTestGoalUseCase(goalRepository)(
            DeleteTestGoalUseCase.Params("client-1", "test-1")
        )

        assertTrue(result.isSuccess)
        assertTrue(goalRepository.getAll().isEmpty())
    }

    @Test
    fun `DeleteTestGoalUseCase rejects blank ids`() = runBlocking {
        val useCase = DeleteTestGoalUseCase(goalRepository)

        assertTrue(useCase(DeleteTestGoalUseCase.Params("", "test-1")).isError)
        assertTrue(useCase(DeleteTestGoalUseCase.Params("client-1", "  ")).isError)
    }

    // =========================================================================
    // UPDATE EXAM DATE (F-01)
    // =========================================================================

    @Test
    fun `UpdateExamDateUseCase sets the exam date`() = runBlocking {
        val useCase = UpdateExamDateUseCase(userRepository)
        val examDate = LocalDate(2027, 3, 15)

        val result = useCase(
            UpdateExamDateUseCase.Params("fake-client-1", examDate)
        )

        assertTrue(result.isSuccess)
        assertEquals(examDate, result.getOrNull()!!.examDate)
        assertEquals(
            examDate,
            userRepository.getUserById("fake-client-1").getOrNull()!!.examDate
        )
    }

    @Test
    fun `UpdateExamDateUseCase clears the exam date with null`() = runBlocking {
        val useCase = UpdateExamDateUseCase(userRepository)
        useCase(UpdateExamDateUseCase.Params("fake-client-1", LocalDate(2027, 3, 15)))

        val result = useCase(UpdateExamDateUseCase.Params("fake-client-1", null))

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull()!!.examDate)
    }

    @Test
    fun `UpdateExamDateUseCase rejects a blank userId`() = runBlocking {
        val useCase = UpdateExamDateUseCase(userRepository)

        val result = useCase(UpdateExamDateUseCase.Params("   ", LocalDate(2027, 3, 15)))

        assertTrue(result.isError)
        assertNotNull((result as Result.Error).message)
        Unit
    }

    @Test
    fun `UpdateExamDateUseCase allows a past date`() = runBlocking {
        val useCase = UpdateExamDateUseCase(userRepository)
        val pastDate = LocalDate(2020, 1, 1)

        val result = useCase(UpdateExamDateUseCase.Params("fake-client-1", pastDate))

        assertTrue(result.isSuccess)
        assertEquals(pastDate, result.getOrNull()!!.examDate)
    }

    @Test
    fun `UpdateExamDateUseCase fails for an unknown user`() = runBlocking {
        val useCase = UpdateExamDateUseCase(userRepository)

        val result = useCase(UpdateExamDateUseCase.Params("unknown-user", LocalDate(2027, 3, 15)))

        assertTrue(result.isError)
    }
}
