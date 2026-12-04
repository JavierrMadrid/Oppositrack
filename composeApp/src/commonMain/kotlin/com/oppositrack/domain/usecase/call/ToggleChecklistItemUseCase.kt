package com.oppositrack.domain.usecase.call

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.CallChecklistRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Marca o desmarca un item del checklist para el cliente en sesion (P-16).
 *
 * Solo el cliente propietario de su progreso puede togglear: el entrenador
 * configura el checklist, pero no marca los items por el cliente. RLS vuelve a
 * comprobar que la fila de progreso pertenece al usuario autenticado.
 */
class ToggleChecklistItemUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val callChecklistRepository: CallChecklistRepository
) : ParamsUseCase<ToggleChecklistItemUseCase.Params, Unit>() {

    data class Params(
        val itemId: String,
        val done: Boolean
    )

    override suspend fun execute(params: Params): Result<Unit> {
        val itemId = params.itemId.trim()
        if (itemId.isEmpty()) {
            return invalid("No se pudo actualizar el checklist: item no valido")
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo actualizar el checklist: inicia sesion de nuevo"
            )
        } ?: return invalid("No se pudo actualizar el checklist: inicia sesion de nuevo")

        if (!user.isClient) {
            return invalid("Solo el cliente puede marcar los items de su checklist")
        }

        return callChecklistRepository.setDone(itemId, params.done)
    }

    private fun invalid(message: String): Result<Unit> =
        Result.error(IllegalArgumentException(message), message)
}
