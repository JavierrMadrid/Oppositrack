package com.oppositrack.domain

import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.usecase.training.SetExerciseCompletedUseCase
import com.oppositrack.domain.usecase.training.StartTrainingSessionUseCase
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests for the F-08 data support: session start and per-exercise checks.
 */
class TrainingSessionUseCaseTest {

    private lateinit var repository: FakeTrainingRepository
    private lateinit var startUseCase: StartTrainingSessionUseCase
    private lateinit var checkUseCase: SetExerciseCompletedUseCase

    @BeforeTest
    fun setup() {
        repository = FakeTrainingRepository()
        startUseCase = StartTrainingSessionUseCase(repository)
        checkUseCase = SetExerciseCompletedUseCase(repository)
    }

    @AfterTest
    fun teardown() {
        repository.clear()
    }

    @Test
    fun `starting a session sets IN_PROGRESS and startedAt`() = runBlocking {
        val result = startUseCase(StartTrainingSessionUseCase.Params("fake-training-1"))

        assertTrue(result.isSuccess)
        val training = result.getOrNull()!!
        assertEquals(TrainingStatus.IN_PROGRESS, training.status)
        assertNotNull(training.startedAt)
        Unit
    }

    @Test
    fun `starting twice keeps the original start time`() = runBlocking {
        val first = startUseCase(StartTrainingSessionUseCase.Params("fake-training-1"))
        val originalStart = first.getOrNull()!!.startedAt

        val second = startUseCase(StartTrainingSessionUseCase.Params("fake-training-1"))

        assertTrue(second.isSuccess)
        assertEquals(originalStart, second.getOrNull()!!.startedAt)
    }

    @Test
    fun `a completed training cannot be started`() = runBlocking {
        val result = startUseCase(StartTrainingSessionUseCase.Params("fake-training-2"))

        assertTrue(result.isError)
        assertNotNull((result as com.oppositrack.core.util.Result.Error).message)
        Unit
    }

    @Test
    fun `checking and unchecking an exercise updates it`() = runBlocking {
        val checked = checkUseCase(
            SetExerciseCompletedUseCase.Params(
                trainingId = "fake-training-1",
                exerciseId = "fake-exercise-1",
                completed = true
            )
        )

        assertTrue(checked.isSuccess)
        assertTrue(checked.getOrNull()!!.isCompleted)
        assertNotNull(checked.getOrNull()!!.completedAt)

        val unchecked = checkUseCase(
            SetExerciseCompletedUseCase.Params(
                trainingId = "fake-training-1",
                exerciseId = "fake-exercise-1",
                completed = false
            )
        )

        assertTrue(unchecked.isSuccess)
        assertTrue(!unchecked.getOrNull()!!.isCompleted)
        assertNull(unchecked.getOrNull()!!.completedAt)
    }

    @Test
    fun `rejects blank ids`() = runBlocking {
        assertTrue(startUseCase(StartTrainingSessionUseCase.Params("  ")).isError)
        assertTrue(
            checkUseCase(
                SetExerciseCompletedUseCase.Params("fake-training-1", "", true)
            ).isError
        )
    }
}
