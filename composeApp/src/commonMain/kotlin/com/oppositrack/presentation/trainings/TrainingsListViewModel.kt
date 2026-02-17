package com.oppositrack.presentation.trainings

import androidx.lifecycle.viewModelScope
import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.usecase.training.GetMyTrainingsUseCase
import com.oppositrack.domain.usecase.training.CompleteTrainingUseCase
import kotlinx.coroutines.launch

/**
 * ViewModel for TrainingsListScreen
 * Manages the list of trainings for a client with filtering by status
 */
class TrainingsListViewModel(
    private val getMyTrainingsUseCase: GetMyTrainingsUseCase,
    private val completeTrainingUseCase: CompleteTrainingUseCase
) : BaseViewModel<TrainingsListState, TrainingsListEvent>() {

    init {
        loadTrainings()
    }

    override fun createInitialState(): TrainingsListState {
        return TrainingsListState(
            allTrainings = emptyList(),
            filteredTrainings = emptyList(),
            selectedFilter = TrainingStatus.SCHEDULED,
            isLoading = true,
            error = null,
            isRefreshing = false
        )
    }

    override fun onEvent(event: TrainingsListEvent) {
        when (event) {
            is TrainingsListEvent.FilterByStatus -> filterByStatus(event.status)
            is TrainingsListEvent.Refresh -> loadTrainings()
            is TrainingsListEvent.CompleteTraining -> completeTraining(event.trainingId)
            is TrainingsListEvent.ClearError -> {
                updateState { copy(error = null) }
            }
        }
    }

    private fun loadTrainings() {
        viewModelScope.launch {
            updateState { copy(isLoading = !isRefreshing, isRefreshing = false) }

            getMyTrainingsUseCase().fold(
                onSuccess = { trainings ->
                    updateState {
                        copy(
                            allTrainings = trainings,
                            filteredTrainings = filterTrainingsByStatus(trainings, selectedFilter),
                            isLoading = false,
                            error = null
                        )
                    }
                },
                onFailure = { error ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = error.message ?: "Error al cargar entrenamientos"
                        )
                    }
                }
            )
        }
    }

    private fun filterByStatus(status: TrainingStatus) {
        updateState {
            copy(
                selectedFilter = status,
                filteredTrainings = filterTrainingsByStatus(allTrainings, status)
            )
        }
    }

    private fun filterTrainingsByStatus(
        trainings: List<Training>,
        status: TrainingStatus
    ): List<Training> {
        return trainings.filter { it.status == status }
            .sortedByDescending { it.scheduledDate }
    }

    private fun completeTraining(trainingId: String) {
        viewModelScope.launch {
            updateState { copy(isLoading = true) }

            completeTrainingUseCase(trainingId).fold(
                onSuccess = {
                    // Reload trainings to reflect changes
                    loadTrainings()
                },
                onFailure = { error ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = error.message ?: "Error al completar entrenamiento"
                        )
                    }
                }
            )
        }
    }
}

/**
 * State for TrainingsListScreen
 */
data class TrainingsListState(
    val allTrainings: List<Training>,
    val filteredTrainings: List<Training>,
    val selectedFilter: TrainingStatus,
    val isLoading: Boolean,
    val error: String?,
    val isRefreshing: Boolean
)

/**
 * Events for TrainingsListScreen
 */
sealed interface TrainingsListEvent {
    data class FilterByStatus(val status: TrainingStatus) : TrainingsListEvent
    data object Refresh : TrainingsListEvent
    data class CompleteTraining(val trainingId: String) : TrainingsListEvent
    data object ClearError : TrainingsListEvent
}
