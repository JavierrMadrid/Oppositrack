package com.oppositrack.domain.usecase.training

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TrainerFeedback
import com.oppositrack.domain.repository.CommentRepository

/**
 * Carga el feedback reciente del entrenador para Inicio (P-06): comentarios
 * sobre las sesiones y marcas del cliente, del mas reciente al mas antiguo.
 *
 * El repositorio excluye los comentarios escritos por el propio cliente y
 * resuelve autor y etiqueta del ancla.
 */
class GetRecentTrainerFeedbackUseCase(
    private val commentRepository: CommentRepository
) : ParamsUseCase<GetRecentTrainerFeedbackUseCase.Params, List<TrainerFeedback>>() {

    data class Params(
        val clientId: String,
        val limit: Int = DEFAULT_LIMIT
    )

    override suspend fun execute(params: Params): Result<List<TrainerFeedback>> {
        if (params.clientId.isBlank()) {
            return Result.error(
                IllegalArgumentException("clientId vacío"),
                "No se pudo cargar el feedback: cliente no válido"
            )
        }

        if (params.limit !in MIN_LIMIT..MAX_LIMIT) {
            return Result.error(
                IllegalArgumentException("limit fuera de rango"),
                "El número de comentarios debe estar entre $MIN_LIMIT y $MAX_LIMIT"
            )
        }

        return commentRepository.getRecentTrainerFeedback(
            clientId = params.clientId,
            limit = params.limit
        )
    }

    companion object {
        const val DEFAULT_LIMIT = 3
        const val MIN_LIMIT = 1
        const val MAX_LIMIT = 10
    }
}
