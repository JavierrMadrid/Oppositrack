package com.oppositrack.domain.usecase.pinned

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.domain.repository.PinnedMessageRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Fija un mensaje para un grupo (P-08). Si el grupo ya tenía uno fijado, se
 * reemplaza su contenido: nunca hay dos fijados por grupo.
 *
 * El entrenador se resuelve con la sesión. El contenido se recorta y se valida
 * entre 1 y [PinnedMessage.MAX_CONTENT_LENGTH] caracteres; RLS comprueba que el
 * grupo pertenece al entrenador.
 */
class PinGroupMessageUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val pinnedMessageRepository: PinnedMessageRepository
) : ParamsUseCase<PinGroupMessageUseCase.Params, PinnedMessage>() {

    data class Params(
        val groupId: String,
        val content: String
    )

    override suspend fun execute(params: Params): Result<PinnedMessage> {
        val groupId = params.groupId.trim()
        if (groupId.isEmpty()) {
            return invalid("No se pudo fijar el mensaje: grupo no válido")
        }

        val content = params.content.trim()
        if (content.isEmpty()) {
            return invalid("El mensaje fijado no puede estar vacío")
        }
        if (content.length > PinnedMessage.MAX_CONTENT_LENGTH) {
            return invalid(
                "El mensaje fijado no puede superar los " +
                    PinnedMessage.MAX_CONTENT_LENGTH + " caracteres"
            )
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo fijar el mensaje: inicia sesión de nuevo"
            )
        } ?: return Result.error(
            IllegalStateException("Sin sesión"),
            "No se pudo fijar el mensaje: inicia sesión de nuevo"
        )

        if (!user.isTrainer) {
            return invalid("Solo un entrenador puede fijar mensajes")
        }

        return pinnedMessageRepository.pinForGroup(groupId = groupId, content = content)
    }

    private fun invalid(message: String): Result<PinnedMessage> =
        Result.error(IllegalArgumentException(message), message)
}
