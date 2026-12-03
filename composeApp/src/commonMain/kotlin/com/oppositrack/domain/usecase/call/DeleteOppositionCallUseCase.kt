package com.oppositrack.domain.usecase.call

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.OppositionCallRepository

/**
 * Elimina una convocatoria (F-05). La RLS solo deja que lo haga el entrenador
 * que la creó.
 */
class DeleteOppositionCallUseCase(
    private val repository: OppositionCallRepository
) : ParamsUseCase<DeleteOppositionCallUseCase.Params, Unit>() {

    data class Params(
        val callId: String
    )

    override suspend fun execute(params: Params): Result<Unit> {
        if (params.callId.isBlank()) {
            return Result.error(
                IllegalArgumentException("callId vacío"),
                "No se pudo eliminar la convocatoria: identificador no válido"
            )
        }

        return repository.deleteCall(params.callId)
    }
}
