package com.oppositrack.presentation.trainer.clientdetail

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.training.GetMyTrainingsUseCase
import com.oppositrack.presentation.home.TrainingStatsFilter
import kotlinx.datetime.*
import kotlin.time.Clock

/**
 * ViewModel that computes training/test stats for a specific client.
 * Used in [ClientDetailScreen] → Stats tab.
 */
class ClientTrainingStatsViewModel(
    private val clientId: String,
    private val getMyTrainingsUseCase: GetMyTrainingsUseCase
) : BaseViewModel<ClientTrainingStatsState, ClientTrainingStatsEvent>() {

    override fun initialState() = ClientTrainingStatsState()

    init { loadStats(TrainingStatsFilter.LAST_7_DAYS) }

    override fun onEvent(event: ClientTrainingStatsEvent) {
        when (event) {
            is ClientTrainingStatsEvent.ChangeFilter -> {
                updateState { copy(selectedFilter = event.filter, isLoading = true) }
                loadStats(event.filter)
            }
            is ClientTrainingStatsEvent.ChangeMonth -> {
                updateState { copy(selectedMonth = event.month, selectedFilter = TrainingStatsFilter.MONTHLY, isLoading = true) }
                loadStats(TrainingStatsFilter.MONTHLY)
            }
            is ClientTrainingStatsEvent.ChangeYear -> {
                updateState { copy(selectedYear = event.year, isLoading = true) }
                loadStats(state.value.selectedFilter)
            }
        }
    }

    private fun loadStats(filter: TrainingStatsFilter) {
        updateState { copy(isLoading = true) }
        launch {
            val params = GetMyTrainingsUseCase.Params(clientId = clientId, status = null)
            val result = getMyTrainingsUseCase(params)
            result.handleResult(
                onSuccess = { trainings ->
                    val today = Clock.System.now()
                        .toLocalDateTime(TimeZone.currentSystemDefault()).date
                    val typeCounts = calculateTypeStats(trainings, today, filter)
                    val testCounts = calculateTestStats(trainings, today, filter)
                    updateState {
                        copy(
                            trainingTypeCounts = typeCounts,
                            testTypeCounts = testCounts,
                            isLoading = false
                        )
                    }
                },
                onError = { _, _ -> updateState { copy(isLoading = false) } }
            )
        }
    }

    private fun filterByRange(
        trainings: List<Training>,
        today: LocalDate,
        filter: TrainingStatsFilter
    ): List<Training> {
        val currentState = state.value
        return when (filter) {
            TrainingStatsFilter.LAST_7_DAYS -> {
                val from = today.minus(6, DateTimeUnit.DAY)
                trainings.filter { t ->
                    val d = t.scheduledDate.toLocalDateTime(TimeZone.currentSystemDefault()).date
                    d >= from && d <= today && t.status == TrainingStatus.COMPLETED
                }
            }
            TrainingStatsFilter.MONTHLY -> {
                val month = currentState.selectedMonth
                val year = currentState.selectedYear
                trainings.filter { t ->
                    val d = t.scheduledDate.toLocalDateTime(TimeZone.currentSystemDefault()).date
                    d.month.number == month && d.year == year && t.status == TrainingStatus.COMPLETED
                }
            }
            TrainingStatsFilter.YEARLY -> {
                val year = currentState.selectedYear
                trainings.filter { t ->
                    val d = t.scheduledDate.toLocalDateTime(TimeZone.currentSystemDefault()).date
                    d.year == year && t.status == TrainingStatus.COMPLETED
                }
            }
        }
    }

    private fun calculateTypeStats(
        trainings: List<Training>,
        today: LocalDate,
        filter: TrainingStatsFilter
    ): Map<TrainingType, Int> =
        filterByRange(trainings, today, filter)
            .filter { it.trainingType != TrainingType.NOTE }
            .groupBy { it.trainingType }
            .mapValues { (_, list) -> list.size }

    private fun calculateTestStats(
        trainings: List<Training>,
        today: LocalDate,
        filter: TrainingStatsFilter
    ): Map<String, Int> =
        filterByRange(trainings, today, filter)
            .filter { it.trainingType == TrainingType.TEST_SIMULATION }
            .groupBy { it.title }
            .mapValues { (_, list) -> list.size }
}

data class ClientTrainingStatsState(
    val selectedFilter: TrainingStatsFilter = TrainingStatsFilter.LAST_7_DAYS,
    val selectedMonth: Int = Clock.System.now()
        .toLocalDateTime(TimeZone.currentSystemDefault()).month.number,
    val selectedYear: Int = Clock.System.now()
        .toLocalDateTime(TimeZone.currentSystemDefault()).year,
    val isLoading: Boolean = true,
    val trainingTypeCounts: Map<TrainingType, Int> = emptyMap(),
    val testTypeCounts: Map<String, Int> = emptyMap()
) : UiState {
    val totalTrainingCount: Int get() = trainingTypeCounts.values.sum()
    val totalTestCount: Int     get() = testTypeCounts.values.sum()
}

sealed class ClientTrainingStatsEvent : UiEvent {
    data class ChangeFilter(val filter: TrainingStatsFilter) : ClientTrainingStatsEvent()
    data class ChangeMonth(val month: Int) : ClientTrainingStatsEvent()
    data class ChangeYear(val year: Int) : ClientTrainingStatsEvent()
}
