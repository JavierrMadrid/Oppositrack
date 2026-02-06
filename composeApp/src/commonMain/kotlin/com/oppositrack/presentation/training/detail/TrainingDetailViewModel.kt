package com.oppositrack.presentation.training.detail

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.usecase.training.CompleteTrainingUseCase
import com.oppositrack.domain.usecase.training.GetTrainingDetailUseCase

/**
 * ViewModel for Training Detail screen
 *
 * Features:
 * - Show training details (title, description, exercises, etc.)
 * - Complete training
 * - Navigate to edit mode
 */
class TrainingDetailViewModel(
    private val getTrainingDetailUseCase: GetTrainingDetailUseCase,
    private val completeTrainingUseCase: CompleteTrainingUseCase,
    private val trainingId: String,
    private val isEditMode: Boolean
) : BaseViewModel<TrainingDetailState, TrainingDetailEvent>() {

    override fun initialState() = TrainingDetailState(
        isEditMode = isEditMode
    )

    init {
        loadTrainingDetail()
    }

    override fun onEvent(event: TrainingDetailEvent) {
        when (event) {
            TrainingDetailEvent.Refresh -> loadTrainingDetail()
            TrainingDetailEvent.CompleteTraining -> completeTraining()
            TrainingDetailEvent.EditTraining -> {
                // Navigation handled by screen
            }
            TrainingDetailEvent.NavigateBack -> {
                // Navigation handled by screen
            }
        }
    }

    private fun loadTrainingDetail() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            val params = GetTrainingDetailUseCase.Params(trainingId = trainingId)
            val result = getTrainingDetailUseCase(params)

            result.handleResult(
                onSuccess = { training ->
                    updateState {
                        copy(
                            training = training,
                            isLoading = false
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al cargar entrenamiento"
                        )
                    }
                }
            )
        }
    }

    /**
     * Complete the training
     */
    private fun completeTraining() {
        launch {
            updateState { copy(isLoading = true) }

            val params = CompleteTrainingUseCase.Params(trainingId)
            val result = completeTrainingUseCase(params)

            result.handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            isLoading = false,
                            trainingCompleted = true
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al completar entrenamiento"
                        )
                    }
                }
            )
        }
    }
}

/**
 * State for Training Detail screen
 */
data class TrainingDetailState(
    val training: Training? = null,
    val isEditMode: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null,
    val trainingCompleted: Boolean = false
) : UiState {
    val canEdit: Boolean
        get() = !isEditMode && training?.canBeEdited == true
}

/**
 * Events for Training Detail screen
 */
sealed class TrainingDetailEvent : UiEvent {
    data object Refresh : TrainingDetailEvent()
    data object CompleteTraining : TrainingDetailEvent()
    data object EditTraining : TrainingDetailEvent()
    data object NavigateBack : TrainingDetailEvent()
}
