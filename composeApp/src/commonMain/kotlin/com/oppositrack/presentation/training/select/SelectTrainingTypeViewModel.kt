package com.oppositrack.presentation.training.select

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.repository.UserRepository
import kotlinx.coroutines.flow.collectLatest

/**
 * ViewModel for SelectTrainingType screen
 *
 * Shows two training type options:
 * - FREE: Self-managed training
 * - TEST_SIMULATION: Physical test simulation
 *
 * Observa cambios de usuario de forma reactiva para actualizar automáticamente
 * cuando el usuario configure su oposición.
 */
class SelectTrainingTypeViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val userRepository: UserRepository
) : BaseViewModel<SelectTrainingTypeState, SelectTrainingTypeEvent>() {

    override fun initialState() = SelectTrainingTypeState()

    init {
        loadUserInfo()
        observeUserChanges()
    }

    override fun onEvent(event: SelectTrainingTypeEvent) {
        when (event) {
            is SelectTrainingTypeEvent.SelectType -> {
                // Navigation is handled by the screen
            }
            SelectTrainingTypeEvent.Refresh -> loadUserInfo()
        }
    }

    /**
     * Observa cambios en el usuario de forma reactiva
     * Se actualiza automáticamente cuando el usuario configura su oposición
     */
    private fun observeUserChanges() {
        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        // Observar cambios reactivos del usuario
                        userRepository.observeUserProfile(user.id).collectLatest { result ->
                            result.handleResult(
                                onSuccess = { updatedUser ->
                                    // Verificar si hasOppositionConfigured es verdadero
                                    val hasOpposition = updatedUser.hasOppositionConfigured && updatedUser.oppositionId != null
                                    updateState {
                                        copy(
                                            hasOppositionConfigured = hasOpposition,
                                            oppositionName = if (hasOpposition) "Oposición configurada" else null
                                        )
                                    }
                                },
                                onError = { _, _ ->
                                    // Ignorar errores de observación
                                }
                            )
                        }
                    }
                },
                onError = { _, _ ->
                    // Error manejado en loadUserInfo
                }
            )
        }
    }

    private fun loadUserInfo() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            // GetCurrentUserUseCase ahora devuelve datos frescos desde UserRepository
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        // Verificar si hasOppositionConfigured es verdadero
                        val hasOpposition = user.hasOppositionConfigured && user.oppositionId != null
                        updateState {
                            copy(
                                hasOppositionConfigured = hasOpposition,
                                oppositionName = if (hasOpposition) "Oposición configurada" else null,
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
