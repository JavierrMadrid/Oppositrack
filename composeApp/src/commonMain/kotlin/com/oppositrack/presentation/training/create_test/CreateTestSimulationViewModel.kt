package com.oppositrack.presentation.training.create_test

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.opposition.GetPhysicalTestsForOppositionUseCase
import com.oppositrack.domain.usecase.training.CreateTrainingUseCase
import kotlinx.datetime.*

/**
 * ViewModel for CreateTestSimulation screen
 *
 * Loads user's opposition and its physical tests,
 * allows selecting a test to simulate, and creates a TEST_SIMULATION training.
 */
class CreateTestSimulationViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getPhysicalTestsForOppositionUseCase: GetPhysicalTestsForOppositionUseCase,
    private val createTrainingUseCase: CreateTrainingUseCase
) : BaseViewModel<CreateTestSimulationState, CreateTestSimulationEvent>() {

    override fun initialState() = CreateTestSimulationState()

    init {
        loadData()
    }

    override fun onEvent(event: CreateTestSimulationEvent) {
        when (event) {
            is CreateTestSimulationEvent.SelectTest -> {
                val test = state.value.physicalTests.find { it.id == event.testId }
                test?.let {
                    updateState {
                        copy(
                            selectedTest = it,
                            title = it.name,
                            description = it.description
                        )
                    }
                }
            }
            is CreateTestSimulationEvent.DateChanged -> {
                updateState { copy(scheduledDate = event.date) }
            }
            CreateTestSimulationEvent.Create -> createTraining()
            CreateTestSimulationEvent.Refresh -> loadData()
        }
    }

    private fun loadData() {
        updateState { copy(isLoading = true, error = null) }

        launch {
            // Load current user
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user == null) {
                        updateState {
                            copy(
                                isLoading = false,
                                error = "Usuario no autenticado"
                            )
                        }
                        return@handleResult
                    }

                    if (!user.hasOppositionConfigured) {
                        updateState {
                            copy(
                                isLoading = false,
                                error = "Debes configurar tu oposición primero"
                            )
                        }
                        return@handleResult
                    }

                    updateState {
                        copy(
                            clientId = user.id,
                            oppositionId = user.oppositionId!!
                        )
                    }

                    // Load physical tests for this opposition
                    loadPhysicalTests(user.oppositionId!!)
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al cargar usuario"
                        )
                    }
                }
            )
        }
    }

    private suspend fun loadPhysicalTests(oppositionId: String) {
        val params = GetPhysicalTestsForOppositionUseCase.Params(oppositionId)
        val result = getPhysicalTestsForOppositionUseCase(params)

        result.handleResult(
            onSuccess = { tests ->
                updateState {
                    copy(
                        physicalTests = tests,
                        isLoading = false
                    )
                }
            },
            onError = { _, message ->
                updateState {
                    copy(
                        isLoading = false,
                        error = message ?: "Error al cargar pruebas físicas"
                    )
                }
            }
        )
    }

    private fun createTraining() {
        val currentState = state.value

        // Validate
        if (currentState.selectedTest == null) {
            updateState { copy(error = "Debes seleccionar una prueba física") }
            return
        }

        if (currentState.clientId.isEmpty()) {
            updateState { copy(error = "Usuario no identificado") }
            return
        }

        updateState { copy(isSaving = true, error = null) }

        launch {
            val params = CreateTrainingUseCase.Params(
                clientId = currentState.clientId,
                trainerId = null,  // TEST_SIMULATION can be self-managed for MVP
                groupId = null,
                trainingType = TrainingType.TEST_SIMULATION,
                title = currentState.title,
                description = currentState.description,
                physicalTestId = currentState.selectedTest!!.id,
                scheduledDate = currentState.scheduledDate,
                exercises = emptyList()  // Exercises can be added later
            )

            val result = createTrainingUseCase(params)
            result.handleResult(
                onSuccess = { training ->
                    updateState {
                        copy(
                            isSaving = false,
                            createdTrainingId = training.id
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSaving = false,
                            error = message ?: "Error al crear simulación"
                        )
                    }
                }
            )
        }
    }
}

/**
 * State for CreateTestSimulation screen
 */
data class CreateTestSimulationState(
    val clientId: String = "",
    val oppositionId: String = "",
    val physicalTests: List<PhysicalTest> = emptyList(),
    val selectedTest: PhysicalTest? = null,
    val title: String = "",
    val description: String? = null,
    val scheduledDate: kotlinx.datetime.Instant = Clock.System.now(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: String? = null,
    val createdTrainingId: String? = null  // Non-null when training created successfully
) : UiState {
    val canSave: Boolean
        get() = selectedTest != null && clientId.isNotEmpty() && !isSaving
}

/**
 * Events for CreateTestSimulation screen
 */
sealed class CreateTestSimulationEvent : UiEvent {
    data class SelectTest(val testId: String) : CreateTestSimulationEvent()
    data class DateChanged(val date: kotlinx.datetime.Instant) : CreateTestSimulationEvent()
    data object Create : CreateTestSimulationEvent()
    data object Refresh : CreateTestSimulationEvent()
}
