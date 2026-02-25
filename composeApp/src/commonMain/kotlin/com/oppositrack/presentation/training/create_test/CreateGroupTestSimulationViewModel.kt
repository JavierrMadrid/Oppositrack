package com.oppositrack.presentation.training.create_test

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.group.GetGroupByIdUseCase
import com.oppositrack.domain.usecase.opposition.GetPhysicalTestsForOppositionUseCase
import com.oppositrack.domain.usecase.training.CreateTrainingUseCase
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import kotlin.time.Clock

/**
 * ViewModel for CreateTestSimulation screen for groups
 *
 * Loads group's opposition and its physical tests,
 * allows selecting a test to simulate, and creates a TEST_SIMULATION training for the group.
 *
 * @param preselectedGroupId Group ID (used when trainer creates training for group)
 * @param preselectedDate Optional date in ISO format (used when creating from calendar)
 */
class CreateGroupTestSimulationViewModel(
    private val preselectedGroupId: String,
    private val preselectedDate: String? = null,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getGroupByIdUseCase: GetGroupByIdUseCase,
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
            // Get current trainer ID
            var currentTrainerId: String? = null
            getCurrentUserUseCase().handleResult(
                onSuccess = { user -> currentTrainerId = user?.id },
                onError = { _, _ -> }
            )

            // Load the group's opposition
            val groupResult = getGroupByIdUseCase(preselectedGroupId)
            groupResult.handleResult(
                onSuccess = { group ->
                    if (group.oppositionTypeId == null) {
                        updateState {
                            copy(
                                isLoading = false,
                                error = "El grupo debe tener una oposición configurada"
                            )
                        }
                        return@handleResult
                    }

                    updateState {
                        copy(
                            groupId = preselectedGroupId,
                            oppositionId = group.oppositionTypeId,
                            trainerId = currentTrainerId
                        )
                    }

                    loadPhysicalTests(group.oppositionTypeId)
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al cargar datos del grupo"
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

        if (currentState.groupId.isEmpty()) {
            updateState { copy(error = "Grupo no identificado") }
            return
        }

        updateState { copy(isSaving = true, error = null) }

        launch {
            val params = CreateTrainingUseCase.Params(
                clientId = currentState.trainerId ?: "",  // Trainer's ID for group trainings
                trainerId = currentState.trainerId,
                groupId = currentState.groupId,  // Set group ID
                trainingType = TrainingType.TEST_SIMULATION,
                title = currentState.title,
                description = currentState.description,
                physicalTestId = currentState.selectedTest.id,  // Safe after null check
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
