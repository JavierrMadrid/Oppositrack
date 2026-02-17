package com.oppositrack.presentation.trainings

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.GetMyTrainingsUseCase
import com.oppositrack.domain.usecase.training.CompleteTrainingUseCase

/**
 * ViewModel for TrainingsListScreen
 * Manages the list of trainings for a client with filtering by status
 */
class TrainingsListViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getMyTrainingsUseCase: GetMyTrainingsUseCase,
    private val completeTrainingUseCase: CompleteTrainingUseCase
) : BaseViewModel<TrainingsListState, TrainingsListEvent>() {

    init {
        loadTrainings()
    }

    override fun initialState(): TrainingsListState {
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
        updateState { copy(isLoading = !isRefreshing, isRefreshing = false) }

        launch {
            // First, get current user to obtain clientId
            val currentUserResult = getCurrentUserUseCase()
            currentUserResult.handleResult(
                onSuccess = { user ->
                    if (user == null) {
                        updateState {
                            copy(
                                isLoading = false,
                                error = "Usuario no encontrado"
                            )
                        }
                        return@handleResult
                    }

                    // Now load trainings for this client
                    launch {
                        val result = getMyTrainingsUseCase(
                            GetMyTrainingsUseCase.Params(
                                clientId = user.id,
                                status = null // Load all statuses, we filter locally
                            )
                        )
                        result.handleResult(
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
                            onError = { _, message ->
                                updateState {
                                    copy(
                                        isLoading = false,
                                        error = message ?: "Error al cargar entrenamientos"
                                    )
                                }
                            }
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al obtener usuario actual"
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
        updateState { copy(isLoading = true) }

        launch {
            val result = completeTrainingUseCase(
                CompleteTrainingUseCase.Params(trainingId = trainingId)
            )
            result.handleResult(
                onSuccess = {
                    // Reload trainings to reflect changes
                    loadTrainings()
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al completar entrenamiento"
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
) : UiState

/**
 * Events for TrainingsListScreen
 */
sealed interface TrainingsListEvent : UiEvent {
    data class FilterByStatus(val status: TrainingStatus) : TrainingsListEvent
    data object Refresh : TrainingsListEvent
    data class CompleteTraining(val trainingId: String) : TrainingsListEvent
    data object ClearError : TrainingsListEvent
}
