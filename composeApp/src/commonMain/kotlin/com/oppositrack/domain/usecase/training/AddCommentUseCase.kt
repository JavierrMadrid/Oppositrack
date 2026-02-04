package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Comment
import com.oppositrack.domain.repository.TrainingRepository

/**
 * Use case to add a comment to a training session
 * Used by trainers and clients to provide feedback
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
        // Validate comment is not empty
        if (params.content.isBlank()) {
            return Result.error(
                IllegalArgumentException("Comment cannot be empty"),
                "El comentario no puede estar vacío"
            )
        }

        return trainingRepository.addComment(
            trainingId = params.trainingId,
            authorId = params.authorId,
            content = params.content
        )
    }
}
