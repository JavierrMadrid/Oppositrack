package com.oppositrack.domain.usecase.opposition

import com.oppositrack.core.domain.UseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.OppositionType
import com.oppositrack.domain.repository.OppositionRepository

/**
 * Use case to search oppositions by name
 * If query is empty, returns all oppositions
 */
class SearchOppositionsUseCase(
    private val repository: OppositionRepository
) : UseCase<String, List<OppositionType>>() {

    override suspend fun execute(params: String): Result<List<OppositionType>> {
        val query = params.trim()

        return repository.searchOppositions(query)
    }
}
