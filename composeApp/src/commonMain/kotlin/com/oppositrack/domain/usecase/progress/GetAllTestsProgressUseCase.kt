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
        println("[PROGRESS-DEBUG] Execute called for opposition: ${params.oppositionId}")

        // Get all physical tests for the opposition
        val testsResult = oppositionRepository.getPhysicalTestsForOpposition(params.oppositionId)

        println("[PROGRESS-DEBUG] Tests result type: ${testsResult::class.simpleName}")

        return testsResult.flatMap { tests ->
            println("[PROGRESS-DEBUG] Found ${tests.size} physical tests")

            val progressList = tests.mapNotNull { test ->
                println("[PROGRESS-DEBUG] Processing test: ${test.name} (${test.id})")

                // Get progress for each test
                val progressResult = testResultRepository.getClientProgressForTest(
                    clientId = params.clientId,
                    physicalTestId = test.id
                )

                println("[PROGRESS-DEBUG] Progress result for ${test.name}: ${progressResult::class.simpleName}")

                val clientProgress = progressResult.getOrNull()
                if (clientProgress != null) {
                    println("[PROGRESS-DEBUG] ClientProgress found: totalTests=${clientProgress.statistics.totalTests}")
                    TestProgress(
                        testId = test.id,
                        testName = test.name,
                        currentValue = clientProgress.latestResult?.value ?: 0.0,
                        bestValue = clientProgress.statistics.bestValue,
                        totalAttempts = clientProgress.statistics.totalTests,
                        trend = clientProgress.statistics.trend
                    )
                } else {
                    println("[PROGRESS-DEBUG] ClientProgress is NULL for ${test.name}")
                    null
                }
            }

            println("[PROGRESS-DEBUG] Final progressList.size = ${progressList.size}")

            Result.Success(progressList)
        }
    }
}
