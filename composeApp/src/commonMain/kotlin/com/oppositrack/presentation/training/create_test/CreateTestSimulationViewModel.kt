package com.oppositrack.presentation.training.create_test

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.user.GetUserByIdUseCase
import com.oppositrack.domain.usecase.opposition.GetPhysicalTestsForOppositionUseCase
import com.oppositrack.domain.usecase.training.CreateTrainingUseCase
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import kotlin.time.Clock

/**
 * ViewModel for CreateTestSimulation screen
 *
 * Loads user's opposition and its physical tests,
 * allows selecting a test to simulate, and creates a TEST_SIMULATION training.
 *
 * @param preselectedClientId Optional client ID (used when trainer creates training for client)
 * @param preselectedDate Optional date in ISO format (used when creating from calendar)
 */
class CreateTestSimulationViewModel(
    private val preselectedClientId: String? = null,
    private val preselectedDate: String? = null,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getUserByIdUseCase: GetUserByIdUseCase,
    private val getPhysicalTestsForOppositionUseCase: GetPhysicalTestsForOppositionUseCase,
    private val createTrainingUseCase: CreateTrainingUseCase
) : BaseViewModel<CreateTestSimulationState, CreateTestSimulationEvent>() {

    override fun initialState(): CreateTestSimulationState {
        val initialInstant = preselectedDate?.let { Instant.parse(it) } ?: Clock.System.now()
        val initialTime = initialInstant.toLocalDateTime(TimeZone.currentSystemDefault())
        return CreateTestSimulationState(
            scheduledDate = initialInstant,
            selectedHour = initialTime.hour,
            selectedMinute = initialTime.minute
        )
    }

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
            is CreateTestSimulationEvent.TimeChanged -> {
                val currentDate = state.value.scheduledDate
                    .toLocalDateTime(TimeZone.currentSystemDefault()).date
                val newInstant = currentDate.atTime(event.hour, event.minute)
                    .toInstant(TimeZone.currentSystemDefault())
                updateState {
                    copy(
                        selectedHour = event.hour,
                        selectedMinute = event.minute,
                        scheduledDate = newInstant
                    )
                }
            }
            CreateTestSimulationEvent.Create -> createTraining()
            CreateTestSimulationEvent.Refresh -> loadData()
        }
    }

    private fun loadData() {
        updateState { copy(isLoading = true, error = null) }

        launch {
            // Get current user first to determine if it's a trainer creating for a client
            val currentUserResult = getCurrentUserUseCase()
            var currentTrainerId: String? = null

            currentUserResult.handleResult(
                onSuccess = { currentUser ->
                    if (currentUser?.role == UserRole.TRAINER) {
                        currentTrainerId = currentUser.id
                    }
                },
                onError = { _, _ ->
                    // Continue without trainer ID if error
                }
            )

            // If trainer is creating training for a client, use preselected client ID
            if (preselectedClientId != null) {
                // Load the CLIENT's opposition (not the trainer's)
                val clientResult = getUserByIdUseCase(preselectedClientId)
                clientResult.handleResult(
                    onSuccess = { client ->
                        if (!client.hasOppositionConfigured) {
                            updateState {
                                copy(
                                    isLoading = false,
                                    error = "El cliente debe tener una oposición configurada"
                                )
                            }
                            return@handleResult
                        }

                        val clientOppositionId = client.oppositionId
                        if (clientOppositionId == null) {
                            updateState {
                                copy(
                                    isLoading = false,
                                    error = "El cliente debe tener una oposición configurada"
                                )
                            }
                            return@handleResult
                        }

                        updateState {
                            copy(
                                clientId = preselectedClientId,
                                oppositionId = clientOppositionId,
                                trainerId = currentTrainerId  // Set trainer ID
                            )
                        }

                        loadPhysicalTests(clientOppositionId)
                    },
                    onError = { _, message ->
                        updateState {
                            copy(
                                isLoading = false,
                                error = message ?: "Error al cargar datos"
                            )
                        }
                    }
                )
                return@launch
            }

            // Load current user (client creating own training)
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

                    if (user.role == UserRole.TRAINER) {
                        updateState {
                            copy(
                                isLoading = false,
                                error = "Debes seleccionar un cliente para crear una simulación"
                            )
                        }
                        return@handleResult
                    }

                    if (!user.hasOppositionConfigured || user.oppositionId == null) {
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
                            oppositionId = user.oppositionId
                        )
                    }

                    // Load physical tests for this opposition
                    loadPhysicalTests(user.oppositionId)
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
        val result = getPhysicalTestsForOppositionUseCase(oppositionId)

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
                trainerId = currentState.trainerId,  // Use trainer ID from state (null for self-created, ID when trainer creates for client)
                groupId = null,
                trainingType = TrainingType.TEST_SIMULATION,
                title = currentState.title,
                description = currentState.description,
                physicalTestId = currentState.selectedTest.id,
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
    val groupId: String = "",  // For group test simulations
    val trainerId: String? = null,  // ID of the trainer when creating for a client
    val oppositionId: String = "",
    val physicalTests: List<PhysicalTest> = emptyList(),
    val selectedTest: PhysicalTest? = null,
    val title: String = "",
    val description: String? = null,
    val scheduledDate: Instant = Clock.System.now(),
    val selectedHour: Int = 12,
    val selectedMinute: Int = 0,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: String? = null,
    val createdTrainingId: String? = null,  // Non-null when training created successfully
    val oppositionMissing: Boolean = false  // Group has no opposition configured
) : UiState {
    val canSave: Boolean
        get() = selectedTest != null && (clientId.isNotEmpty() || groupId.isNotEmpty()) && !isSaving && !oppositionMissing
}

/**
 * Events for CreateTestSimulation screen
 */
sealed class CreateTestSimulationEvent : UiEvent {
    data class SelectTest(val testId: String) : CreateTestSimulationEvent()
    data class DateChanged(val date: Instant) : CreateTestSimulationEvent()
    data class TimeChanged(val hour: Int, val minute: Int) : CreateTestSimulationEvent()
    data object Create : CreateTestSimulationEvent()
    data object Refresh : CreateTestSimulationEvent()
}
