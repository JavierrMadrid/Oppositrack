package com.oppositrack.domain.usecase.trainer

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.User
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.repository.UserRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Use case to get all clients for a trainer
 *
 * Returns combined list of:
 * 1. Direct clients (user.trainerId == trainerId)
 * 2. Clients from trainer's groups
 *
 * Results are deduplicated and sorted by name
 */
class GetTrainerClientsUseCase(
    private val userRepository: UserRepository,
    private val groupRepository: GroupRepository
) : ParamsUseCase<String, List<User>>() {

    override suspend fun execute(params: String): Result<List<User>> {
        // Validation
        if (params.isBlank()) {
            return Result.error(
                IllegalArgumentException("Trainer ID cannot be blank"),
                "ID del entrenador inválido"
            )
        }

        return try {
            coroutineScope {
                // Parallel data loading for performance
                val directClientsDeferred = async {
                    userRepository.getClientsByTrainerId(params)
                }

                val groupsDeferred = async {
                    groupRepository.getGroupsForTrainer(params)
                }

                // Wait for direct clients
                val directClientsResult = directClientsDeferred.await()
                if (directClientsResult is Result.Error) {
                    return@coroutineScope Result.error(
                        directClientsResult.exception,
                        "Error al cargar clientes directos"
                    )
                }

                val directClients = (directClientsResult as Result.Success).data

                // Wait for groups
                val groupsResult = groupsDeferred.await()
                if (groupsResult is Result.Error) {
                    return@coroutineScope Result.error(
                        groupsResult.exception,
                        "Error al cargar grupos"
                    )
                }

                val groups = (groupsResult as Result.Success).data

                // Una sola consulta batch para los miembros de todos los grupos
                // (antes: una consulta por grupo). Igual que antes, un fallo al
                // leer miembros no invalida los clientes directos.
                val groupMembers = groupRepository
                    .getGroupMembersForGroups(groups.map { it.id })
                    .getOrNull()
                    ?.values
                    ?.flatten()
                    .orEmpty()

                // Combine and deduplicate by user ID
                val allClients = (directClients + groupMembers)
                    .distinctBy { it.id }
                    .sortedBy { it.name }

                Result.success(allClients)
            }
        } catch (e: Exception) {
            Result.error(e, "Error al cargar clientes del entrenador")
        }
    }
}
