package com.oppositrack.presentation.note

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.usecase.training.DeleteTrainingUseCase
import com.oppositrack.domain.usecase.training.GetTrainingDetailUseCase
import com.oppositrack.domain.usecase.training.UpdateTrainingUseCase

/**
 * ViewModel for viewing and editing a NOTE-type training entry.
 */
class NoteDetailViewModel(
    private val trainingId: String,
    private val getTrainingDetailUseCase: GetTrainingDetailUseCase,
    private val updateTrainingUseCase: UpdateTrainingUseCase,
    private val deleteTrainingUseCase: DeleteTrainingUseCase
) : BaseViewModel<NoteDetailState, NoteDetailEvent>() {

    override fun initialState() = NoteDetailState(isLoading = true)

    init {
        loadNote()
    }

    override fun onEvent(event: NoteDetailEvent) {
        when (event) {
            is NoteDetailEvent.SetText -> updateState { copy(text = event.text) }
            is NoteDetailEvent.SelectColor -> updateState { copy(selectedColor = event.color) }
            NoteDetailEvent.Save -> saveNote()
            NoteDetailEvent.Delete -> deleteNote()
        }
    }

    private fun loadNote() {
        launch {
            val result = getTrainingDetailUseCase(GetTrainingDetailUseCase.Params(trainingId))
            when (result) {
                is Result.Success -> {
                    val training = result.data
                    updateState {
                        copy(
                            isLoading = false,
                            text = training.title,
                            selectedColor = training.color ?: "#FF9800"
                        )
                    }
                }
                is Result.Error -> {
                    updateState {
                        copy(isLoading = false, error = result.message ?: "Error al cargar la nota")
                    }
                }
            }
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
            val result = updateTrainingUseCase(
                UpdateTrainingUseCase.Params(
                    trainingId = trainingId,
                    title = current.text.trim(),
                    color = current.selectedColor
                )
            )
            result.handleResult(
                onSuccess = { updateState { copy(isLoading = false, isSaved = true) } },
                onError = { _, message ->
                    updateState { copy(isLoading = false, error = message ?: "Error al guardar la nota") }
                }
            )
        }
    }

    private fun deleteNote() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            val result = deleteTrainingUseCase(trainingId)
            result.handleResult(
                onSuccess = { updateState { copy(isLoading = false, isDeleted = true) } },
                onError = { _, message ->
                    updateState { copy(isLoading = false, error = message ?: "Error al eliminar la nota") }
                }
            )
        }
    }
}

data class NoteDetailState(
    val text: String = "",
    val selectedColor: String = "#FF9800",
    val isLoading: Boolean = false,
    val isSaved: Boolean = false,
    val isDeleted: Boolean = false,
    val error: String? = null
) : UiState

sealed class NoteDetailEvent : UiEvent {
    data class SetText(val text: String) : NoteDetailEvent()
    data class SelectColor(val color: String) : NoteDetailEvent()
    data object Save : NoteDetailEvent()
    data object Delete : NoteDetailEvent()
}
