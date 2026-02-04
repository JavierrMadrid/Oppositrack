package com.oppositrack.domain.usecase.progress

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.ClientProgress
import com.oppositrack.domain.repository.TestResultRepository

/**
 * Use case to get overall progress for a client's opposition
 * Returns aggregated statistics and trends across all physical tests
 */
class GetMyProgressUseCase(
    private val testResultRepository: TestResultRepository
) : ParamsUseCase<GetMyProgressUseCase.Params, ClientProgress>() {

    data class Params(
        val clientId: String,
        val oppositionTypeId: String
    )

    override suspend fun execute(params: Params): Result<ClientProgress> {
        return testResultRepository.getClientProgressForOpposition(
            clientId = params.clientId,
            oppositionTypeId = params.oppositionTypeId
        )
    }
}
