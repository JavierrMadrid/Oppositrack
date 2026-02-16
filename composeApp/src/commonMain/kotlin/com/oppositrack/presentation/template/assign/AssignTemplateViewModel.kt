package com.oppositrack.presentation.template.assign

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.template.AssignTemplateUseCase
import com.oppositrack.domain.usecase.template.GetTemplateByIdUseCase
import com.oppositrack.domain.usecase.trainer.GetTrainerClientsUseCase
import com.oppositrack.domain.usecase.group.GetMyGroupsUseCase
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * ViewModel for Assign Template screen (TRAINER role)
 */
class AssignTemplateViewModel(
    private val templateId: String,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getTemplateByIdUseCase: GetTemplateByIdUseCase,
    private val getTrainerClientsUseCase: GetTrainerClientsUseCase,
    private val getMyGroupsUseCase: GetMyGroupsUseCase,
    private val assignTemplateUseCase: AssignTemplateUseCase
) : BaseViewModel<AssignTemplateState, AssignTemplateEvent>() {

    override fun initialState() = AssignTemplateState()

    init {
        loadData()
    }

    override fun onEvent(event: AssignTemplateEvent) {
        when (event) {
            is AssignTemplateEvent.ToggleClient -> {
                updateState {
                    val newSelection = if (selectedClientIds.contains(event.clientId)) {
                        selectedClientIds - event.clientId
                    } else {
                        selectedClientIds + event.clientId
                    }
                    copy(selectedClientIds = newSelection)
                }
            }
            is AssignTemplateEvent.ToggleGroup -> {
                updateState {
                    val newSelection = if (selectedGroupIds.contains(event.groupId)) {
                        selectedGroupIds - event.groupId
                    } else {
                        selectedGroupIds + event.groupId
                    }
                    copy(selectedGroupIds = newSelection)
                }
            }
            is AssignTemplateEvent.SelectDate -> {
                updateState { copy(selectedDate = event.date, showDatePicker = false) }
            }
            is AssignTemplateEvent.SelectTime -> {
                updateState { copy(selectedTime = event.time, showTimePicker = false) }
            }
            is AssignTemplateEvent.UpdateNotes -> {
                updateState { copy(notes = event.notes) }
            }
            AssignTemplateEvent.OpenDatePicker -> {
                updateState { copy(showDatePicker = true) }
            }
            AssignTemplateEvent.CloseDatePicker -> {
                updateState { copy(showDatePicker = false) }
            }
            AssignTemplateEvent.OpenTimePicker -> {
                updateState { copy(showTimePicker = true) }
            }
            AssignTemplateEvent.CloseTimePicker -> {
                updateState { copy(showTimePicker = false) }
            }
            AssignTemplateEvent.AssignTemplate -> {
                assignTemplate()
            }
        }
    }

    private fun loadData() {
        launch {
            updateState { copy(isLoading = true, error = null) }

            // Load template
            val templateResult = getTemplateByIdUseCase(templateId)
            templateResult.handleResult(
                onSuccess = { template ->
                    updateState { copy(template = template) }
                },
                onError = { error ->
                    updateState { copy(error = error, isLoading = false) }
                    return@launch
                }
            )

            // Get current user
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        // Load clients
                        val clientsResult = getTrainerClientsUseCase(user.id)
                        clientsResult.handleResult(
                            onSuccess = { clients ->
                                updateState { copy(clients = clients) }
                            },
                            onError = { }
                        )

                        // Load groups
                        val groupsResult = getMyGroupsUseCase(
                            GetMyGroupsUseCase.Params(
                                userId = user.id,
                                isTrainer = true
                            )
                        )
                        groupsResult.handleResult(
                            onSuccess = { groups ->
                                updateState { copy(groups = groups) }
                            },
                            onError = { }
                        )
                    }
                },
                onError = { error ->
                    updateState { copy(error = error) }
                }
            )

            // Set default date and time to now
            val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
            updateState {
                copy(
                    selectedDate = now.date,
                    selectedTime = now.time,
                    isLoading = false
                )
            }
        }
    }

    private fun assignTemplate() {
        launch {
            val currentState = state.value

            // Validate
            if (currentState.selectedClientIds.isEmpty() && currentState.selectedGroupIds.isEmpty()) {
                updateState { copy(error = "Debes seleccionar al menos un cliente o grupo") }
                return@launch
            }

            if (currentState.selectedDate == null || currentState.selectedTime == null) {
                updateState { copy(error = "Debes seleccionar fecha y hora") }
                return@launch
            }

            updateState { copy(isAssigning = true, error = null) }

            // Get current user for trainerId
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        // Create scheduled instant
                        val scheduledInstant = currentState.selectedDate!!
                            .atTime(currentState.selectedTime!!)
                            .toInstant(TimeZone.currentSystemDefault())

                        // Execute assignment
                        val result = assignTemplateUseCase(
                            AssignTemplateUseCase.Params(
                                templateId = templateId,
                                trainerId = user.id,
                                clientIds = currentState.selectedClientIds.toList().ifEmpty { null },
                                groupIds = currentState.selectedGroupIds.toList().ifEmpty { null },
                                scheduledDate = scheduledInstant,
                                notes = currentState.notes.ifBlank { null }
                            )
                        )

                        result.handleResult(
                            onSuccess = {
                                // Success - navigation handled by screen
                                updateState { copy(isAssigning = false) }
                            },
                            onError = { error ->
                                updateState {
                                    copy(
                                        isAssigning = false,
                                        error = error
                                    )
                                }
                            }
                        )
                    } else {
                        updateState {
                            copy(
                                isAssigning = false,
                                error = "Usuario no encontrado"
                            )
                        }
                    }
                },
                onError = { error ->
                    updateState {
                        copy(
                            isAssigning = false,
                            error = error
                        )
                    }
                }
            )
        }
    }
}
