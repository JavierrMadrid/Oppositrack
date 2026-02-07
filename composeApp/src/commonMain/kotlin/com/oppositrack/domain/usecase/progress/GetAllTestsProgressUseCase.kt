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
        println("[PROGRESS-DEBUG] Getting tests for opposition: ${params.oppositionId}")

        // Get all physical tests for the opposition
        val testsResult = oppositionRepository.getPhysicalTestsForOpposition(params.oppositionId)

        println("[PROGRESS-DEBUG] Tests result: ${testsResult is Result.Success}")

        return testsResult.flatMap { tests ->
            println("[PROGRESS-DEBUG] Found ${tests.size} physical tests")
            tests.forEach { test ->
                println("[PROGRESS-DEBUG] Test: ${test.name} (ID: ${test.id})")
            }

            val progressList = tests.mapNotNull { test ->
                println("[PROGRESS-DEBUG] Getting progress for test: ${test.name}")

                // Get progress for each test
                val progressResult = testResultRepository.getClientProgressForTest(
                    clientId = params.clientId,
                    physicalTestId = test.id
                )

                println("[PROGRESS-DEBUG] Progress result for ${test.name}: ${progressResult is Result.Success}")

                progressResult.getOrNull()?.let { clientProgress ->
                    println("[PROGRESS-DEBUG] Client progress: totalTests=${clientProgress.statistics.totalTests}, bestValue=${clientProgress.statistics.bestValue}")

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

            println("[PROGRESS-DEBUG] Final progress list size: ${progressList.size}")

            Result.Success(progressList)
        }
    }
}
