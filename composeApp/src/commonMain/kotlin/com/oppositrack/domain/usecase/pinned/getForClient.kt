package com.oppositrack.domain.usecase.pinned

import com.oppositrack.core.domain.NoParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.domain.repository.PinnedMessageRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Mensajes fijados que debe ver el cliente actual en Inicio (P-08): el fijado
 * directo de su ficha y los fijados de los grupos a los que pertenece.
 *
 * El cliente se resuelve con la sesión; la UI no lo pasa. RLS limita la
 * lectura al propio cliente, los miembros activos de sus grupos y su
 * entrenador.
 */
class GetPinnedMessagesForClientUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val pinnedMessageRepository: PinnedMessageRepository
) : NoParamsUseCase<List<PinnedMessage>>() {

    override suspend fun execute(): Result<List<PinnedMessage>> {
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

        if (!user.isClient) {
            return Result.error(
                IllegalArgumentException("El usuario actual no es cliente"),
                "Solo un cliente puede ver sus mensajes fijados"
            )
        }

        return pinnedMessageRepository.getForClient(user.id)
    }
}
