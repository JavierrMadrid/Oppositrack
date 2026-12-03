package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Comment
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.TrainerFeedback
import com.oppositrack.domain.repository.CommentRepository
import com.oppositrack.domain.util.FeedbackResultAnchor
import com.oppositrack.domain.util.FeedbackTrainingAnchor
import com.oppositrack.domain.util.TrainerFeedbackAssembler
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Fake in-memory de [CommentRepository] para tests de P-06.
 *
 * Guarda comentarios y los anclas disponibles (sesiones y marcas) para que el
 * feed se componga con el mismo [TrainerFeedbackAssembler] que usa el
 * repositorio real.
 */
class FakeCommentRepository : CommentRepository {

    private val comments = mutableListOf<Comment>()
    private val trainings = mutableMapOf<String, FeedbackTrainingAnchor>()
    private val results = mutableMapOf<String, FeedbackResultAnchor>()

    private var nextId = 1

    // P-06 · errores forzados para los tests de la UI.
    var failAddResultComment: Boolean = false
    var failGetComments: Boolean = false
    var failRecentFeedback: Boolean = false

    override suspend fun addTrainingComment(
        trainingId: String,
        authorId: String,
        content: String
    ): Result<Comment> {
        val comment = Comment(
            id = generateId(),
            trainingId = trainingId,
            testResultId = null,
            authorId = authorId,
            authorName = authorNameFor(authorId),
            content = content,
            createdAt = Clock.System.now()
        )
        comments.add(comment)
        return Result.success(comment)
    }

    override suspend fun addResultComment(
        testResultId: String,
        authorId: String,
        content: String
    ): Result<Comment> {
        if (failAddResultComment) {
            return Result.error(
                Exception("Comment not saved"),
                "No se pudo publicar el comentario"
            )
        }
        val comment = Comment(
            id = generateId(),
            trainingId = null,
            testResultId = testResultId,
            authorId = authorId,
            authorName = authorNameFor(authorId),
            content = content,
            createdAt = Clock.System.now()
        )
        comments.add(comment)
        return Result.success(comment)
    }

    override suspend fun getCommentsForResult(testResultId: String): Result<List<Comment>> {
        if (failGetComments) {
            return Result.error(
                Exception("Comments not loaded"),
                "No se pudieron cargar los comentarios"
            )
        }
        val result = comments
            .filter { it.testResultId == testResultId }
            .sortedBy { it.createdAt }
        return Result.success(result)
    }

    override suspend fun getRecentTrainerFeedback(
        clientId: String,
        limit: Int
    ): Result<List<TrainerFeedback>> {
        if (failRecentFeedback) {
            return Result.error(
                Exception("Feedback not loaded"),
                "No se pudo cargar el feedback"
            )
        }
        return Result.success(
            TrainerFeedbackAssembler.assemble(
                clientId = clientId,
                comments = comments.toList(),
                trainings = trainings.toMap(),
                results = results.toMap(),
                limit = limit
            )
        )
    }

    // =========================================================================
    // TEST HELPERS
    // =========================================================================

    fun seedTraining(id: String, title: String) {
        trainings[id] = FeedbackTrainingAnchor(id = id, title = title)
    }

    fun seedResult(
        id: String,
        testName: String?,
        value: Double,
        unit: TestUnit?
    ) {
        results[id] = FeedbackResultAnchor(
            id = id,
            testName = testName,
            value = value,
            unit = unit
        )
    }

    fun seedComment(
        id: String = generateId(),
        authorId: String,
        authorName: String = authorNameFor(authorId),
        content: String,
        createdAt: Instant,
        trainingId: String? = null,
        testResultId: String? = null
    ) {
        comments.add(
            Comment(
                id = id,
                trainingId = trainingId,
                testResultId = testResultId,
                authorId = authorId,
                authorName = authorName,
                content = content,
                createdAt = createdAt
            )
        )
    }

    fun allComments(): List<Comment> = comments.toList()

    fun clear() {
        comments.clear()
        trainings.clear()
        results.clear()
        nextId = 1
    }

    private fun authorNameFor(authorId: String): String = "Entrenador $authorId"

    private fun generateId(): String = "fake-comment-${nextId++}"
}
