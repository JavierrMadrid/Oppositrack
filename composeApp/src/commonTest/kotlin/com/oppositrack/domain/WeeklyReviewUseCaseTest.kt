package com.oppositrack.domain

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.data.repository.fake.FakeWeeklyReviewRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.weeklyreview.GetWeekReviewUseCase
import com.oppositrack.domain.usecase.weeklyreview.MarkWeekReviewedUseCase
import com.oppositrack.domain.usecase.weeklyreview.UnmarkWeekReviewedUseCase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

/**
 * Tests de los casos de uso del estado de revisión semanal (P-05) con fakes
 * in-memory: sin red ni Supabase.
 */
class WeeklyReviewUseCaseTest {

    private lateinit var reviewRepository: FakeWeeklyReviewRepository
    private lateinit var userRepository: FakeUserRepository

    private fun markUseCase(sessionUserId: String? = TRAINER_ID): MarkWeekReviewedUseCase =
        MarkWeekReviewedUseCase(
            getCurrentUserUseCase = GetCurrentUserUseCase(
                authRepository = FakeAuthRepository(sessionUserId),
                userRepository = userRepository
            ),
            weeklyReviewRepository = reviewRepository
        )

    private fun getUseCase(): GetWeekReviewUseCase = GetWeekReviewUseCase(reviewRepository)

    private fun unmarkUseCase(): UnmarkWeekReviewedUseCase = UnmarkWeekReviewedUseCase(reviewRepository)

    @BeforeTest
    fun setup() {
        reviewRepository = FakeWeeklyReviewRepository()
        userRepository = FakeUserRepository()
    }

    @AfterTest
    fun teardown() {
        reviewRepository.clear()
        userRepository.clear()
    }

    // =========================================================================
    // MARCAR
    // =========================================================================

    @Test
    fun markStoresTheWeekAndTheTrainer() = runBlocking {
        val result = markUseCase()(
            MarkWeekReviewedUseCase.Params(
                clientId = CLIENT_ID,
                weekStart = LocalDate(2026, 12, 2),
                notes = "  Semana sólida  "
            )
        )

        assertTrue(result.isSuccess)
        val review = result.getOrNull()!!
        assertEquals(CLIENT_ID, review.clientId)
        assertEquals(TRAINER_ID, review.trainerId)
        assertEquals(LocalDate(2026, 11, 30), review.weekStart)
        assertEquals("Semana sólida", review.notes)
        assertEquals(1, reviewRepository.getAll().size)
    }

    @Test
    fun markDefaultsToTheCurrentWeek() = runBlocking {
        val review = markUseCase()(
            MarkWeekReviewedUseCase.Params(clientId = CLIENT_ID)
        ).getOrNull()!!

        assertEquals(DayOfWeek.MONDAY, review.weekStart.dayOfWeek)
    }

    @Test
    fun markTwiceUpdatesInsteadOfDuplicating() = runBlocking {
        val first = markUseCase()(
            MarkWeekReviewedUseCase.Params(
                clientId = CLIENT_ID,
                weekStart = LocalDate(2026, 12, 2),
                notes = "Primera"
            )
        ).getOrNull()!!

        val second = markUseCase()(
            MarkWeekReviewedUseCase.Params(
                clientId = CLIENT_ID,
                weekStart = LocalDate(2026, 11, 30),
                notes = "Segunda"
            )
        ).getOrNull()!!

        assertEquals(first.id, second.id)
        assertEquals("Segunda", second.notes)
        assertEquals(1, reviewRepository.getAll().size)
    }

    @Test
    fun markTurnsBlankNotesIntoNull() = runBlocking {
        val review = markUseCase()(
            MarkWeekReviewedUseCase.Params(
                clientId = CLIENT_ID,
                weekStart = LocalDate(2026, 12, 2),
                notes = "   "
            )
        ).getOrNull()!!

        assertNull(review.notes)
    }

    @Test
    fun markRejectsBlankClient() = runBlocking {
        val result = markUseCase()(
            MarkWeekReviewedUseCase.Params(
                clientId = "   ",
                weekStart = LocalDate(2026, 12, 2)
            )
        )

        assertTrue(result.isError)
        assertTrue(reviewRepository.getAll().isEmpty())
    }

    @Test
    fun markRejectsNonTrainerSession() = runBlocking {
        val result = markUseCase(sessionUserId = CLIENT_ID)(
            MarkWeekReviewedUseCase.Params(
                clientId = OTHER_CLIENT_ID,
                weekStart = LocalDate(2026, 12, 2)
            )
        )

        assertTrue(result.isError)
        assertTrue(reviewRepository.getAll().isEmpty())
    }

    @Test
    fun markRejectsMissingSession() = runBlocking {
        val result = markUseCase(sessionUserId = null)(
            MarkWeekReviewedUseCase.Params(
                clientId = CLIENT_ID,
                weekStart = LocalDate(2026, 12, 2)
            )
        )

        assertTrue(result.isError)
        assertTrue(reviewRepository.getAll().isEmpty())
    }

    @Test
    fun markRejectsUnknownTrainer() = runBlocking {
        val result = markUseCase(sessionUserId = "missing-user")(
            MarkWeekReviewedUseCase.Params(
                clientId = CLIENT_ID,
                weekStart = LocalDate(2026, 12, 2)
            )
        )

        assertTrue(result.isError)
        assertTrue(reviewRepository.getAll().isEmpty())
    }

    @Test
    fun markRejectsTrainerReviewingThemselves() = runBlocking {
        val result = markUseCase()(
            MarkWeekReviewedUseCase.Params(
                clientId = TRAINER_ID,
                weekStart = LocalDate(2026, 12, 2)
            )
        )

        assertTrue(result.isError)
        assertTrue(reviewRepository.getAll().isEmpty())
    }

    @Test
    fun markPropagatesRepositoryError() = runBlocking {
        reviewRepository.failMark = IllegalStateException("fallo simulado")

        val result = markUseCase()(
            MarkWeekReviewedUseCase.Params(
                clientId = CLIENT_ID,
                weekStart = LocalDate(2026, 12, 2)
            )
        )

        assertTrue(result.isError)
        assertTrue(reviewRepository.getAll().isEmpty())
    }

    // =========================================================================
    // LEER
    // =========================================================================

    @Test
    fun getReturnsNullWhenTheWeekWasNotReviewed() = runBlocking {
        val result = getUseCase()(
            GetWeekReviewUseCase.Params(
                clientId = CLIENT_ID,
                weekStart = LocalDate(2026, 12, 2)
            )
        )

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull())
    }

    @Test
    fun getReturnsTheReviewNormalizingTheWeek() = runBlocking {
        markUseCase()(
            MarkWeekReviewedUseCase.Params(
                clientId = CLIENT_ID,
                weekStart = LocalDate(2026, 11, 30),
                notes = "Hecha"
            )
        )

        val review = getUseCase()(
            GetWeekReviewUseCase.Params(
                clientId = CLIENT_ID,
                weekStart = LocalDate(2026, 12, 4)
            )
        ).getOrNull()

        assertEquals("Hecha", review?.notes)
        assertEquals(LocalDate(2026, 11, 30), review?.weekStart)
    }

    @Test
    fun getRejectsBlankClient() = runBlocking {
        val result = getUseCase()(
            GetWeekReviewUseCase.Params(
                clientId = "",
                weekStart = LocalDate(2026, 12, 2)
            )
        )

        assertTrue(result.isError)
    }

    @Test
    fun getPropagatesRepositoryError() = runBlocking {
        reviewRepository.failGet = IllegalStateException("fallo simulado")

        val result = getUseCase()(
            GetWeekReviewUseCase.Params(
                clientId = CLIENT_ID,
                weekStart = LocalDate(2026, 12, 2)
            )
        )

        assertTrue(result.isError)
    }

    // =========================================================================
    // DESMARCAR
    // =========================================================================

    @Test
    fun unmarkRemovesTheReview() = runBlocking {
        markUseCase()(
            MarkWeekReviewedUseCase.Params(
                clientId = CLIENT_ID,
                weekStart = LocalDate(2026, 12, 2)
            )
        )

        val result = unmarkUseCase()(
            UnmarkWeekReviewedUseCase.Params(
                clientId = CLIENT_ID,
                weekStart = LocalDate(2026, 11, 30)
            )
        )

        assertTrue(result.isSuccess)
        assertTrue(reviewRepository.getAll().isEmpty())
    }

    @Test
    fun unmarkIsIdempotentWhenNothingExists() = runBlocking {
        val result = unmarkUseCase()(
            UnmarkWeekReviewedUseCase.Params(
                clientId = CLIENT_ID,
                weekStart = LocalDate(2026, 12, 2)
            )
        )

        assertTrue(result.isSuccess)
        assertTrue(reviewRepository.getAll().isEmpty())
    }

    @Test
    fun unmarkRejectsBlankClient() = runBlocking {
        val result = unmarkUseCase()(
            UnmarkWeekReviewedUseCase.Params(
                clientId = " ",
                weekStart = LocalDate(2026, 12, 2)
            )
        )

        assertTrue(result.isError)
    }

    @Test
    fun unmarkPropagatesRepositoryError() = runBlocking {
        reviewRepository.failUnmark = IllegalStateException("fallo simulado")

        val result = unmarkUseCase()(
            UnmarkWeekReviewedUseCase.Params(
                clientId = CLIENT_ID,
                weekStart = LocalDate(2026, 12, 2)
            )
        )

        assertTrue(result.isError)
    }

    private companion object {
        const val TRAINER_ID = "fake-trainer-1"
        const val CLIENT_ID = "fake-client-1"
        const val OTHER_CLIENT_ID = "fake-client-2"
    }
}
