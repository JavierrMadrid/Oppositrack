package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Comment
import com.oppositrack.domain.repository.CommentRepository

/**
 * Anade un comentario del entrenador a una marca (P-06).
 *
 * Valida que el contenido no este vacio ni supere [MAX_LENGTH] caracteres.
 * La visibilidad del ancla la impone RLS: cliente dueno, entrenador personal
 * o entrenador de grupo del cliente.
 */
class AddResultCommentUseCase(
    private val commentRepository: CommentRepository
) : ParamsUseCase<AddResultCommentUseCase.Params, Comment>() {

    data class Params(
        val testResultId: String,
        val authorId: String,
        val content: String
    )

    override suspend fun execute(params: Params): Result<Comment> {
        if (params.testResultId.isBlank()) {
            return Result.error(
                IllegalArgumentException("testResultId vacío"),
                "No se pudo comentar la marca: marca no válida"
            )
        }

        val content = params.content.trim()
        if (content.isEmpty()) {
            return Result.error(
                IllegalArgumentException("Comment cannot be empty"),
                "El comentario no puede estar vacío"
            )
        }

        if (content.length > MAX_LENGTH) {
            return Result.error(
                IllegalArgumentException("Comment too long"),
                "El comentario no puede superar los $MAX_LENGTH caracteres"
            )
        }

        return commentRepository.addResultComment(
            testResultId = params.testResultId,
            authorId = params.authorId,
            content = content
        )
    }

    companion object {
        const val MAX_LENGTH = 1000
    }
}
