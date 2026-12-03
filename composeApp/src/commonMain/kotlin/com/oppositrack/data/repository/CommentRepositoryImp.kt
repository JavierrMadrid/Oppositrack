package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Comment
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.TrainerFeedback
import com.oppositrack.domain.repository.CommentRepository
import com.oppositrack.domain.util.FeedbackResultAnchor
import com.oppositrack.domain.util.FeedbackTrainingAnchor
import com.oppositrack.domain.util.TrainerFeedbackAssembler
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/**
 * Implementacion de [CommentRepository] con Supabase/PostgREST (P-06).
 *
 * El feed de Inicio se resuelve en tres consultas:
 * 1. Sesiones del cliente (id + titulo).
 * 2. Marcas del cliente (id + prueba embebida con nombre y unidad).
 * 3. Comentarios de entrenador con su autor embebido, ordenados por fecha
 *    descendente y limitados en servidor.
 *
 * La union de las dos anclas y el recorte final se hacen en Kotlin con
 * [TrainerFeedbackAssembler], sin depender de una vista SQL ni de RPC.
 */
class CommentRepositoryImp : CommentRepository {

    private val postgrest = SupabaseClientProvider.client.postgrest

    // =========================================================================
    // CREATE
    // =========================================================================

    override suspend fun addTrainingComment(
        trainingId: String,
        authorId: String,
        content: String
    ): Result<Comment> = insertComment(
        trainingId = trainingId,
        testResultId = null,
        authorId = authorId,
        content = content
    )

    override suspend fun addResultComment(
        testResultId: String,
        authorId: String,
        content: String
    ): Result<Comment> = insertComment(
        trainingId = null,
        testResultId = testResultId,
        authorId = authorId,
        content = content
    )

    private suspend fun insertComment(
        trainingId: String?,
        testResultId: String?,
        authorId: String,
        content: String
    ): Result<Comment> {
        return try {
            val inserted = postgrest
                .from("comments")
                .insert(
                    CommentInsert(
                        trainingId = trainingId,
                        testResultId = testResultId,
                        authorId = authorId,
                        content = content
                    )
                ) {
                    select()
                }
                .decodeSingle<CommentRow>()

            val authorName = fetchAuthorNames(listOf(authorId))[authorId] ?: "Usuario"
            Result.success(inserted.toDomain(authorName))
        } catch (e: Exception) {
            Result.error(e, "Error al añadir comentario")
        }
    }

    // =========================================================================
    // READ
    // =========================================================================

    override suspend fun getCommentsForResult(testResultId: String): Result<List<Comment>> {
        return try {
            val rows = postgrest
                .from("comments")
                .select {
                    filter { eq("test_result_id", testResultId) }
                    order(column = "created_at", order = Order.ASCENDING)
                }
                .decodeList<CommentRow>()

            val authorNames = fetchAuthorNames(rows.map { it.authorId }.distinct())

            Result.success(rows.map { row -> row.toDomain(authorNames[row.authorId] ?: "Usuario") })
        } catch (e: Exception) {
            Result.error(e, "Error al cargar los comentarios de la marca")
        }
    }

    override suspend fun getRecentTrainerFeedback(
        clientId: String,
        limit: Int
    ): Result<List<TrainerFeedback>> {
        return try {
            val safeLimit = limit.coerceIn(1, 10)

            val trainingAnchors = fetchClientTrainingAnchors(clientId)
            val resultAnchors = fetchClientResultAnchors(clientId)

            if (trainingAnchors.isEmpty() && resultAnchors.isEmpty()) {
                return Result.success(emptyList())
            }

            val trainingIds = trainingAnchors.map { it.id }
            val resultIds = resultAnchors.map { it.id }

            val comments = postgrest
                .from("comments")
                .select(
                    columns = Columns.raw(
                        "id, training_id, test_result_id, author_id, content, created_at, " +
                            "author:profiles(name)"
                    )
                ) {
                    filter {
                        // El cliente no ve como feedback sus propios comentarios.
                        neq("author_id", clientId)
                        or {
                            if (trainingIds.isNotEmpty()) {
                                isIn("training_id", trainingIds)
                            }
                            if (resultIds.isNotEmpty()) {
                                isIn("test_result_id", resultIds)
                            }
                        }
                    }
                    order(column = "created_at", order = Order.DESCENDING)
                    limit(safeLimit.toLong())
                }
                .decodeList<CommentFeedRow>()
                .map { it.toDomain() }

            val feedback = TrainerFeedbackAssembler.assemble(
                clientId = clientId,
                comments = comments,
                trainings = trainingAnchors.associateBy(
                    keySelector = { it.id },
                    valueTransform = { FeedbackTrainingAnchor(id = it.id, title = it.title) }
                ),
                results = resultAnchors.associateBy(
                    keySelector = { it.id },
                    valueTransform = {
                        FeedbackResultAnchor(
                            id = it.id,
                            testName = it.physicalTest?.name,
                            value = it.value,
                            unit = it.physicalTest?.measurementUnit?.toTestUnit()
                        )
                    }
                ),
                limit = safeLimit
            )

            Result.success(feedback)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar el feedback del entrenador")
        }
    }

    private suspend fun fetchClientTrainingAnchors(clientId: String): List<TrainingAnchorRow> {
        return postgrest
            .from("trainings")
            .select(columns = Columns.list("id", "title")) {
                filter { eq("client_id", clientId) }
            }
            .decodeList<TrainingAnchorRow>()
    }

    private suspend fun fetchClientResultAnchors(clientId: String): List<ResultAnchorRow> {
        return postgrest
            .from("test_results")
            .select(
                columns = Columns.raw(
                    "id, physical_test_id, value, training_id, " +
                        "physical_test:physical_tests(name, measurement_unit)"
                )
            ) {
                filter { eq("client_id", clientId) }
            }
            .decodeList<ResultAnchorRow>()
    }

    /**
     * Nombres de autor en una sola consulta (sin N+1).
     */
    private suspend fun fetchAuthorNames(authorIds: List<String>): Map<String, String> {
        if (authorIds.isEmpty()) return emptyMap()
        return try {
            postgrest
                .from("profiles")
                .select(columns = Columns.list("id", "name")) {
                    filter { isIn("id", authorIds) }
                }
                .decodeList<AuthorNameRow>()
                .associate { it.id to (it.name ?: "Usuario") }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun String?.toTestUnit(): TestUnit? =
        this?.let { raw -> runCatching { TestUnit.valueOf(raw) }.getOrNull() }

    // =========================================================================
    // DTOs
    // =========================================================================

    @Serializable
    private data class CommentInsert(
        @SerialName("training_id") val trainingId: String? = null,
        @SerialName("test_result_id") val testResultId: String? = null,
        @SerialName("author_id") val authorId: String,
        @SerialName("content") val content: String
    )

    @Serializable
    private data class CommentRow(
        @SerialName("id") val id: String,
        @SerialName("training_id") val trainingId: String? = null,
        @SerialName("test_result_id") val testResultId: String? = null,
        @SerialName("author_id") val authorId: String,
        @SerialName("content") val content: String,
        @SerialName("created_at") val createdAt: String
    ) {
        fun toDomain(authorName: String): Comment = Comment(
            id = id,
            trainingId = trainingId,
            testResultId = testResultId,
            authorId = authorId,
            authorName = authorName,
            content = content,
            createdAt = Instant.parse(createdAt)
        )
    }

    @Serializable
    private data class CommentFeedRow(
        @SerialName("id") val id: String,
        @SerialName("training_id") val trainingId: String? = null,
        @SerialName("test_result_id") val testResultId: String? = null,
        @SerialName("author_id") val authorId: String,
        @SerialName("content") val content: String,
        @SerialName("created_at") val createdAt: String,
        @SerialName("author") val author: AuthorRefRow? = null
    ) {
        fun toDomain(): Comment = Comment(
            id = id,
            trainingId = trainingId,
            testResultId = testResultId,
            authorId = authorId,
            authorName = author?.name ?: "Usuario",
            content = content,
            createdAt = Instant.parse(createdAt)
        )
    }

    @Serializable
    private data class AuthorNameRow(
        @SerialName("id") val id: String,
        @SerialName("name") val name: String? = null
    )

    @Serializable
    private data class AuthorRefRow(
        @SerialName("name") val name: String? = null
    )

    @Serializable
    private data class TrainingAnchorRow(
        @SerialName("id") val id: String,
        @SerialName("title") val title: String
    )

    @Serializable
    private data class ResultAnchorRow(
        @SerialName("id") val id: String,
        @SerialName("physical_test_id") val physicalTestId: String,
        @SerialName("value") val value: Double,
        @SerialName("training_id") val trainingId: String? = null,
        @SerialName("physical_test") val physicalTest: PhysicalTestRefRow? = null
    )

    @Serializable
    private data class PhysicalTestRefRow(
        @SerialName("name") val name: String? = null,
        @SerialName("measurement_unit") val measurementUnit: String? = null
    )
}
