package com.oppositrack.domain.usecase.pinned

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.domain.repository.PinnedMessageRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Mensaje fijado vigente de un grupo (P-08), o null si no tiene ninguno.
 *
 * Lo usa el detalle de grupo del entrenador para mostrarlo, editarlo o
 * desfijarlo. El entrenador se resuelve con la sesión: RLS solo deja leer el
 * fijado del grupo a su entrenador y a los miembros activos, pero esta lectura
 * de gestión exige sesión de entrenador.
 */
class GetPinnedMessageForGroupUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val pinnedMessageRepository: PinnedMessageRepository
) : ParamsUseCase<GetPinnedMessageForGroupUseCase.Params, PinnedMessage?>() {

    data class Params(val groupId: String)

    override suspend fun execute(params: Params): Result<PinnedMessage?> {
        val groupId = params.groupId.trim()
        if (groupId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("groupId vacío"),
                "No se pudo cargar el mensaje fijado: grupo no válido"
            )
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo cargar el mensaje fijado: inicia sesión de nuevo"
            )
        } ?: return Result.error(
            IllegalStateException("Sin sesión"),
            "No se pudo cargar el mensaje fijado: inicia sesión de nuevo"
        )

        if (!user.isTrainer) {
            return Result.error(
                IllegalArgumentException("El usuario actual no es entrenador"),
                "Solo un entrenador puede gestionar el mensaje fijado del grupo"
            )
        }

        return pinnedMessageRepository.getForGroup(groupId)
    }
}
