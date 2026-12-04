package com.oppositrack.domain.usecase.group

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.GroupChallengeRepository
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Borra un reto colectivo (P-18).
 *
 * Solo el entrenador del grupo puede borrarlo. El caso de uso resuelve el
 * grupo del reto para dar un error claro antes de llamar al repositorio; RLS
 * vuelve a comprobar la autoría en el DELETE.
 */
class DeleteGroupChallengeUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val groupChallengeRepository: GroupChallengeRepository,
    private val groupRepository: GroupRepository
) : ParamsUseCase<DeleteGroupChallengeUseCase.Params, Unit>() {

    data class Params(val challengeId: String)

    override suspend fun execute(params: Params): Result<Unit> {
        val challengeId = params.challengeId.trim()
        if (challengeId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("challengeId vacío"),
                "No se pudo borrar el reto: reto no válido"
            )
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                "No se pudo borrar el reto: inicia sesión de nuevo"
            )
        } ?: return Result.error(
            IllegalStateException("Sin sesión"),
            "No se pudo borrar el reto: inicia sesión de nuevo"
        )

        val challenge = when (
            val result = groupChallengeRepository.getById(challengeId)
        ) {
            is Result.Success -> result.data
            is Result.Error -> return Result.error(result.exception, "No se pudo borrar el reto")
        } ?: return Result.error(
            NoSuchElementException("Reto no encontrado"),
            "El reto no existe o ya se ha borrado"
        )

        val group = when (val result = groupRepository.getGroupById(challenge.groupId)) {
            is Result.Success -> result.data
            is Result.Error -> return Result.error(result.exception, "No se pudo borrar el reto")
        }

        if (group.trainerId != user.id) {
            return Result.error(
                IllegalArgumentException("El grupo no pertenece al entrenador"),
                "Solo el entrenador del grupo puede borrar sus retos"
            )
        }

        return groupChallengeRepository.delete(challengeId)
    }
}
