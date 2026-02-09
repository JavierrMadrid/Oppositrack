package com.oppositrack.domain.usecase.progress

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.TestProgress
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.repository.UserRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Use case to get progress for all physical tests in an opposition
 * Returns a list of TestProgress objects for UI display
 */
class GetAllTestsProgressUseCase(
    private val testResultRepository: TestResultRepository,
    private val oppositionRepository: OppositionRepository,
    private val userRepository: UserRepository
) : ParamsUseCase<GetAllTestsProgressUseCase.Params, List<TestProgress>>() {

    data class Params(
        val clientId: String,
        val oppositionId: String
    )

    override suspend fun execute(params: Params): Result<List<TestProgress>> {
        // Get user to determine gender for passing criteria
        val userResult = userRepository.getUserById(params.clientId)
        val userGender = userResult.getOrNull()?.gender

        // Get all physical tests for the opposition
        val testsResult = oppositionRepository.getPhysicalTestsForOpposition(params.oppositionId)

        return testsResult.flatMap { tests ->
            // Fetch progress for all tests in parallel
            val progressList = coroutineScope {
                tests.map { test ->
                    // Launch async task for each test
                    async {
                        // Get progress for each test
                        val progressResult = testResultRepository.getClientProgressForTest(
                            clientId = params.clientId,
                            physicalTestId = test.id
                        )

                        progressResult.getOrNull()?.let { clientProgress ->
                            // Determine passing threshold based on gender and test type
                            val passingThreshold = when (userGender) {
                                Gender.MALE -> test.passingCriteriaMale?.minValue ?: test.passingCriteriaMale?.maxValue
                                Gender.FEMALE -> test.passingCriteriaFemale?.minValue ?: test.passingCriteriaFemale?.maxValue
                                else -> null // If gender not set, don't show threshold
                            }

                            TestProgress(
                                testId = test.id,
                                testName = test.name,
                                measurementUnit = test.measurementUnit,
                                currentValue = clientProgress.latestResult?.value ?: 0.0,
                                bestValue = clientProgress.statistics.bestValue,
                                totalAttempts = clientProgress.statistics.totalTests,
                                trend = clientProgress.statistics.trend,
                                passingThreshold = passingThreshold
                            )
                        }
                    }
                }.awaitAll().filterNotNull()
            }

            Result.Success(progressList)
        }
    }
}
