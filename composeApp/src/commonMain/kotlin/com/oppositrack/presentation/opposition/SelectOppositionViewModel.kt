package com.oppositrack.presentation.opposition

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.OppositionCategory
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.opposition.GetAllOppositionsUseCase
import com.oppositrack.domain.usecase.opposition.GetPhysicalTestsForOppositionUseCase
import com.oppositrack.domain.usecase.user.UpdateUserOppositionUseCase
import com.oppositrack.domain.usecase.training.GetMyTrainingsUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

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
    private val updateUserOppositionUseCase: UpdateUserOppositionUseCase,
    private val getMyTrainingsUseCase: GetMyTrainingsUseCase
) : BaseViewModel<SelectOppositionState, SelectOppositionEvent>() {

    override fun initialState() = SelectOppositionState()

    init {
        loadData()
    }

    override fun onEvent(event: SelectOppositionEvent) {
        when (event) {
            is SelectOppositionEvent.SelectCategory -> selectCategory(event.category)
            is SelectOppositionEvent.SelectOpposition -> selectOpposition(event.opposition)
            is SelectOppositionEvent.SelectGender -> selectGender(event.gender)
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

                    // Load trainings and oppositions in parallel for better performance
                    val (trainingsResult, oppositionsResult) = coroutineScope {
                        val trainingsDeferred = async {
                            getMyTrainingsUseCase(
                                GetMyTrainingsUseCase.Params(
                                    clientId = currentUser.id,
                                    status = null
                                )
                            )
                        }
                        val oppositionsDeferred = async {
                            getAllOppositionsUseCase(Unit)
                        }

                        trainingsDeferred.await() to oppositionsDeferred.await()
                    }

                    val hasTrainings = trainingsResult.getOrNull()?.isNotEmpty() ?: false

                    oppositionsResult.handleResult(
                        onSuccess = { oppositions ->
                            // currentUser ya contiene datos frescos desde UserRepository
                            // Find current opposition if user has one
                            val currentOpposition = currentUser.oppositionId?.let { oppositionId ->
                                oppositions.find { it.id == oppositionId }
                            }

                            // Set category and gender from user if they exist
                            val selectedCategory = currentOpposition?.category
                            val selectedGender = currentUser.gender

                            updateState {
                                copy(
                                    oppositions = oppositions,
                                    selectedCategory = selectedCategory,
                                    selectedOpposition = currentOpposition,
                                    selectedGender = selectedGender,
                                    hasExistingTrainings = hasTrainings,
                                    currentOppositionId = currentUser.oppositionId,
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
     * Select a category and filter oppositions
     */
    private fun selectCategory(category: OppositionCategory?) {
        updateState {
            copy(
                selectedCategory = category,
                selectedOpposition = null, // Clear opposition when category changes
                physicalTests = emptyList()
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
     * Select gender for physical test criteria
     */
    private fun selectGender(gender: Gender?) {
        updateState {
            copy(selectedGender = gender)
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
     * Confirm the selected opposition and gender, save to user profile
     */
    private fun confirmSelection() {
        val selectedOpposition = state.value.selectedOpposition
        val selectedGender = state.value.selectedGender
        val userId = state.value.currentUserId

        if (selectedOpposition == null) {
            updateState { copy(error = "Debes seleccionar una oposición") }
            return
        }

        if (selectedGender == null) {
            updateState { copy(error = "Debes seleccionar tu género") }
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
                oppositionId = selectedOpposition.id,
                gender = selectedGender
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
                            error = errorMessage ?: "Error al guardar configuración"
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
    val selectedCategory: OppositionCategory? = null,
    val selectedOpposition: Opposition? = null,
    val selectedGender: Gender? = null,
    val physicalTests: List<PhysicalTest> = emptyList(),
    val isLoading: Boolean = true,
    val isLoadingTests: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val selectionConfirmed: Boolean = false,
    val hasExistingTrainings: Boolean = false,
    val currentOppositionId: String? = null
) : UiState {
    val canConfirm: Boolean
        get() = selectedOpposition != null && selectedGender != null && !isSaving && canChangeOpposition

    val canChangeOpposition: Boolean
        get() = !hasExistingTrainings || selectedOpposition?.id == currentOppositionId

    val hasOppositions: Boolean
        get() = oppositions.isNotEmpty()

    val filteredOppositions: List<Opposition>
        get() = if (selectedCategory != null) {
            oppositions.filter { it.category == selectedCategory }
        } else {
            oppositions
        }
}

/**
 * Events for SelectOppositionScreen
 */
sealed class SelectOppositionEvent : UiEvent {
    data class SelectCategory(val category: OppositionCategory?) : SelectOppositionEvent()
    data class SelectOpposition(val opposition: Opposition) : SelectOppositionEvent()
    data class SelectGender(val gender: Gender?) : SelectOppositionEvent()
    data object ConfirmSelection : SelectOppositionEvent()
    data object Refresh : SelectOppositionEvent()
}
