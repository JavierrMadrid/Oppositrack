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
 * ViewModel that calculates training type stats for a specific client.
 * Used in the InfoTab of ClientDetailScreen to show the two donut charts.
 */
class ClientStatsViewModel(
    private val clientId: String,
    private val getMyTrainingsUseCase: GetMyTrainingsUseCase
) : BaseViewModel<ClientStatsState, ClientStatsEvent>() {

    override fun initialState() = ClientStatsState()

    init {
        loadStats(TrainingStatsFilter.WEEKLY)
    }

    override fun onEvent(event: ClientStatsEvent) {
        when (event) {
            is ClientStatsEvent.ChangeFilter -> {
                updateState { copy(selectedFilter = event.filter, isLoading = true) }
                loadStats(event.filter)
            }
        }
    }

    private fun loadStats(filter: TrainingStatsFilter) {
        launch {
            updateState { copy(isLoading = true) }
            val params = GetMyTrainingsUseCase.Params(clientId = clientId, status = null)
            val result = getMyTrainingsUseCase(params)
            result.handleResult(
                onSuccess = { trainings ->
                    val today = Clock.System.now()
                        .toLocalDateTime(TimeZone.currentSystemDefault()).date
                    val typeStats = calculateTrainingTypeStats(trainings, today, filter)
                    val testStats = calculateTestTypeStats(trainings, today, filter)
                    updateState {
                        copy(
                            trainingTypeCounts = typeStats,
                            testTypeCounts = testStats,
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
        val from = when (filter) {
            TrainingStatsFilter.WEEKLY ->
                today.minus(today.dayOfWeek.ordinal, DateTimeUnit.DAY)
            TrainingStatsFilter.MONTHLY -> LocalDate(today.year, today.month, 1)
            TrainingStatsFilter.YEARLY  -> LocalDate(today.year, 1, 1)
        }
        return trainings.filter { t ->
            val date = t.scheduledDate.toLocalDateTime(TimeZone.currentSystemDefault()).date
            date in from..today && t.status == TrainingStatus.COMPLETED
        }
    }

    private fun calculateTrainingTypeStats(
        trainings: List<Training>,
        today: LocalDate,
        filter: TrainingStatsFilter
    ): Map<TrainingType, Int> =
        filterByRange(trainings, today, filter)
            .filter { it.trainingType != TrainingType.NOTE }
            .groupBy { it.trainingType }
            .mapValues { (_, list) -> list.size }

    private fun calculateTestTypeStats(
        trainings: List<Training>,
        today: LocalDate,
        filter: TrainingStatsFilter
    ): Map<String, Int> =
        filterByRange(trainings, today, filter)
            .filter { it.trainingType == TrainingType.TEST_SIMULATION }
            .groupBy { it.title }
            .mapValues { (_, list) -> list.size }
}

data class ClientStatsState(
    val trainingTypeCounts: Map<TrainingType, Int> = emptyMap(),
    val testTypeCounts: Map<String, Int> = emptyMap(),
    val selectedFilter: TrainingStatsFilter = TrainingStatsFilter.WEEKLY,
    val isLoading: Boolean = true
) : UiState {
    val totalTrainingCount: Int get() = trainingTypeCounts.values.sum()
    val totalTestCount: Int get() = testTypeCounts.values.sum()
}

sealed class ClientStatsEvent : UiEvent {
    data class ChangeFilter(val filter: TrainingStatsFilter) : ClientStatsEvent()
}

