package com.oppositrack.domain.usecase.opposition

import com.oppositrack.core.domain.UseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.repository.OppositionRepository

/**
 * Use case to get all available oppositions
 */
class GetAllOppositionsUseCase(
    private val repository: OppositionRepository
) : UseCase<Unit, List<Opposition>> {

    override suspend fun invoke(params: Unit): Result<List<Opposition>> {
        return repository.getAllOppositions()
    }
}
