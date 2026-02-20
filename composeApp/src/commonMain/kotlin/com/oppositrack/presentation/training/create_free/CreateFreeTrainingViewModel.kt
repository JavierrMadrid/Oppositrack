package com.oppositrack.presentation.training.create_free

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.CreateTrainingUseCase
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * ViewModel for CreateFreeTraining screen
 *
 * Manages form state for creating a FREE training:
 * - Title (required)
 * - Description (optional)
 * - Scheduled date (required)
 *
 * @param preselectedClientId Optional client ID (used when trainer creates training for client)
 * @param preselectedDate Optional date in ISO format (used when creating from calendar)
 */
class CreateFreeTrainingViewModel(
    private val preselectedClientId: String? = null,
    private val preselectedDate: String? = null,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val createTrainingUseCase: CreateTrainingUseCase
) : BaseViewModel<CreateFreeTrainingState, CreateFreeTrainingEvent>() {

    override fun initialState(): CreateFreeTrainingState {
        val initialInstant = preselectedDate?.let { Instant.parse(it) } ?: Clock.System.now()
        val initialTime = initialInstant.toLocalDateTime(TimeZone.currentSystemDefault())
        return CreateFreeTrainingState(
            scheduledDate = initialInstant,
            selectedHour = initialTime.hour,
            selectedMinute = initialTime.minute
        )
    }

    init {
        loadUserInfo()
    }

    override fun onEvent(event: CreateFreeTrainingEvent) {
        when (event) {
            is CreateFreeTrainingEvent.TitleChanged -> {
                updateState { copy(title = event.title, titleError = null) }
            }
            is CreateFreeTrainingEvent.DescriptionChanged -> {
                updateState { copy(description = event.description) }
            }
            is CreateFreeTrainingEvent.DateChanged -> {
                updateState { copy(scheduledDate = event.date) }
            }
            is CreateFreeTrainingEvent.TimeChanged -> {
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
            CreateFreeTrainingEvent.Create -> createTraining()
        }
    }

    private fun loadUserInfo() {
        // If trainer is creating training for a client, use preselected client ID
        if (preselectedClientId != null) {
            updateState { copy(clientId = preselectedClientId) }
            return
        }

        // Otherwise, load current user (client creating own training)
        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        updateState { copy(clientId = user.id) }
                    } else {
                        updateState {
                            copy(error = "Usuario no autenticado")
                        }
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(error = message ?: "Error al cargar usuario")
                    }
                }
            )
        }
    }

    private fun createTraining() {
        val currentState = state.value

        // Validate
        if (currentState.title.isBlank()) {
            updateState { copy(titleError = "El título es obligatorio") }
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
                trainerId = null,  // FREE training has no trainer
                groupId = null,
                trainingType = TrainingType.FREE,
                title = currentState.title.trim(),
                description = currentState.description.trim().ifBlank { null },
                physicalTestId = null,  // FREE training has no physical test
                scheduledDate = currentState.scheduledDate,
                exercises = emptyList()  // FREE training starts with no exercises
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
                            error = message ?: "Error al crear entrenamiento"
                        )
                    }
                }
            )
        }
    }
}

/**
 * State for CreateFreeTraining screen
 */
data class CreateFreeTrainingState(
    val clientId: String = "",
    val title: String = "",
    val titleError: String? = null,
    val description: String = "",
    val scheduledDate: Instant = Clock.System.now(),
    val selectedHour: Int = 12,
    val selectedMinute: Int = 0,
    val isSaving: Boolean = false,
    val error: String? = null,
    val createdTrainingId: String? = null  // Non-null when training created successfully
) : UiState {
    val canSave: Boolean
        get() = title.isNotBlank() && clientId.isNotEmpty() && !isSaving
}

/**
 * Events for CreateFreeTraining screen
 */
sealed class CreateFreeTrainingEvent : UiEvent {
    data class TitleChanged(val title: String) : CreateFreeTrainingEvent()
    data class DescriptionChanged(val description: String) : CreateFreeTrainingEvent()
    data class DateChanged(val date: Instant) : CreateFreeTrainingEvent()
    data class TimeChanged(val hour: Int, val minute: Int) : CreateFreeTrainingEvent()
    data object Create : CreateFreeTrainingEvent()
}
