package com.oppositrack.domain.usecase.progress

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TestProgress
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.TestResultRepository

/**
 * Use case to get progress for all physical tests in an opposition
 * Returns a list of TestProgress objects for UI display
 */
class GetAllTestsProgressUseCase(
    private val testResultRepository: TestResultRepository,
    private val oppositionRepository: OppositionRepository
) : ParamsUseCase<GetAllTestsProgressUseCase.Params, List<TestProgress>>() {

    data class Params(
        val clientId: String,
        val oppositionId: String
    )

    override suspend fun execute(params: Params): Result<List<TestProgress>> {
        // Get all physical tests for the opposition
        val testsResult = oppositionRepository.getPhysicalTestsForOpposition(params.oppositionId)

        return testsResult.flatMap { tests ->
            val progressList = tests.mapNotNull { test ->
                // Get progress for each test
                val progressResult = testResultRepository.getClientProgressForTest(
                    clientId = params.clientId,
                    physicalTestId = test.id
                )

                progressResult.getOrNull()?.let { clientProgress ->
                    TestProgress(
                        testId = test.id,
                        testName = test.name,
                        currentValue = clientProgress.latestResult?.value ?: 0.0,
                        bestValue = clientProgress.statistics.bestValue,
                        totalAttempts = clientProgress.statistics.totalTests,
                        trend = clientProgress.statistics.trend
                    )
                }
            }

            Result.Success(progressList)
        }
    }
}
