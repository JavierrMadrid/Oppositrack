package com.oppositrack.domain.usecase.group

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.GroupRepository

/**
 * Cuenta los miembros activos de varios grupos con una sola consulta.
 *
 * Pensado para listas de grupos (fase 2), donde pedir los miembros completos de
 * cada grupo sería un N+1. Una lista vacía devuelve un mapa vacío.
 */
class GetGroupMemberCountsUseCase(
    private val groupRepository: GroupRepository
) : ParamsUseCase<List<String>, Map<String, Int>>() {

    override suspend fun execute(params: List<String>): Result<Map<String, Int>> {
        val groupIds = params.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (groupIds.isEmpty()) return Result.success(emptyMap())
        return groupRepository.getGroupMemberCounts(groupIds)
    }
}
