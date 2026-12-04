package com.oppositrack.domain.usecase.group

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.GroupPulse
import com.oppositrack.domain.repository.GroupChallengeRepository
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.repository.PinnedMessageRepository
import com.oppositrack.domain.repository.UserRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Pulso diario de un grupo para un miembro o su entrenador (P-18).
 *
 * Los agregados (miembros, sesiones de hoy, completados y reto) se piden a la
 * RPC `get_group_pulse` a través de
 * [GroupChallengeRepository.getGroupPulse]. Es obligatorio hacerlo en
 * servidor: la RLS de `group_memberships`, `profiles` y `trainings` oculta
 * a un miembro los datos de los demás, así que contar en cliente daría "1 de
 * 1" en un grupo de varios miembros.
 *
 * Después se cargan por separado, sin depender de la RLS de otros miembros:
 * 1. el grupo ([GroupRepository.getGroupById]) para `groupName` y el
 *    entrenador;
 * 2. el nombre del entrenador en lote ([UserRepository.getUsersByIds]),
 *    best-effort;
 * 3. el mensaje fijado del grupo ([PinnedMessageRepository.getForGroup]),
 *    visible para el miembro destinatario.
 *
 * La RPC valida que la sesión sea del entrenador o de un miembro ACTIVE y
 * devuelve solo contadores, sin nombres ni ids de otros miembros. El error de
 * autorización se traduce en el repositorio a "No perteneces a este grupo".
 */
class GetGroupPulseUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val groupRepository: GroupRepository,
    private val groupChallengeRepository: GroupChallengeRepository,
    private val pinnedMessageRepository: PinnedMessageRepository,
    private val userRepository: UserRepository
) : ParamsUseCase<GetGroupPulseUseCase.Params, GroupPulse>() {

    data class Params(val groupId: String)

    override suspend fun execute(params: Params): Result<GroupPulse> {
        val groupId = params.groupId.trim()
        if (groupId.isEmpty()) {
            return Result.error(
                IllegalArgumentException("groupId vacío"),
                "No se pudo cargar el pulso del grupo: grupo no válido"
            )
        }

        when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                PULSE_ERROR
            )
        } ?: return Result.error(
            IllegalStateException("Sin sesión"),
            "No se pudo cargar el pulso del grupo: inicia sesión de nuevo"
        )

        val group = when (val result = groupRepository.getGroupById(groupId)) {
            is Result.Success -> result.data
            is Result.Error -> return Result.error(result.exception, PULSE_ERROR)
        }

        // La propia RPC valida sesión, pertenencia y devuelve los agregados.
        val aggregate = when (val result = groupChallengeRepository.getGroupPulse(groupId)) {
            is Result.Success -> result.data
            is Result.Error -> return Result.error(
                result.exception,
                result.message ?: PULSE_ERROR
            )
        }

        val pinnedMessage = when (val result = pinnedMessageRepository.getForGroup(groupId)) {
            is Result.Success -> result.data
            is Result.Error -> return Result.error(result.exception, PULSE_ERROR)
        }

        // El nombre del entrenador es información secundaria: si falla, el
        // pulso sigue siendo válido y la UI muestra un genérico.
        val trainerName = fetchTrainerName(group.trainerId)

        return Result.success(
            GroupPulse(
                groupId = group.id,
                groupName = group.name,
                trainerName = trainerName,
                memberCount = aggregate.memberCount,
                trainingTodayCount = aggregate.trainingTodayCount,
                completedTodayCount = aggregate.completedTodayCount,
                activeChallenge = aggregate.activeChallenge,
                pinnedMessage = pinnedMessage
            )
        )
    }

    private suspend fun fetchTrainerName(trainerId: String): String? {
        return when (val result = userRepository.getUsersByIds(listOf(trainerId))) {
            is Result.Success -> result.data.firstOrNull()?.name
            is Result.Error -> null
        }
    }

    private companion object {
        const val PULSE_ERROR = "No se pudo cargar el pulso del grupo"
    }
}
