package com.oppositrack.presentation.trainer

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.User
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.user.GetUserByIdUseCase

/**
 * ViewModel for TrainerInfo screen
 * Loads and displays trainer information for clients
 */
class TrainerInfoViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getUserByIdUseCase: GetUserByIdUseCase
) : BaseViewModel<TrainerInfoState, TrainerInfoEvent>() {

    override fun initialState() = TrainerInfoState()

    init {
        loadTrainerInfo()
    }

    override fun onEvent(event: TrainerInfoEvent) {
        when (event) {
            TrainerInfoEvent.Refresh -> loadTrainerInfo()
        }
    }

    private fun loadTrainerInfo() {
        updateState { copy(isLoading = true, error = null) }

        launch {
            // Get current user (client)
            val currentUserResult = getCurrentUserUseCase()
            currentUserResult.handleResult(
                onSuccess = { client ->
                    if (client == null) {
                        updateState {
                            copy(
                                isLoading = false,
                                error = "Usuario no autenticado"
                            )
                        }
                        return@handleResult
                    }

                    if (client.trainerId == null) {
                        updateState {
                            copy(
                                isLoading = false,
                                error = "No tienes un entrenador asignado"
                            )
                        }
                        return@handleResult
                    }

                    // Get trainer info
                    val trainerResult = getUserByIdUseCase(client.trainerId)
                    trainerResult.handleResult(
                        onSuccess = { trainer ->
                            updateState {
                                copy(
                                    trainer = trainer,
                                    clientName = client.name,
                                    clientEmail = client.email,
                                    isLoading = false,
                                    error = null
                                )
                            }
                        },
                        onError = { _, message ->
                            updateState {
                                copy(
                                    isLoading = false,
                                    error = message ?: "Error al cargar información del entrenador"
                                )
                            }
                        }
                    )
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
}

/**
 * State for TrainerInfo screen
 */
data class TrainerInfoState(
    val trainer: User? = null,
    val clientName: String = "",
    val clientEmail: String = "",
    val isLoading: Boolean = true,
    val error: String? = null
) : UiState

/**
 * Events for TrainerInfo screen
 */
sealed class TrainerInfoEvent : UiEvent {
    data object Refresh : TrainerInfoEvent()
}
