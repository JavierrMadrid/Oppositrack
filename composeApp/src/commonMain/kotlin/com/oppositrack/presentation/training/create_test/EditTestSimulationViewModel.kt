package com.oppositrack.presentation.training.create_test

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.domain.usecase.group.GetGroupByIdUseCase
import com.oppositrack.domain.usecase.opposition.GetPhysicalTestsForOppositionUseCase
import com.oppositrack.domain.usecase.training.GetTrainingDetailUseCase
import com.oppositrack.domain.usecase.training.UpdateTrainingUseCase
import com.oppositrack.domain.usecase.user.GetUserByIdUseCase
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * ViewModel for editing an existing TEST_SIMULATION training.
 * Loads the existing training data, shows the same UI as CreateTestSimulationScreen,
 * and updates the training on save instead of creating a new one.
 */
class EditTestSimulationViewModel(
    private val trainingId: String,
    private val getTrainingDetailUseCase: GetTrainingDetailUseCase,
    private val getPhysicalTestsForOppositionUseCase: GetPhysicalTestsForOppositionUseCase,
    private val getUserByIdUseCase: GetUserByIdUseCase,
    private val getGroupByIdUseCase: GetGroupByIdUseCase,
    private val updateTrainingUseCase: UpdateTrainingUseCase
) : BaseViewModel<CreateTestSimulationState, CreateTestSimulationEvent>() {

    override fun initialState() = CreateTestSimulationState(
        isLoading = true
    )

    init {
        loadExistingTraining()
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
            CreateTestSimulationEvent.Create -> updateTraining()
            CreateTestSimulationEvent.Refresh -> loadExistingTraining()
        }
    }

    private fun loadExistingTraining() {
        updateState { copy(isLoading = true, error = null) }

        launch {
            val result = getTrainingDetailUseCase(GetTrainingDetailUseCase.Params(trainingId))
            result.handleResult(
                onSuccess = { training ->
                    if (training == null) {
                        updateState {
                            copy(isLoading = false, error = "Entrenamiento no encontrado")
                        }
                        return@handleResult
                    }

                    val scheduledInstant = training.scheduledDate
                    val scheduledLocal = scheduledInstant.toLocalDateTime(TimeZone.currentSystemDefault())

                    val targetClientId = training.clientId
                    val targetGroupId = training.groupId ?: ""

                    updateState {
                        copy(
                            clientId = targetClientId,
                            groupId = targetGroupId,
                            scheduledDate = scheduledInstant,
                            selectedHour = scheduledLocal.hour,
                            selectedMinute = scheduledLocal.minute,
                            title = training.title,
                            description = training.description
                        )
                    }

                    if (training.physicalTestId != null) {
                        loadPhysicalTestsAndPreselect(
                            physicalTestId = training.physicalTestId,
                            clientId = targetClientId,
                            groupId = targetGroupId
                        )
                    } else {
                        updateState { copy(isLoading = false, error = "Simulación sin prueba física asociada") }
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(isLoading = false, error = message ?: "Error al cargar la simulación")
                    }
                }
            )
        }
    }

    private suspend fun loadPhysicalTestsAndPreselect(
        physicalTestId: String,
        clientId: String,
        groupId: String
    ) {
        // Resolve oppositionId from client or group
        val oppositionId: String? = when {
            clientId.isNotEmpty() -> {
                var oId: String? = null
                val clientResult = getUserByIdUseCase(clientId)
                clientResult.handleResult(
                    onSuccess = { user -> oId = user?.oppositionId },
                    onError = { _, _ -> }
                )
                oId
            }
            groupId.isNotEmpty() -> {
                var oId: String? = null
                val groupResult = getGroupByIdUseCase(groupId)
                groupResult.handleResult(
                    onSuccess = { group -> oId = group?.oppositionTypeId },
                    onError = { _, _ -> }
                )
                oId
            }
            else -> null
        }

        if (oppositionId == null) {
            updateState { copy(isLoading = false) }
            return
        }

        val result = getPhysicalTestsForOppositionUseCase(oppositionId)
        result.handleResult(
            onSuccess = { tests ->
                val selectedTest = tests.find { it.id == physicalTestId }
                updateState {
                    copy(
                        physicalTests = tests,
                        selectedTest = selectedTest,
                        isLoading = false
                    )
                }
            },
            onError = { _, _ ->
                // Cannot load tests - still allow saving with existing data
                updateState { copy(isLoading = false) }
            }
        )
    }

    private fun updateTraining() {
        val currentState = state.value

        if (currentState.selectedTest == null && currentState.physicalTests.isEmpty()) {
            // No physical tests loaded, can still save with existing date/time
        } else if (currentState.selectedTest == null) {
            updateState { copy(error = "Debes seleccionar una prueba física") }
            return
        }

        updateState { copy(isSaving = true, error = null) }

        launch {
            val params = UpdateTrainingUseCase.Params(
                trainingId = trainingId,
                title = currentState.title.ifBlank { null },
                description = currentState.description,
                scheduledDate = currentState.scheduledDate
            )

            val result = updateTrainingUseCase(params)
            result.handleResult(
                onSuccess = { training ->
                    updateState {
                        copy(
                            isSaving = false,
                            createdTrainingId = training.id  // Reuse field to signal success
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSaving = false,
                            error = message ?: "Error al actualizar la simulación"
                        )
                    }
                }
            )
        }
    }
}
