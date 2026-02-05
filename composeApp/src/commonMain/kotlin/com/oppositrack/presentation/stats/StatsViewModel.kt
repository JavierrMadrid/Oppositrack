package com.oppositrack.presentation.stats

import com.oppositrack.domain.model.TestProgress
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.ProgressTrend
import com.oppositrack.domain.usecase.progress.GetMyProgressUseCase
import com.oppositrack.domain.usecase.progress.GetProgressForTestUseCase
import com.oppositrack.domain.usecase.progress.GetHistoricalResultsUseCase
import com.oppositrack.presentation.base.BaseViewModel
import com.oppositrack.presentation.base.UiEvent
import com.oppositrack.presentation.base.UiState
import kotlinx.coroutines.launch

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
 * - GetMyProgressUseCase: Overall progress for all tests
 * - GetProgressForTestUseCase: Detailed progress for specific test
 * - GetHistoricalResultsUseCase: Historical test results
 */
class StatsViewModel(
    private val getMyProgressUseCase: GetMyProgressUseCase,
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
     */
    private fun loadProgress() {
        viewModelScope.launch {
            updateState { copy(isLoading = true, error = null) }

            val progressResult = getMyProgressUseCase()
            progressResult.handleResult(
                onSuccess = { progressList ->
                    updateState {
                        copy(
                            allProgress = progressList,
                            isLoading = false,
                            error = null
                        )
                    }

                    // Load historical results
                    loadHistoricalResults()
                },
                onError = { errorMessage ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = errorMessage
                        )
                    }
                }
            )
        }
    }

    /**
     * Load historical results for all tests
     */
    private fun loadHistoricalResults() {
        viewModelScope.launch {
            val resultsResult = getHistoricalResultsUseCase()
            resultsResult.handleResult(
                onSuccess = { results ->
                    updateState {
                        copy(historicalResults = results)
                    }
                },
                onError = { errorMessage ->
                    // Don't override main error, just log
                    println("Error loading historical results: $errorMessage")
                }
            )
        }
    }

    /**
     * Select a specific test to view detailed progress
     */
    private fun selectTest(testId: String) {
        viewModelScope.launch {
            updateState { copy(selectedTestId = testId, isLoading = true) }

            val result = getProgressForTestUseCase(GetProgressForTestUseCase.Params(testId))
            result.handleResult(
                onSuccess = { testProgress ->
                    updateState {
                        copy(
                            selectedTestProgress = testProgress,
                            isLoading = false
                        )
                    }
                },
                onError = { errorMessage ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = errorMessage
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
    val isLoading: Boolean = true,
    val error: String? = null
) : UiState {
    /**
     * Filtered historical results based on selected test
     */
    val filteredResults: List<TestResult>
        get() = if (selectedTestId != null) {
            historicalResults.filter { it.testId == selectedTestId }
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
