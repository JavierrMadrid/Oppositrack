package com.oppositrack.presentation.trainer.clientdetail

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.training.GetMyTrainingsUseCase
import com.oppositrack.presentation.home.TrainingStatsFilter
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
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

    init { loadStats(TrainingStatsFilter.WEEKLY) }

    override fun onEvent(event: ClientTrainingStatsEvent) {
        when (event) {
            is ClientTrainingStatsEvent.ChangeFilter -> {
                updateState { copy(selectedFilter = event.filter) }
                loadStats(event.filter)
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
        val from = when (filter) {
            TrainingStatsFilter.WEEKLY ->
                today.minus(today.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
            TrainingStatsFilter.MONTHLY -> LocalDate(today.year, today.month, 1)
            TrainingStatsFilter.YEARLY  -> LocalDate(today.year, 1, 1)
        }
        return trainings.filter { t ->
            val d = t.scheduledDate.toLocalDateTime(TimeZone.currentSystemDefault()).date
            d >= from && d <= today && t.status == TrainingStatus.COMPLETED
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
    val selectedFilter: TrainingStatsFilter = TrainingStatsFilter.WEEKLY,
    val isLoading: Boolean = true,
    val trainingTypeCounts: Map<TrainingType, Int> = emptyMap(),
    val testTypeCounts: Map<String, Int> = emptyMap()
) : UiState {
    val totalTrainingCount: Int get() = trainingTypeCounts.values.sum()
    val totalTestCount: Int     get() = testTypeCounts.values.sum()
}

sealed class ClientTrainingStatsEvent : UiEvent {
    data class ChangeFilter(val filter: TrainingStatsFilter) : ClientTrainingStatsEvent()
}

