package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Comment
import com.oppositrack.domain.repository.TrainingRepository

/**
 * Anade un comentario del entrenador a una sesion (P-06).
 *
 * Valida que el contenido no este vacio ni supere [MAX_LENGTH] caracteres.
 * La visibilidad del ancla la impone RLS.
 */
class AddCommentUseCase(
    private val trainingRepository: TrainingRepository
) : ParamsUseCase<AddCommentUseCase.Params, Comment>() {

    data class Params(
        val trainingId: String,
        val authorId: String,
        val content: String
    )

    override suspend fun execute(params: Params): Result<Comment> {
        if (params.trainingId.isBlank()) {
            return Result.error(
                IllegalArgumentException("trainingId vacío"),
                "No se pudo comentar la sesión: sesión no válida"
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

        return trainingRepository.addComment(
            trainingId = params.trainingId,
            authorId = params.authorId,
            content = content
        )
    }

    companion object {
        const val MAX_LENGTH = 1000
    }
}
