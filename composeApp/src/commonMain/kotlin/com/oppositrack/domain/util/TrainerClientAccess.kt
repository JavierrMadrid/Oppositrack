package com.oppositrack.domain.util

import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.repository.UserRepository

/**
 * Comprueba si [trainerId] es entrenador de [clientId], ya sea como entrenador
 * personal (profiles.trainer_id) o como entrenador de alguno de sus grupos.
 *
 * Es la misma relacion que validan las funciones RLS
 * is_trainer_of_client / is_trainer_of_group_client. Los casos de uso la
 * repiten en dominio para devolver un mensaje claro antes de escribir.
 *
 * Devuelve false si el cliente no existe o no tiene rol CLIENT.
 */
suspend fun isTrainerOfClient(
    clientId: String,
    trainerId: String,
    userRepository: UserRepository,
    groupRepository: GroupRepository
): Boolean {
    if (clientId.isBlank() || trainerId.isBlank() || clientId == trainerId) return false

    val client = userRepository.getUserById(clientId).getOrNull() ?: return false
    if (client.role != UserRole.CLIENT) return false
    if (client.trainerId == trainerId) return true

    val groups = groupRepository.getGroupsForClient(clientId).getOrNull().orEmpty()
    return groups.any { it.trainerId == trainerId }
}
