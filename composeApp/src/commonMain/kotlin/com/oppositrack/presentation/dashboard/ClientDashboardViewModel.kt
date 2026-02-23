package com.oppositrack.presentation.dashboard

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.LoadingState
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.ClientProgress
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.progress.GetMyProgressUseCase
import com.oppositrack.domain.usecase.training.GetMyTrainingsUseCase

/**
 * ViewModel for Client Dashboard screen following MVI pattern
 * Shows upcoming trainings, overall progress, and quick actions
 */
class ClientDashboardViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getMyTrainingsUseCase: GetMyTrainingsUseCase,
    private val getMyProgressUseCase: GetMyProgressUseCase
) : BaseViewModel<ClientDashboardState, ClientDashboardEvent>() {

    override fun initialState() = ClientDashboardState()

    init {
        loadDashboardData()
    }

    override fun onEvent(event: ClientDashboardEvent) {
        when (event) {
            is ClientDashboardEvent.Refresh -> loadDashboardData()
            is ClientDashboardEvent.NavigateToTrainingDetail -> {
                // Navigation will be handled by the Screen
            }
            is ClientDashboardEvent.NavigateToTrainingsList -> {
                // Navigation will be handled by the Screen
            }
            is ClientDashboardEvent.NavigateToProgress -> {
                // Navigation will be handled by the Screen
            }
            is ClientDashboardEvent.NavigateToRecordResult -> {
                // Navigation will be handled by the Screen
            }
        }
    }

    private fun loadDashboardData() {
        updateState { copy(isRefreshing = true) }

        launch {
            // Get current user
            val currentUserResult = getCurrentUserUseCase()
            currentUserResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        updateState { copy(userId = user.id, userName = user.name) }

                        // Load upcoming trainings
                        loadUpcomingTrainings(user.id)

                        // Load progress (if user has an opposition set)
                        // For now, we'll skip this if no opposition is configured
                        // TODO: Add opposition selection in profile
                    } else {
                        updateState {
                            copy(
                                isRefreshing = false,
                                upcomingTrainings = upcomingTrainings.copy(
                                    isLoading = false,
                                    error = "No se pudo obtener el usuario actual"
                                )
                            )
                        }
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isRefreshing = false,
                            upcomingTrainings = upcomingTrainings.copy(
                                isLoading = false,
                                error = message ?: "Error al cargar datos del usuario"
                            )
                        )
                    }
                }
            )
        }
    }

    private suspend fun loadUpcomingTrainings(userId: String) {
        updateState {
            copy(upcomingTrainings = upcomingTrainings.copy(isLoading = true))
        }

        getMyTrainingsUseCase(
            GetMyTrainingsUseCase.Params(
                clientId = userId,
                status = TrainingStatus.SCHEDULED
            )
        ).handleResult(
            onSuccess = { trainings ->
                // Exclude NOTE-type entries — notes are calendar annotations, not trainings
                val nonNoteTrainings = trainings.filter { it.trainingType != TrainingType.NOTE }
                updateState {
                    copy(
                        isRefreshing = false,
                        upcomingTrainings = LoadingState(
                            isLoading = false,
                            data = nonNoteTrainings.take(5)
                        )
                    )
                }
            },
            onError = { _, message ->
                updateState {
                    copy(
                        isRefreshing = false,
                        upcomingTrainings = LoadingState(
                            isLoading = false,
                            error = message ?: "Error al cargar entrenamientos"
                        )
                    )
                }
            }
        )
    }

    private suspend fun loadProgress(userId: String, oppositionTypeId: String) {
        updateState {
            copy(progress = progress.copy(isLoading = true))
        }

        getMyProgressUseCase(
            GetMyProgressUseCase.Params(
                clientId = userId,
                oppositionTypeId = oppositionTypeId
            )
        ).handleResult(
            onSuccess = { progressData ->
                updateState {
                    copy(
                        progress = LoadingState(
                            isLoading = false,
                            data = progressData
                        )
                    )
                }
            },
            onError = { _, message ->
                updateState {
                    copy(
                        progress = LoadingState(
                            isLoading = false,
                            error = message ?: "Error al cargar progreso"
                        )
                    )
                }
            }
        )
    }
}

/**
 * UI State for Client Dashboard screen
 */
data class ClientDashboardState(
    val userId: String = "",
    val userName: String = "",
    val isRefreshing: Boolean = false,
    val upcomingTrainings: LoadingState<List<Training>> = LoadingState(),
    val progress: LoadingState<ClientProgress> = LoadingState()
) : UiState {
    val hasUpcomingTrainings: Boolean
        get() = upcomingTrainings.hasData && !upcomingTrainings.data.isNullOrEmpty()

    val hasProgress: Boolean
        get() = progress.hasData
}

/**
 * User events/intents for Client Dashboard screen
 */
sealed class ClientDashboardEvent : UiEvent {
    data object Refresh : ClientDashboardEvent()
    data class NavigateToTrainingDetail(val trainingId: String) : ClientDashboardEvent()
    data object NavigateToTrainingsList : ClientDashboardEvent()
    data object NavigateToProgress : ClientDashboardEvent()
    data object NavigateToRecordResult : ClientDashboardEvent()
}
