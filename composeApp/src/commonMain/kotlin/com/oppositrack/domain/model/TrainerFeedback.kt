package com.oppositrack.domain.model

import kotlin.time.Instant

/**
 * Ancla de un comentario de entrenador (P-06).
 */
enum class FeedbackAnchorType {
    TRAINING,
    TEST_RESULT
}

/**
 * Comentario reciente de un entrenador sobre una sesion o una marca del
 * cliente, listo para pintarse en Inicio.
 *
 * [anchorLabel] es el texto que explica a que se refiere el comentario:
 * - TRAINING: titulo de la sesion.
 * - TEST_RESULT: nombre de la prueba y marca (p. ej. "Press banca · 45 reps").
 *
 * [anchorId] permite navegar al detalle correspondiente:
 * - TRAINING: id del entrenamiento.
 * - TEST_RESULT: id del resultado; el detalle de la marca puede abrirse con
 *   su [clientId] y el resultado.
 */
data class TrainerFeedback(
    val id: String,
    val authorId: String,
    val authorName: String,
    val content: String,
    val createdAt: Instant,
    val anchorType: FeedbackAnchorType,
    val anchorId: String,
    val anchorLabel: String,
    val clientId: String
)
