package com.oppositrack.domain.usecase.pinned

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.domain.repository.PinnedMessageRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Mensajes fijados de [Params.clientId] para la ficha del entrenador (P-08):
 * el fijado directo del cliente y los de sus grupos.
 *
 * El entrenador se resuelve con la sesión. RLS garantiza que solo un
 * entrenador del cliente pueda leerlos.
 */
class GetPinnedMessagesForTrainerClientUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val pinnedMessageRepository: PinnedMessageRepository
) : ParamsUseCase<GetPinnedMessagesForTrainerClientUseCase.Params, List<PinnedMessage>>() {

    data class Params(val clientId: String)

    override suspend fun execute(params: Params): Result<List<PinnedMessage>> {
        val clientId = params.clientId.trim()
        if (clientId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("clientId vacío"),
                "No se pudieron cargar los mensajes fijados: cliente no válido"
            )
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudieron cargar los mensajes fijados: inicia sesión de nuevo"
            )
        } ?: return Result.error(
            IllegalStateException("Sin sesión"),
            "No se pudieron cargar los mensajes fijados: inicia sesión de nuevo"
        )

        if (!user.isTrainer) {
            return Result.error(
                IllegalArgumentException("El usuario actual no es entrenador"),
                "Solo un entrenador puede ver los mensajes fijados de un cliente"
            )
        }

        return pinnedMessageRepository.getForTrainerClient(clientId)
    }
}
