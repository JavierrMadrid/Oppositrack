package com.oppositrack.domain.usecase.progress

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.ClientProgress
import com.oppositrack.domain.repository.TestResultRepository

/**
 * Use case to get progress for a specific physical test
 * Returns detailed statistics, trends, and historical results
 */
class GetProgressForTestUseCase(
    private val testResultRepository: TestResultRepository
) : ParamsUseCase<GetProgressForTestUseCase.Params, ClientProgress>() {

    data class Params(
        val clientId: String,
        val physicalTestId: String
    )

    override suspend fun execute(params: Params): Result<ClientProgress> {
        return testResultRepository.getClientProgressForTest(
            clientId = params.clientId,
            physicalTestId = params.physicalTestId
        )
    }
}
