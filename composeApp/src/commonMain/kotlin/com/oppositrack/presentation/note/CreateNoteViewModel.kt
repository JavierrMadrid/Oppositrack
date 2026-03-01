package com.oppositrack.presentation.note

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.CreateTrainingUseCase
import com.oppositrack.presentation.calendar.MonthlyCalendarViewModel
import com.oppositrack.presentation.trainer.calendar.TrainerMonthlyCalendarViewModel
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * ViewModel for creating a NOTE-type training entry.
 *
 * A note is a Training with:
 * - trainingType = NOTE
 * - title = the note text
 * - color = the selected hex color
 * - No exercises, no completion tracking
 */
class CreateNoteViewModel(
    private val selectedDateStr: String?,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val createTrainingUseCase: CreateTrainingUseCase
) : BaseViewModel<CreateNoteState, CreateNoteEvent>() {

    override fun initialState(): CreateNoteState {
        val date = selectedDateStr?.let {
            runCatching { Instant.parse(it) }.getOrNull()
        } ?: Clock.System.now()
        return CreateNoteState(scheduledDate = date)
    }

    override fun onEvent(event: CreateNoteEvent) {
        when (event) {
            is CreateNoteEvent.SetText -> updateState { copy(text = event.text) }
            is CreateNoteEvent.SelectColor -> updateState { copy(selectedColor = event.color) }
            is CreateNoteEvent.SetDate -> updateState { copy(scheduledDate = event.date) }
            CreateNoteEvent.Save -> saveNote()
        }
    }

    private fun saveNote() {
        val current = state.value
        if (current.text.isBlank()) {
            updateState { copy(error = "El texto de la nota no puede estar vacío") }
            return
        }

        updateState { copy(isLoading = true, error = null) }
        launch {
            val userResult = getCurrentUserUseCase()
            val user = when (userResult) {
                is Result.Success -> userResult.data
                else -> null
            }
            val userId = user?.id
            if (userId == null) {
                updateState { copy(isLoading = false, error = "Usuario no autenticado") }
                return@launch
            }

            // When a trainer creates a note, set trainer_id = userId so the note
            // appears in getTrainingsForTrainer() (which queries trainer_id = userId)
            val trainerId = if (user.role == UserRole.TRAINER) userId else null

            val result = createTrainingUseCase(
                CreateTrainingUseCase.Params(
                    clientId = userId,
                    trainerId = trainerId,
                    groupId = null,
                    trainingType = TrainingType.NOTE,
                    title = current.text.trim(),
                    description = null,
                    physicalTestId = null,
                    scheduledDate = current.scheduledDate,
                    color = current.selectedColor
                )
            )
            result.handleResult(
                onSuccess = {
                    // Invalidate monthly calendar caches so the new note appears immediately
                    MonthlyCalendarViewModel.invalidateCache()
                    TrainerMonthlyCalendarViewModel.invalidateCache()
                    updateState { copy(isLoading = false, noteSaved = true) }
                },
                onError = { _, message ->
                    updateState { copy(isLoading = false, error = message ?: "Error al guardar la nota") }
                }
            )
        }
    }
}

data class CreateNoteState(
    val text: String = "",
    val selectedColor: String = "#FF9800",
    val scheduledDate: Instant = Clock.System.now(),
    val isLoading: Boolean = false,
    val noteSaved: Boolean = false,
    val error: String? = null
) : UiState

sealed class CreateNoteEvent : UiEvent {
    data class SetText(val text: String) : CreateNoteEvent()
    data class SelectColor(val color: String) : CreateNoteEvent()
    data class SetDate(val date: Instant) : CreateNoteEvent()
    data object Save : CreateNoteEvent()
}
