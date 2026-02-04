package com.oppositrack.domain.usecase.progress

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.repository.TestResultRepository

/**
 * Use case to get historical test results for a specific physical test
 * Returns results sorted by date (most recent first)
 */
class GetHistoricalResultsUseCase(
    private val testResultRepository: TestResultRepository
) : ParamsUseCase<GetHistoricalResultsUseCase.Params, List<TestResult>>() {

    data class Params(
        val clientId: String,
        val physicalTestId: String
    )

    override suspend fun execute(params: Params): Result<List<TestResult>> {
        return testResultRepository.getTestResultsForPhysicalTest(
            clientId = params.clientId,
            physicalTestId = params.physicalTestId
        )
    }
}
