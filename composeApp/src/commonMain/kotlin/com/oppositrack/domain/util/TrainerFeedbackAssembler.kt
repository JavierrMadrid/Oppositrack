package com.oppositrack.domain.util

import com.oppositrack.domain.model.Comment
import com.oppositrack.domain.model.FeedbackAnchorType
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.TrainerFeedback

/**
 * Datos minimos de una sesion para resolver la etiqueta del ancla.
 */
data class FeedbackTrainingAnchor(
    val id: String,
    val title: String
)

/**
 * Datos minimos de una marca para resolver la etiqueta del ancla.
 */
data class FeedbackResultAnchor(
    val id: String,
    val testName: String?,
    val value: Double,
    val unit: TestUnit?
)

/**
 * Une comentarios de entrenador de dos anclas distintas (sesiones y marcas)
 * en un unico feed ordenado y limitado para Inicio (P-06).
 *
 * Reglas:
 * - Excluye los comentarios escritos por el propio cliente.
 * - Descarta comentarios cuyo ancla ya no se puede resolver.
 * - Ordena por fecha descendente y recorta a [limit] (1..10).
 */
object TrainerFeedbackAssembler {

    fun assemble(
        clientId: String,
        comments: List<Comment>,
        trainings: Map<String, FeedbackTrainingAnchor>,
        results: Map<String, FeedbackResultAnchor>,
        limit: Int
    ): List<TrainerFeedback> {
        val safeLimit = limit.coerceIn(1, 10)

        return comments
            .asSequence()
            .filter { it.authorId != clientId }
            .mapNotNull { comment ->
                comment.toFeedback(clientId, trainings, results)
            }
            .sortedByDescending { it.createdAt }
            .take(safeLimit)
            .toList()
    }

    private fun Comment.toFeedback(
        clientId: String,
        trainings: Map<String, FeedbackTrainingAnchor>,
        results: Map<String, FeedbackResultAnchor>
    ): TrainerFeedback? {
        val trainingId = trainingId
        val resultId = testResultId

        return when {
            trainingId != null -> {
                val anchor = trainings[trainingId] ?: return null
                TrainerFeedback(
                    id = id,
                    authorId = authorId,
                    authorName = authorName,
                    content = content,
                    createdAt = createdAt,
                    anchorType = FeedbackAnchorType.TRAINING,
                    anchorId = trainingId,
                    anchorLabel = anchor.title.trim().ifEmpty { "Entrenamiento" },
                    clientId = clientId
                )
            }
            resultId != null -> {
                val anchor = results[resultId] ?: return null
                TrainerFeedback(
                    id = id,
                    authorId = authorId,
                    authorName = authorName,
                    content = content,
                    createdAt = createdAt,
                    anchorType = FeedbackAnchorType.TEST_RESULT,
                    anchorId = resultId,
                    anchorLabel = resultAnchorLabel(anchor),
                    clientId = clientId
                )
            }
            else -> null
        }
    }

    private fun resultAnchorLabel(anchor: FeedbackResultAnchor): String {
        val mark = formatTestMark(anchor.value, anchor.unit)
        val testName = anchor.testName?.trim().orEmpty()
        return if (testName.isEmpty()) mark else "$testName · $mark"
    }
}
