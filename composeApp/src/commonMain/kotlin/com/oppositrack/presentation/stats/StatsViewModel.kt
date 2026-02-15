package com.oppositrack.presentation.stats

import com.oppositrack.domain.model.TestProgress
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.ProgressTrend
import com.oppositrack.domain.usecase.progress.GetHistoricalResultsUseCase
import com.oppositrack.domain.usecase.progress.GetAllTestsProgressUseCase
import com.oppositrack.domain.usecase.progress.GetProgressForTestUseCase
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.user.GetUserByIdUseCase
import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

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
 *
 * @param clientId Optional client ID to show stats for a specific user (used by trainers)
 *                 If null, shows stats for the current logged-in user
 */
class StatsViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getAllTestsProgressUseCase: GetAllTestsProgressUseCase,
    private val getProgressForTestUseCase: GetProgressForTestUseCase,
    private val getHistoricalResultsUseCase: GetHistoricalResultsUseCase,
    private val getUserByIdUseCase: GetUserByIdUseCase,
    private val clientId: String? = null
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

            // If clientId is provided (trainer viewing client), use it directly
            // Otherwise get current user (client viewing own stats)
            if (clientId != null) {
                // Trainer viewing client stats - get client's opposition first
                val clientResult = getUserByIdUseCase(clientId)
                clientResult.handleResult(
                    onSuccess = { client ->
                        if (client == null) {
                            updateState {
                                copy(
                                    isLoading = false,
                                    error = "Cliente no encontrado"
                                )
                            }
                            return@handleResult
                        }

                        loadProgressForClient(client.id, client.oppositionId)
                    },
                    onError = { _, message ->
                        updateState {
                            copy(
                                isLoading = false,
                                error = message ?: "Error al obtener información del cliente"
                            )
                        }
                    }
                )
            } else {
                // Client viewing own stats - get current user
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

                        loadProgressForClient(user.id, user.oppositionId)
                    },
                    onError = { _, message ->
                        updateState {
                            copy(
                                isLoading = false,
                                error = message ?: "Error al obtener usuario"
                            )
                        }
                    }
                )
            }
        }
    }

    /**
     * Load progress for a specific client
     */
    private suspend fun loadProgressForClient(userId: String, oppositionId: String? = null) {
        // Check if user has opposition configured
        if (oppositionId == null) {
            updateState {
                copy(
                    allProgress = emptyList(),
                    isLoading = false,
                    error = null
                )
            }
            return
        }

        // Get progress for all tests in user's opposition
        val params = GetAllTestsProgressUseCase.Params(
            clientId = userId,
            oppositionId = oppositionId
        )
        val progressResult = getAllTestsProgressUseCase(params)

                    progressResult.handleResult(
                        onSuccess = { progressList ->
                            // Load historical results for each test
                            loadHistoricalResultsForAll(user.id, progressList)
                        },
                        onError = { _, errorMessage ->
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
     * Load historical results for all tests in parallel
     */
    private fun loadHistoricalResultsForAll(clientId: String, progressList: List<TestProgress>) {
        launch {
            // Use coroutineScope to run all fetches in parallel
            val resultsByTest = coroutineScope {
                progressList.map { progress ->
                    // Launch async task for each test
                    async {
                        val params = GetHistoricalResultsUseCase.Params(
                            clientId = clientId,
                            physicalTestId = progress.testId
                        )
                        val result = getHistoricalResultsUseCase(params)

                        // Return pair of testId to results
                        progress.testId to result.getOrNull().orEmpty()
                    }
                }.awaitAll().toMap()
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

            // Find the test from allProgress list
            val selectedTest = state.value.allProgress.find { it.testId == testId }
            val testName = selectedTest?.testName ?: "Prueba"
            val measurementUnit = selectedTest?.measurementUnit ?: TestUnit.REPETITIONS
            val passingThreshold = selectedTest?.passingThreshold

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
                                testName = testName,
                                measurementUnit = measurementUnit,
                                currentValue = clientProgress.latestResult?.value ?: 0.0,
                                bestValue = clientProgress.statistics.bestValue,
                                totalAttempts = clientProgress.statistics.totalTests,
                                trend = clientProgress.statistics.trend,
                                passingThreshold = passingThreshold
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
