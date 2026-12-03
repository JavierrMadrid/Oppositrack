package com.oppositrack.domain.usecase.pinned

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.PinnedMessageRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Quita el mensaje fijado [Params.id] (P-08). Solo el entrenador autor puede
 * hacerlo; RLS es la última barrera.
 */
class UnpinMessageUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val pinnedMessageRepository: PinnedMessageRepository
) : ParamsUseCase<UnpinMessageUseCase.Params, Unit>() {

    data class Params(val id: String)

    override suspend fun execute(params: Params): Result<Unit> {
        val id = params.id.trim()
        if (id.isEmpty()) {
            return Result.error(
                IllegalArgumentException("id vacío"),
                "No se pudo quitar el mensaje: mensaje no válido"
            )
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo quitar el mensaje: inicia sesión de nuevo"
            )
        } ?: return Result.error(
            IllegalStateException("Sin sesión"),
            "No se pudo quitar el mensaje: inicia sesión de nuevo"
        )

        if (!user.isTrainer) {
            return Result.error(
                IllegalArgumentException("El usuario actual no es entrenador"),
                "Solo un entrenador puede quitar mensajes fijados"
            )
        }

        return pinnedMessageRepository.unpin(id)
    }
}
