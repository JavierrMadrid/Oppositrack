package com.oppositrack.domain

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.domain.usecase.training.UpdateTrainingFeedbackUseCase
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Validation tests for F-09 (RPE + notas de sesión).
 *
 * In-memory fakes: no network, no Supabase.
 */
class TrainingFeedbackUseCaseTest {

    private lateinit var repository: FakeTrainingRepository
    private lateinit var useCase: UpdateTrainingFeedbackUseCase

    @BeforeTest
    fun setup() {
        repository = FakeTrainingRepository()
        useCase = UpdateTrainingFeedbackUseCase(repository)
    }

    @AfterTest
    fun teardown() {
        repository.clear()
    }

    @Test
    fun `saves a valid RPE and trims session notes`() = runBlocking {
        val result = useCase(
            UpdateTrainingFeedbackUseCase.Params(
                trainingId = "fake-training-1",
                rpe = 7,
                sessionNotes = "  Duro pero bien  "
            )
        )

        assertTrue(result.isSuccess)
        val training = result.getOrNull()!!
        assertEquals(7, training.rpe)
        assertEquals("Duro pero bien", training.sessionNotes)

        val stored = repository.getTrainingById("fake-training-1").getOrNull()!!
        assertEquals(7, stored.rpe)
        assertEquals("Duro pero bien", stored.sessionNotes)
    }

    @Test
    fun `accepts the RPE boundaries 1 and 10`() = runBlocking {
        val low = useCase(
            UpdateTrainingFeedbackUseCase.Params("fake-training-1", rpe = 1)
        )
        assertTrue(low.isSuccess)
        assertEquals(1, low.getOrNull()!!.rpe)

        val high = useCase(
            UpdateTrainingFeedbackUseCase.Params("fake-training-1", rpe = 10)
        )
        assertTrue(high.isSuccess)
        assertEquals(10, high.getOrNull()!!.rpe)
    }

    @Test
    fun `rejects RPE 0 and 11`() = runBlocking {
        val zero = useCase(
            UpdateTrainingFeedbackUseCase.Params("fake-training-1", rpe = 0)
        )
        assertTrue(zero.isError)
        assertNotNull((zero as Result.Error).message)

        val eleven = useCase(
            UpdateTrainingFeedbackUseCase.Params("fake-training-1", rpe = 11)
        )
        assertTrue(eleven.isError)
        assertNotNull((eleven as Result.Error).message)

        // Nothing was written
        assertNull(repository.getTrainingById("fake-training-1").getOrNull()!!.rpe)
    }

    @Test
    fun `rejects notes longer than 500 characters and accepts exactly 500`() = runBlocking {
        val tooLong = useCase(
            UpdateTrainingFeedbackUseCase.Params(
                "fake-training-1",
                sessionNotes = "a".repeat(501)
            )
        )
        assertTrue(tooLong.isError)

        val limit = useCase(
            UpdateTrainingFeedbackUseCase.Params(
                "fake-training-1",
                sessionNotes = "a".repeat(500)
            )
        )
        assertTrue(limit.isSuccess)
        assertEquals(500, limit.getOrNull()!!.sessionNotes!!.length)
    }

    @Test
    fun `stores blank notes as null`() = runBlocking {
        val result = useCase(
            UpdateTrainingFeedbackUseCase.Params("fake-training-1", sessionNotes = "   ")
        )

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull()!!.sessionNotes)
    }

    @Test
    fun `clears both fields with null`() = runBlocking {
        useCase(
            UpdateTrainingFeedbackUseCase.Params(
                "fake-training-1",
                rpe = 8,
                sessionNotes = "Buenas sensaciones"
            )
        )

        val cleared = useCase(
            UpdateTrainingFeedbackUseCase.Params(
                "fake-training-1",
                rpe = null,
                sessionNotes = null
            )
        )

        assertTrue(cleared.isSuccess)
        assertNull(cleared.getOrNull()!!.rpe)
        assertNull(cleared.getOrNull()!!.sessionNotes)
    }

    // =========================================================================
    // P-04 · check-in de 3 toques (sueño, dolor, energía)
    // =========================================================================

    @Test
    fun `saves a valid sleep, pain and energy check-in`() = runBlocking {
        val result = useCase(
            UpdateTrainingFeedbackUseCase.Params(
                trainingId = "fake-training-1",
                sleepQuality = 3,
                painLevel = 2,
                energyLevel = 4
            )
        )

        assertTrue(result.isSuccess)
        val training = result.getOrNull()!!
        assertEquals(3, training.sleepQuality)
        assertEquals(2, training.painLevel)
        assertEquals(4, training.energyLevel)

        val stored = repository.getTrainingById("fake-training-1").getOrNull()!!
        assertEquals(3, stored.sleepQuality)
        assertEquals(2, stored.painLevel)
        assertEquals(4, stored.energyLevel)
    }

    @Test
    fun `accepts the check-in boundaries 1 and 5`() = runBlocking {
        val low = useCase(
            UpdateTrainingFeedbackUseCase.Params(
                trainingId = "fake-training-1",
                sleepQuality = 1,
                painLevel = 1,
                energyLevel = 1
            )
        )
        assertTrue(low.isSuccess)
        assertEquals(1, low.getOrNull()!!.sleepQuality)
        assertEquals(1, low.getOrNull()!!.painLevel)
        assertEquals(1, low.getOrNull()!!.energyLevel)

        val high = useCase(
            UpdateTrainingFeedbackUseCase.Params(
                trainingId = "fake-training-1",
                sleepQuality = 5,
                painLevel = 5,
                energyLevel = 5
            )
        )
        assertTrue(high.isSuccess)
        assertEquals(5, high.getOrNull()!!.sleepQuality)
        assertEquals(5, high.getOrNull()!!.painLevel)
        assertEquals(5, high.getOrNull()!!.energyLevel)
    }

    @Test
    fun `rejects sleep outside 1 to 5`() = runBlocking {
        val zero = useCase(
            UpdateTrainingFeedbackUseCase.Params("fake-training-1", sleepQuality = 0)
        )
        assertTrue(zero.isError)
        assertEquals("El sueño debe estar entre 1 y 5", (zero as Result.Error).message)

        val six = useCase(
            UpdateTrainingFeedbackUseCase.Params("fake-training-1", sleepQuality = 6)
        )
        assertTrue(six.isError)
        assertEquals("El sueño debe estar entre 1 y 5", (six as Result.Error).message)

        assertNull(repository.getTrainingById("fake-training-1").getOrNull()!!.sleepQuality)
    }

    @Test
    fun `rejects pain outside 1 to 5`() = runBlocking {
        val zero = useCase(
            UpdateTrainingFeedbackUseCase.Params("fake-training-1", painLevel = 0)
        )
        assertTrue(zero.isError)
        assertEquals("El dolor debe estar entre 1 y 5", (zero as Result.Error).message)

        val six = useCase(
            UpdateTrainingFeedbackUseCase.Params("fake-training-1", painLevel = 6)
        )
        assertTrue(six.isError)
        assertEquals("El dolor debe estar entre 1 y 5", (six as Result.Error).message)

        assertNull(repository.getTrainingById("fake-training-1").getOrNull()!!.painLevel)
    }

    @Test
    fun `rejects energy outside 1 to 5`() = runBlocking {
        val zero = useCase(
            UpdateTrainingFeedbackUseCase.Params("fake-training-1", energyLevel = 0)
        )
        assertTrue(zero.isError)
        assertEquals("La energía debe estar entre 1 y 5", (zero as Result.Error).message)

        val six = useCase(
            UpdateTrainingFeedbackUseCase.Params("fake-training-1", energyLevel = 6)
        )
        assertTrue(six.isError)
        assertEquals("La energía debe estar entre 1 y 5", (six as Result.Error).message)

        assertNull(repository.getTrainingById("fake-training-1").getOrNull()!!.energyLevel)
    }

    @Test
    fun `clears the check-in with nulls keeping RPE and notes`() = runBlocking {
        useCase(
            UpdateTrainingFeedbackUseCase.Params(
                trainingId = "fake-training-1",
                rpe = 6,
                sessionNotes = "Sesión completa",
                sleepQuality = 4,
                painLevel = 1,
                energyLevel = 5
            )
        )

        val cleared = useCase(
            UpdateTrainingFeedbackUseCase.Params(
                trainingId = "fake-training-1",
                rpe = 6,
                sessionNotes = "Sesión completa",
                sleepQuality = null,
                painLevel = null,
                energyLevel = null
            )
        )

        assertTrue(cleared.isSuccess)
        val stored = cleared.getOrNull()!!
        assertNull(stored.sleepQuality)
        assertNull(stored.painLevel)
        assertNull(stored.energyLevel)
        assertEquals(6, stored.rpe)
        assertEquals("Sesión completa", stored.sessionNotes)
    }

    @Test
    fun `rejects a blank training id`() = runBlocking {
        val result = useCase(
            UpdateTrainingFeedbackUseCase.Params("   ", rpe = 5)
        )

        assertTrue(result.isError)
        assertNotNull((result as Result.Error).message)
        Unit
    }

    @Test
    fun `returns an error when the training does not exist`() = runBlocking {
        val result = useCase(
            UpdateTrainingFeedbackUseCase.Params("missing", rpe = 5)
        )

        assertTrue(result.isError)
    }
}
