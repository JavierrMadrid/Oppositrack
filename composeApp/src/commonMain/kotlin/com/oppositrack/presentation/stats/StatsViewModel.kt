package com.oppositrack.presentation.stats

import com.oppositrack.domain.model.TestProgress
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.ProgressTrend
import com.oppositrack.domain.usecase.progress.GetHistoricalResultsUseCase
import com.oppositrack.domain.usecase.progress.GetAllTestsProgressUseCase
import com.oppositrack.domain.usecase.progress.GetProgressForTestUseCase
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState

/**
 * ViewModel for Statistics screen (CLIENT only)
 *
 * Manages:
 * - Progress data per physical test
 * - Trend analysis (IMPROVING/STABLE/DECLINING)
 * - Historical results
 * - Test filtering
 *
 * Uses:
 * - GetAllTestsProgressUseCase: Progress for all tests
 * - GetProgressForTestUseCase: Detailed progress for specific test
 * - GetHistoricalResultsUseCase: Historical test results
 */
class StatsViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getAllTestsProgressUseCase: GetAllTestsProgressUseCase,
    private val getProgressForTestUseCase: GetProgressForTestUseCase,
    private val getHistoricalResultsUseCase: GetHistoricalResultsUseCase
) : BaseViewModel<StatsState, StatsEvent>() {

    override fun initialState() = StatsState()

    init {
        loadProgress()
    }

    override fun onEvent(event: StatsEvent) {
        when (event) {
            is StatsEvent.Refresh -> loadProgress()
            is StatsEvent.SelectTest -> selectTest(event.testId)
            is StatsEvent.ClearFilter -> clearFilter()
            is StatsEvent.ViewTestDetail -> {
                // Navigation handled by screen
            }
        }
    }

    /**
     * Load all progress data
     *
     * Note: Only shows progress from TEST_SIMULATION trainings.
     * FREE trainings don't have physical tests associated, so they don't appear in statistics.
     */
    private fun loadProgress() {
        launch {
            updateState { copy(isLoading = true, error = null) }

            // Get current user first
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user == null) {
                        updateState {
                            copy(
                                isLoading = false,
                                error = "Usuario no autenticado"
                            )
                        }
                        return@handleResult
                    }

                    // Check if user has opposition configured
                    if (user.oppositionId == null) {
                        updateState {
                            copy(
                                allProgress = emptyList(),
                                isLoading = false,
                                error = null
                            )
                        }
                        return@handleResult
                    }

                    // Get progress for all tests in user's opposition
                    println("[STATS-DEBUG] User ID: ${user.id}")
                    println("[STATS-DEBUG] Opposition ID: ${user.oppositionId}")

                    val params = GetAllTestsProgressUseCase.Params(
                        clientId = user.id,
                        oppositionId = user.oppositionId
                    )
                    val progressResult = getAllTestsProgressUseCase(params)

                    println("[STATS-DEBUG] Progress result: ${progressResult is com.oppositrack.core.util.Result.Success}")

                    progressResult.handleResult(
                        onSuccess = { progressList ->
                            println("[STATS-DEBUG] Progress list size: ${progressList.size}")
                            progressList.forEach { progress ->
                                println("[STATS-DEBUG] Test: ${progress.testName}, attempts: ${progress.totalAttempts}")
                            }
                            // Load historical results for each test
                            loadHistoricalResultsForAll(user.id, progressList)
                        },
                        onError = { _, errorMessage ->
                            println("[STATS-DEBUG] Error loading progress: $errorMessage")
                            updateState {
                                copy(
                                    isLoading = false,
                                    error = errorMessage ?: "Error al cargar progreso"
                                )
                            }
                        }
                    )
                },
                onError = { _, errorMessage ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = errorMessage ?: "Error al obtener usuario"
                        )
                    }
                }
            )
        }
    }

    /**
     * Load historical results for all tests
     */
    private fun loadHistoricalResultsForAll(clientId: String, progressList: List<TestProgress>) {
        launch {
            val resultsByTest = mutableMapOf<String, List<TestResult>>()

            // Load results for each test
            progressList.forEach { progress ->
                val params = GetHistoricalResultsUseCase.Params(
                    clientId = clientId,
                    physicalTestId = progress.testId
                )
                val result = getHistoricalResultsUseCase(params)
                result.handleResult(
                    onSuccess = { results ->
                        resultsByTest[progress.testId] = results
                    },
                    onError = { _, _ ->
                        // Continue even if one fails
                        resultsByTest[progress.testId] = emptyList()
                    }
                )
            }

            // Update state with all data
            updateState {
                copy(
                    allProgress = progressList,
                    resultsByTestId = resultsByTest,
                    isLoading = false,
                    error = null
                )
            }
        }
    }

    /**
     * Select a specific test to view detailed progress
     */
    private fun selectTest(testId: String) {
        launch {
            updateState { copy(selectedTestId = testId, isLoading = true) }

            // Get current user to get clientId
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user == null) {
                        updateState {
                            copy(
                                isLoading = false,
                                error = "Usuario no autenticado"
                            )
                        }
                        return@handleResult
                    }

                    // Get detailed progress for the selected test
                    val progressParams = GetProgressForTestUseCase.Params(
                        clientId = user.id,
                        physicalTestId = testId
                    )
                    val result = getProgressForTestUseCase(progressParams)
                    result.handleResult(
                        onSuccess = { clientProgress ->
                            // Convert ClientProgress to TestProgress
                            val testProgress = TestProgress(
                                testId = testId,
                                testName = clientProgress.physicalTestId, // TODO: Get actual test name
                                currentValue = clientProgress.latestResult?.value ?: 0.0,
                                bestValue = clientProgress.statistics.bestValue,
                                totalAttempts = clientProgress.statistics.totalTests,
                                trend = clientProgress.statistics.trend
                            )

                            // Get historical results
                            val historyParams = GetHistoricalResultsUseCase.Params(
                                clientId = user.id,
                                physicalTestId = testId
                            )
                            val historyResult = getHistoricalResultsUseCase(historyParams)
                            historyResult.handleResult(
                                onSuccess = { results ->
                                    updateState {
                                        copy(
                                            selectedTestProgress = testProgress,
                                            historicalResults = results,
                                            isLoading = false
                                        )
                                    }
                                },
                                onError = { _, errorMessage ->
                                    updateState {
                                        copy(
                                            selectedTestProgress = testProgress,
                                            historicalResults = emptyList(),
                                            isLoading = false
                                        )
                                    }
                                }
                            )
                        },
                        onError = { _, errorMessage ->
                            updateState {
                                copy(
                                    isLoading = false,
                                    error = errorMessage ?: "Error al cargar progreso del test"
                                )
                            }
                        }
                    )
                },
                onError = { _, errorMessage ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = errorMessage ?: "Error al obtener usuario"
                        )
                    }
                }
            )
        }
    }

    /**
     * Clear test filter to show all progress
     */
    private fun clearFilter() {
        updateState {
            copy(
                selectedTestId = null,
                selectedTestProgress = null
            )
        }
    }
}

/**
 * State for Stats screen
 */
data class StatsState(
    val allProgress: List<TestProgress> = emptyList(),
    val selectedTestId: String? = null,
    val selectedTestProgress: TestProgress? = null,
    val historicalResults: List<TestResult> = emptyList(),
    val resultsByTestId: Map<String, List<TestResult>> = emptyMap(),
    val isLoading: Boolean = true,
    val error: String? = null
) : UiState {
    /**
     * Filter historical results by selected test
     */
    val filteredResults: List<TestResult>
        get() = if (selectedTestId != null) {
            historicalResults.filter { it.physicalTestId == selectedTestId }
        } else {
            historicalResults
        }

    /**
     * Check if there's any progress data
     */
    val hasData: Boolean
        get() = allProgress.isNotEmpty()

    /**
     * Progress to display (filtered or all)
     */
    val displayProgress: List<TestProgress>
        get() = if (selectedTestProgress != null) {
            listOf(selectedTestProgress)
        } else {
            allProgress
        }

    /**
     * Count of improving tests
     */
    val improvingCount: Int
        get() = allProgress.count { it.trend == ProgressTrend.IMPROVING }

    /**
     * Count of declining tests
     */
    val decliningCount: Int
        get() = allProgress.count { it.trend == ProgressTrend.DECLINING }

    /**
     * Count of stable tests
     */
    val stableCount: Int
        get() = allProgress.count { it.trend == ProgressTrend.STABLE }
}

/**
 * Events for Stats screen
 */
sealed class StatsEvent : UiEvent {
    data object Refresh : StatsEvent()
    data class SelectTest(val testId: String) : StatsEvent()
    data object ClearFilter : StatsEvent()
    data class ViewTestDetail(val testId: String) : StatsEvent()
}
