package com.oppositrack.presentation.history

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * ViewModel for paginated result history screen (client or trainer view).
 *
 * If clientId is provided, shows results for that client (trainer view).
 * Otherwise loads current user's results.
 */
class ResultHistoryViewModel(
    private val clientId: String?,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val testResultRepository: TestResultRepository,
    private val oppositionRepository: OppositionRepository
) : BaseViewModel<ResultHistoryState, ResultHistoryEvent>() {

    companion object {
        private const val PAGE_SIZE = 10
    }

    override fun initialState() = ResultHistoryState()

    init {
        loadData()
    }

    override fun onEvent(event: ResultHistoryEvent) {
        when (event) {
            is ResultHistoryEvent.LoadMore -> loadMore()
            is ResultHistoryEvent.FilterByTest -> updateState {
                copy(selectedTestId = event.testId, currentPage = 1).paginate()
            }
            ResultHistoryEvent.Refresh -> loadData()
        }
    }

    private fun loadData() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            val targetId: String? = if (clientId != null) {
                clientId
            } else {
                val userResult = getCurrentUserUseCase()
                if (userResult is Result.Success) userResult.data?.id else null
            }

            if (targetId == null) {
                updateState { copy(isLoading = false, error = "Usuario no autenticado") }
                return@launch
            }

            val result = testResultRepository.getTestResultsForClient(targetId)
            result.handleResult(
                onSuccess = { results ->
                    val sorted = results.sortedByDescending { it.recordedDate }

                    // Batch-fetch test names to display in filter chips
                    val testIds = sorted.map { it.physicalTestId }.distinct()
                    val testNamesResult = oppositionRepository.getPhysicalTestsByIds(testIds)
                    val testNames = if (testNamesResult is Result.Success) {
                        testNamesResult.data.mapValues { (_, test) -> test.name }
                    } else emptyMap()

                    updateState {
                        copy(
                            allResults = sorted,
                            testNames = testNames,
                            isLoading = false
                        ).paginate()
                    }
                },
                onError = { _, message ->
                    updateState { copy(isLoading = false, error = message ?: "Error al cargar resultados") }
                }
            )
        }
    }

    private fun loadMore() {
        if (state.value.hasMorePages) {
            updateState { copy(currentPage = currentPage + 1).paginate() }
        }
    }
}

private fun ResultHistoryState.paginate(): ResultHistoryState {
    val filtered = if (selectedTestId != null) {
        allResults.filter { it.physicalTestId == selectedTestId }
    } else allResults
    val displayed = filtered.take(currentPage * 10)
    return copy(
        filteredResults = filtered,
        displayedResults = displayed,
        hasMorePages = displayed.size < filtered.size
    )
}

data class ResultHistoryState(
    val allResults: List<TestResult> = emptyList(),
    val filteredResults: List<TestResult> = emptyList(),
    val displayedResults: List<TestResult> = emptyList(),
    val selectedTestId: String? = null,
    val testNames: Map<String, String> = emptyMap(),   // physicalTestId → display name
    val currentPage: Int = 1,
    val hasMorePages: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null
) : UiState

sealed class ResultHistoryEvent : UiEvent {
    data object LoadMore : ResultHistoryEvent()
    data object Refresh : ResultHistoryEvent()
    data class FilterByTest(val testId: String?) : ResultHistoryEvent()
}
