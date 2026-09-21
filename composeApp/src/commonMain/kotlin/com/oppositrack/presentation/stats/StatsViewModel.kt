package com.oppositrack.presentation.stats

import com.oppositrack.domain.model.TestProgress
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.ProgressTrend
import com.oppositrack.domain.usecase.progress.GetHistoricalResultsUseCase
import com.oppositrack.domain.usecase.progress.GetAllTestsProgressUseCase
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.user.GetUserByIdUseCase
import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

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
    private val getHistoricalResultsUseCase: GetHistoricalResultsUseCase,
    private val getUserByIdUseCase: GetUserByIdUseCase,
    private val clientId: String? = null
) : BaseViewModel<StatsState, StatsEvent>() {

    override fun initialState() = StatsState(clientId = clientId)

    init {
        loadProgress()
    }

    override fun onEvent(event: StatsEvent) {
        when (event) {
            is StatsEvent.Refresh -> loadProgress()
            is StatsEvent.SelectTest -> selectTest(event.testId)
            is StatsEvent.ClearFilter -> clearFilter()
            is StatsEvent.ChangeChartFilter -> updateState { copy(chartFilter = event.filter) }
            is StatsEvent.ChangeChartMonth -> updateState { copy(selectedMonth = event.month) }
            is StatsEvent.ChangeChartYear -> updateState { copy(selectedYear = event.year) }
            is StatsEvent.ViewTestDetail -> { /* Navigation handled by screen */ }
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
                    error = null,
                    noOppositionConfigured = true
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
                loadHistoricalResultsForAll(userId, progressList)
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
        // Find the test from allProgress list
        val selectedTest = state.value.allProgress.find { it.testId == testId }

        if (selectedTest != null) {
            // Get historical results for this test from cached data
            val historicalResults = state.value.resultsByTestId[testId].orEmpty()

            updateState {
                copy(
                    selectedTestId = testId,
                    selectedTestProgress = selectedTest,
                    historicalResults = historicalResults,
                    isLoading = false
                )
            }
        } else {
            updateState {
                copy(
                    selectedTestId = null,
                    error = "Test no encontrado"
                )
            }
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
enum class StatsChartFilter { LAST_7_DAYS, MONTH, YEAR }

data class StatsState(
    val clientId: String? = null,
    val allProgress: List<TestProgress> = emptyList(),
    val selectedTestId: String? = null,
    val selectedTestProgress: TestProgress? = null,
    val historicalResults: List<TestResult> = emptyList(),
    val resultsByTestId: Map<String, List<TestResult>> = emptyMap(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val noOppositionConfigured: Boolean = false,
    val chartFilter: StatsChartFilter = StatsChartFilter.LAST_7_DAYS,
    val selectedMonth: Int = Clock.System.now()
        .toLocalDateTime(TimeZone.currentSystemDefault()).month.number,
    val selectedYear: Int = Clock.System.now()
        .toLocalDateTime(TimeZone.currentSystemDefault()).year,
) : UiState {
    /**
     * Filter historical results by selected test.
     * When no test selected, returns all results from all tests sorted by date.
     */
    val filteredResults: List<TestResult>
        get() = if (selectedTestId != null) {
            historicalResults
                .filter { it.physicalTestId == selectedTestId }
                .sortedByDescending { it.recordedDate }
        } else {
            resultsByTestId.values.flatten().sortedByDescending { it.recordedDate }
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
    data class ChangeChartFilter(val filter: StatsChartFilter) : StatsEvent()
    data class ChangeChartMonth(val month: Int) : StatsEvent()
    data class ChangeChartYear(val year: Int) : StatsEvent()
    data class ViewTestDetail(val testId: String) : StatsEvent()
}
