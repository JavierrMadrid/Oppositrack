package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Comment
import com.oppositrack.domain.repository.CommentRepository

/**
 * Carga los comentarios anclados a una marca, del mas antiguo al mas reciente.
 */
class GetCommentsForResultUseCase(
    private val commentRepository: CommentRepository
) : ParamsUseCase<GetCommentsForResultUseCase.Params, List<Comment>>() {

    data class Params(
        val testResultId: String
    )

    override suspend fun execute(params: Params): Result<List<Comment>> {
        if (params.testResultId.isBlank()) {
            return Result.error(
                IllegalArgumentException("testResultId vacío"),
                "No se pudieron cargar los comentarios: marca no válida"
            )
        }

        return commentRepository.getCommentsForResult(params.testResultId)
    }
}
