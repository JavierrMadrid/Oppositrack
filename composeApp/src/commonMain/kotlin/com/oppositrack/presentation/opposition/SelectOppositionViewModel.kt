package com.oppositrack.presentation.opposition

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.opposition.GetAllOppositionsUseCase
import com.oppositrack.domain.usecase.opposition.GetPhysicalTestsForOppositionUseCase
import com.oppositrack.domain.usecase.user.UpdateUserOppositionUseCase

/**
 * ViewModel for SelectOppositionScreen
 *
 * Allows CLIENT users to:
 * - Browse all available oppositions
 * - View physical tests for selected opposition
 * - Confirm selection to save to user profile
 */
class SelectOppositionViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getAllOppositionsUseCase: GetAllOppositionsUseCase,
    private val getPhysicalTestsForOppositionUseCase: GetPhysicalTestsForOppositionUseCase,
    private val updateUserOppositionUseCase: UpdateUserOppositionUseCase
) : BaseViewModel<SelectOppositionState, SelectOppositionEvent>() {

    override fun initialState() = SelectOppositionState()

    init {
        loadData()
    }

    override fun onEvent(event: SelectOppositionEvent) {
        when (event) {
            is SelectOppositionEvent.SelectOpposition -> selectOpposition(event.opposition)
            is SelectOppositionEvent.ConfirmSelection -> confirmSelection()
            is SelectOppositionEvent.Refresh -> loadData()
        }
    }

    /**
     * Load current user and all available oppositions
     */
    private fun loadData() {
        launch {
            updateState { copy(isLoading = true, error = null) }

            // Get current user
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { currentUser ->
                    if (currentUser == null) {
                        updateState {
                            copy(
                                isLoading = false,
                                error = "Usuario no autenticado"
                            )
                        }
                        return@handleResult
                    }

                    updateState { copy(currentUserId = currentUser.id) }

                    // Get all oppositions
                    val oppositionsResult = getAllOppositionsUseCase(Unit)
                    oppositionsResult.handleResult(
                        onSuccess = { oppositions ->
                            // currentUser ya contiene datos frescos desde UserRepository
                            // Find current opposition if user has one
                            val currentOpposition = currentUser.oppositionId?.let { oppositionId ->
                                oppositions.find { it.id == oppositionId }
                            }

                            updateState {
                                copy(
                                    oppositions = oppositions,
                                    selectedOpposition = currentOpposition,
                                    isLoading = false,
                                    error = null
                                )
                            }

                            // If user already has opposition, load its tests
                            if (currentOpposition != null) {
                                loadPhysicalTestsForOppositionSync(currentOpposition.id)
                            }
                        },
                        onError = { _, errorMessage ->
                            updateState {
                                copy(
                                    isLoading = false,
                                    error = errorMessage ?: "Error al cargar oposiciones"
                                )
                            }
                        }
                    )
                },
                onError = { _, errorMessage ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = errorMessage ?: "Error al obtener usuario"
                        )
                    }
                }
            )
        }
    }

    /**
     * Select an opposition and load its physical tests
     */
    private fun selectOpposition(opposition: Opposition) {
        updateState {
            copy(
                selectedOpposition = opposition,
                physicalTests = emptyList(), // Clear previous tests
                isLoadingTests = true
            )
        }

        launch {
            loadPhysicalTestsForOppositionSync(opposition.id)
        }
    }

    /**
     * Load physical tests for an opposition ID (synchronously within a coroutine)
     */
    private suspend fun loadPhysicalTestsForOppositionSync(oppositionId: String) {
        updateState { copy(isLoadingTests = true) }

        // Load physical tests for the selected opposition
        val testsResult = getPhysicalTestsForOppositionUseCase(oppositionId)

        testsResult.handleResult(
            onSuccess = { tests ->
                updateState {
                    copy(
                        physicalTests = tests,
                        isLoadingTests = false
                    )
                }
            },
            onError = { _, errorMessage ->
                updateState {
                    copy(
                        isLoadingTests = false,
                        error = errorMessage ?: "Error al cargar pruebas físicas"
                    )
                }
            }
        )
    }

    /**
     * Confirm the selected opposition and save to user profile
     */
    private fun confirmSelection() {
        val selectedOpposition = state.value.selectedOpposition
        val userId = state.value.currentUserId

        if (selectedOpposition == null) {
            updateState { copy(error = "Debes seleccionar una oposición") }
            return
        }

        if (userId.isBlank()) {
            updateState { copy(error = "Usuario no identificado") }
            return
        }

        launch {
            updateState { copy(isSaving = true, error = null) }

            val params = UpdateUserOppositionUseCase.Params(
                userId = userId,
                oppositionId = selectedOpposition.id
            )

            val result = updateUserOppositionUseCase(params)
            result.handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            isSaving = false,
                            selectionConfirmed = true
                        )
                    }
                },
                onError = { _, errorMessage ->
                    updateState {
                        copy(
                            isSaving = false,
                            error = errorMessage ?: "Error al guardar oposición"
                        )
                    }
                }
            )
        }
    }
}

/**
 * State for SelectOppositionScreen
 */
data class SelectOppositionState(
    val currentUserId: String = "",
    val oppositions: List<Opposition> = emptyList(),
    val selectedOpposition: Opposition? = null,
    val physicalTests: List<PhysicalTest> = emptyList(),
    val isLoading: Boolean = true,
    val isLoadingTests: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val selectionConfirmed: Boolean = false
) : UiState {
    val canConfirm: Boolean
        get() = selectedOpposition != null && !isSaving

    val hasOppositions: Boolean
        get() = oppositions.isNotEmpty()
}

/**
 * Events for SelectOppositionScreen
 */
sealed class SelectOppositionEvent : UiEvent {
    data class SelectOpposition(val opposition: Opposition) : SelectOppositionEvent()
    data object ConfirmSelection : SelectOppositionEvent()
    data object Refresh : SelectOppositionEvent()
}
