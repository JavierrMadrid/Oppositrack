package com.oppositrack.presentation.training.select

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * ViewModel for SelectTrainingType screen
 *
 * Shows two training type options:
 * - FREE: Self-managed training
 * - TEST_SIMULATION: Physical test simulation
 */
class SelectTrainingTypeViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase
) : BaseViewModel<SelectTrainingTypeState, SelectTrainingTypeEvent>() {

    override fun initialState() = SelectTrainingTypeState()

    init {
        loadUserInfo()
    }

    override fun onEvent(event: SelectTrainingTypeEvent) {
        when (event) {
            is SelectTrainingTypeEvent.SelectType -> {
                // Navigation is handled by the screen
            }
            SelectTrainingTypeEvent.Refresh -> loadUserInfo()
        }
    }

    private fun loadUserInfo() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        updateState {
                            copy(
                                hasOppositionConfigured = user.hasOppositionConfigured,
                                oppositionName = user.oppositionId?.let { "Oposición configurada" },
                                isLoading = false
                            )
                        }
                    } else {
                        updateState {
                            copy(
                                isLoading = false,
                                error = "Usuario no autenticado"
                            )
                        }
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al cargar información del usuario"
                        )
                    }
                }
            )
        }
    }
}

/**
 * State for SelectTrainingType screen
 */
data class SelectTrainingTypeState(
    val hasOppositionConfigured: Boolean = false,
    val oppositionName: String? = null,
    val isLoading: Boolean = true,
    val error: String? = null
) : UiState

/**
 * Events for SelectTrainingType screen
 */
sealed class SelectTrainingTypeEvent : UiEvent {
    data class SelectType(val type: TrainingType) : SelectTrainingTypeEvent()
    data object Refresh : SelectTrainingTypeEvent()
}
