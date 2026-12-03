package com.oppositrack.domain

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeCommentRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.domain.model.FeedbackAnchorType
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.usecase.training.AddCommentUseCase
import com.oppositrack.domain.usecase.training.AddResultCommentUseCase
import com.oppositrack.domain.usecase.training.GetCommentsForResultUseCase
import com.oppositrack.domain.usecase.training.GetRecentTrainerFeedbackUseCase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlin.time.Instant

/**
 * Tests de los comentarios anclados (P-06) con fakes in-memory: sin red ni
 * Supabase.
 */
class CommentUseCaseTest {

    private lateinit var commentRepository: FakeCommentRepository
    private lateinit var trainingRepository: FakeTrainingRepository

    @BeforeTest
    fun setup() {
        commentRepository = FakeCommentRepository()
        trainingRepository = FakeTrainingRepository()
    }

    @AfterTest
    fun teardown() {
        commentRepository.clear()
        trainingRepository.clear()
    }

    // =========================================================================
    // ALTA DE COMENTARIOS
    // =========================================================================

    @Test
    fun addTrainingCommentStoresItOnTheTrainingAnchor() = runBlocking {
        val result = AddCommentUseCase(trainingRepository)(
            AddCommentUseCase.Params(
                trainingId = TRAINING_ID,
                authorId = TRAINER_ID,
                content = "  Buen ritmo, cuida el calentamiento  "
            )
        )

        assertTrue(result.isSuccess)
        val comment = result.getOrNull()!!
        assertEquals(TRAINING_ID, comment.trainingId)
        assertNull(comment.testResultId)
        assertEquals("Buen ritmo, cuida el calentamiento", comment.content)
        assertEquals(2, trainingRepository.getCommentsForTraining(TRAINING_ID).size)
    }

    @Test
    fun addResultCommentStoresItOnTheResultAnchor() = runBlocking {
        val result = AddResultCommentUseCase(commentRepository)(
            AddResultCommentUseCase.Params(
                testResultId = RESULT_ID,
                authorId = TRAINER_ID,
                content = "  Marca sólida  "
            )
        )

        assertTrue(result.isSuccess)
        val comment = result.getOrNull()!!
        assertEquals(RESULT_ID, comment.testResultId)
        assertNull(comment.trainingId)
        assertEquals("Marca sólida", comment.content)
        assertEquals(1, commentRepository.allComments().size)
    }

    @Test
    fun addTrainingCommentRejectsBlankContent() = runBlocking {
        val result = AddCommentUseCase(trainingRepository)(
            AddCommentUseCase.Params(TRAINING_ID, TRAINER_ID, "   ")
        )

        assertTrue(result.isError)
        assertEquals("El comentario no puede estar vacío", (result as Result.Error).message)
    }

    @Test
    fun addTrainingCommentRejectsMoreThanOneThousandCharacters() = runBlocking {
        val result = AddCommentUseCase(trainingRepository)(
            AddCommentUseCase.Params(TRAINING_ID, TRAINER_ID, "a".repeat(1001))
        )

        assertTrue(result.isError)
        assertEquals(
            "El comentario no puede superar los 1000 caracteres",
            (result as Result.Error).message
        )
    }

    @Test
    fun addResultCommentRejectsBlankContent() = runBlocking {
        val result = AddResultCommentUseCase(commentRepository)(
            AddResultCommentUseCase.Params(RESULT_ID, TRAINER_ID, "   ")
        )

        assertTrue(result.isError)
        assertEquals("El comentario no puede estar vacío", (result as Result.Error).message)
    }

    @Test
    fun addResultCommentRejectsMoreThanOneThousandCharacters() = runBlocking {
        val result = AddResultCommentUseCase(commentRepository)(
            AddResultCommentUseCase.Params(RESULT_ID, TRAINER_ID, "a".repeat(1001))
        )

        assertTrue(result.isError)
        assertEquals(
            "El comentario no puede superar los 1000 caracteres",
            (result as Result.Error).message
        )
    }

    // =========================================================================
    // COMENTARIOS DE UNA MARCA
    // =========================================================================

    @Test
    fun getCommentsForResultFiltersByAnchorAndSortsAscending() = runBlocking {
        val older = Instant.parse("2026-12-01T10:00:00Z")
        val newer = Instant.parse("2026-12-02T10:00:00Z")

        commentRepository.seedComment(
            id = "c-newer",
            authorId = TRAINER_ID,
            content = "Segundo",
            createdAt = newer,
            testResultId = RESULT_ID
        )
        commentRepository.seedComment(
            id = "c-older",
            authorId = TRAINER_ID,
            content = "Primero",
            createdAt = older,
            testResultId = RESULT_ID
        )
        commentRepository.seedComment(
            id = "c-other-anchor",
            authorId = TRAINER_ID,
            content = "Otra sesión",
            createdAt = older,
            trainingId = TRAINING_ID
        )

        val result = GetCommentsForResultUseCase(commentRepository)(
            GetCommentsForResultUseCase.Params(RESULT_ID)
        )

        assertTrue(result.isSuccess)
        assertEquals(listOf("c-older", "c-newer"), result.getOrNull()!!.map { it.id })
    }

    @Test
    fun getCommentsForResultRejectsBlankId() = runBlocking {
        val result = GetCommentsForResultUseCase(commentRepository)(
            GetCommentsForResultUseCase.Params("   ")
        )

        assertTrue(result.isError)
    }

    // =========================================================================
    // FEED DE INICIO
    // =========================================================================

    @Test
    fun recentFeedbackOrdersByDateExcludesClientAndHonoursLimit() = runBlocking {
        seedAnchors()
        val oldest = Instant.parse("2026-12-01T10:00:00Z")
        val middle = Instant.parse("2026-12-02T10:00:00Z")
        val clientOwn = Instant.parse("2026-12-03T10:00:00Z")
        val newest = Instant.parse("2026-12-04T10:00:00Z")

        commentRepository.seedComment(
            id = "c-oldest",
            authorId = TRAINER_ID,
            content = "Comentario antiguo",
            createdAt = oldest,
            trainingId = TRAINING_ID
        )
        commentRepository.seedComment(
            id = "c-middle",
            authorId = TRAINER_ID,
            content = "Comentario de marca",
            createdAt = middle,
            testResultId = RESULT_ID
        )
        commentRepository.seedComment(
            id = "c-client",
            authorId = CLIENT_ID,
            content = "Comentario del cliente",
            createdAt = clientOwn,
            trainingId = TRAINING_ID
        )
        commentRepository.seedComment(
            id = "c-newest",
            authorId = TRAINER_ID,
            content = "Comentario reciente",
            createdAt = newest,
            trainingId = TRAINING_ID
        )

        val result = GetRecentTrainerFeedbackUseCase(commentRepository)(
            GetRecentTrainerFeedbackUseCase.Params(clientId = CLIENT_ID, limit = 2)
        )

        assertTrue(result.isSuccess)
        val feedback = result.getOrNull()!!
        assertEquals(listOf("c-newest", "c-middle"), feedback.map { it.id })
        assertTrue(feedback.none { it.authorId == CLIENT_ID })
    }

    @Test
    fun recentFeedbackMergesTrainingAndResultAnchorsWithLabels() = runBlocking {
        seedAnchors()
        commentRepository.seedComment(
            id = "c-training",
            authorId = TRAINER_ID,
            content = "Ajusta la carga",
            createdAt = Instant.parse("2026-12-01T10:00:00Z"),
            trainingId = TRAINING_ID
        )
        commentRepository.seedComment(
            id = "c-result",
            authorId = TRAINER_ID,
            content = "Vas por buen camino",
            createdAt = Instant.parse("2026-12-02T10:00:00Z"),
            testResultId = RESULT_ID
        )

        val result = GetRecentTrainerFeedbackUseCase(commentRepository)(
            GetRecentTrainerFeedbackUseCase.Params(clientId = CLIENT_ID)
        )

        val feedback = result.getOrNull()!!
        assertEquals(2, feedback.size)

        val resultFeedback = feedback.first { it.id == "c-result" }
        assertEquals(FeedbackAnchorType.TEST_RESULT, resultFeedback.anchorType)
        assertEquals(RESULT_ID, resultFeedback.anchorId)
        assertEquals("Press banca · 45 reps", resultFeedback.anchorLabel)
        assertEquals(CLIENT_ID, resultFeedback.clientId)
        assertEquals(TRAINER_ID, resultFeedback.authorId)

        val trainingFeedback = feedback.first { it.id == "c-training" }
        assertEquals(FeedbackAnchorType.TRAINING, trainingFeedback.anchorType)
        assertEquals(TRAINING_ID, trainingFeedback.anchorId)
        assertEquals("Sesión de fuerza", trainingFeedback.anchorLabel)
    }

    @Test
    fun recentFeedbackFormatsTimeMarks() = runBlocking {
        commentRepository.seedResult("result-time", "Carrera 1000m", 90.0, TestUnit.TIME)
        commentRepository.seedComment(
            id = "c-time",
            authorId = TRAINER_ID,
            content = "Buena marca",
            createdAt = Instant.parse("2026-12-01T10:00:00Z"),
            testResultId = "result-time"
        )

        val feedback = GetRecentTrainerFeedbackUseCase(commentRepository)(
            GetRecentTrainerFeedbackUseCase.Params(clientId = CLIENT_ID, limit = 1)
        ).getOrNull()!!

        assertEquals("Carrera 1000m · 1:30", feedback.single().anchorLabel)
    }

    @Test
    fun recentFeedbackDropsCommentsWhoseAnchorNoLongerExists() = runBlocking {
        commentRepository.seedComment(
            id = "c-orphan",
            authorId = TRAINER_ID,
            content = "Ancla borrada",
            createdAt = Instant.parse("2026-12-01T10:00:00Z"),
            trainingId = "ghost-training"
        )

        val result = GetRecentTrainerFeedbackUseCase(commentRepository)(
            GetRecentTrainerFeedbackUseCase.Params(clientId = CLIENT_ID)
        )

        assertTrue(result.isSuccess)
        assertTrue(result.getOrNull()!!.isEmpty())
    }

    @Test
    fun recentFeedbackRejectsLimitOutOfRange() = runBlocking {
        val useCase = GetRecentTrainerFeedbackUseCase(commentRepository)

        val zero = useCase(GetRecentTrainerFeedbackUseCase.Params(CLIENT_ID, limit = 0))
        val eleven = useCase(GetRecentTrainerFeedbackUseCase.Params(CLIENT_ID, limit = 11))

        assertTrue(zero.isError)
        assertTrue(eleven.isError)
        assertEquals(
            "El número de comentarios debe estar entre 1 y 10",
            (zero as Result.Error).message
        )
    }

    @Test
    fun recentFeedbackRejectsBlankClient() = runBlocking {
        val result = GetRecentTrainerFeedbackUseCase(commentRepository)(
            GetRecentTrainerFeedbackUseCase.Params(clientId = "  ")
        )

        assertTrue(result.isError)
    }

    private fun seedAnchors() {
        commentRepository.seedTraining(TRAINING_ID, "Sesión de fuerza")
        commentRepository.seedResult(RESULT_ID, "Press banca", 45.0, TestUnit.REPETITIONS)
    }

    private companion object {
        const val CLIENT_ID = "client-1"
        const val TRAINER_ID = "trainer-1"
        const val TRAINING_ID = "fake-training-1"
        const val RESULT_ID = "result-1"
    }
}
