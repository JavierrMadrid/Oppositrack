package com.oppositrack.presentation.training.edit

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingExercise
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.usecase.training.GetTrainingDetailUseCase
import com.oppositrack.domain.usecase.training.UpdateTrainingUseCase
import kotlin.time.Instant

/**
 * ViewModel for editing a training
 */
class EditTrainingViewModel(
    private val getTrainingDetailUseCase: GetTrainingDetailUseCase,
    private val updateTrainingUseCase: UpdateTrainingUseCase,
    private val trainingId: String
) : BaseViewModel<EditTrainingState, EditTrainingEvent>() {

    override fun initialState() = EditTrainingState()

    init {
        loadTraining()
    }

    override fun onEvent(event: EditTrainingEvent) {
        when (event) {
            EditTrainingEvent.Refresh -> loadTraining()
            is EditTrainingEvent.UpdateTitle -> {
                updateState { copy(title = event.title) }
            }
            is EditTrainingEvent.UpdateDescription -> {
                updateState { copy(description = event.description) }
            }
            is EditTrainingEvent.UpdateScheduledDate -> {
                updateState { copy(scheduledDate = event.date) }
            }
            is EditTrainingEvent.UpdateDifficulty -> {
                updateState { copy(difficulty = event.difficulty) }
            }
            is EditTrainingEvent.UpdateCategory -> {
                updateState { copy(category = event.category) }
            }
            is EditTrainingEvent.UpdateEstimatedDuration -> {
                updateState { copy(estimatedDuration = event.duration) }
            }
            EditTrainingEvent.SaveChanges -> saveChanges()
        }
    }

    private fun loadTraining() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            val params = GetTrainingDetailUseCase.Params(trainingId = trainingId)
            val result = getTrainingDetailUseCase(params)

            result.handleResult(
                onSuccess = { training ->
                    updateState {
                        copy(
                            training = training,
                            title = training.title,
                            description = training.description ?: "",
                            scheduledDate = training.scheduledDate,
                            exercises = training.exercises,
                            difficulty = training.difficulty,
                            category = training.category,
                            estimatedDuration = training.estimatedDuration,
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

    private fun saveChanges() {
        val currentState = state.value

        if (currentState.title.isBlank()) {
            updateState { copy(error = "El título no puede estar vacío") }
            return
        }

        updateState { copy(isSaving = true, error = null) }

        launch {
            val params = UpdateTrainingUseCase.Params(
                trainingId = trainingId,
                title = if (currentState.title != currentState.training?.title)
                    currentState.title else null,
                description = if (currentState.description != currentState.training?.description)
                    currentState.description else null,
                scheduledDate = if (currentState.scheduledDate != currentState.training?.scheduledDate)
                    currentState.scheduledDate else null,
                difficulty = if (currentState.difficulty != currentState.training?.difficulty)
                    currentState.difficulty else null,
                category = if (currentState.category != currentState.training?.category)
                    currentState.category else null,
                estimatedDuration = if (currentState.estimatedDuration != currentState.training?.estimatedDuration)
                    currentState.estimatedDuration else null
            )

            val result = updateTrainingUseCase(params)

            result.handleResult(
                onSuccess = { updatedTraining ->
                    updateState {
                        copy(
                            training = updatedTraining,
                            isSaving = false,
                            saveSuccess = true
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSaving = false,
                            error = message ?: "Error al guardar cambios"
                        )
                    }
                }
            )
        }
    }
}

/**
 * State for Edit Training screen
 */
data class EditTrainingState(
    val training: Training? = null,
    val title: String = "",
    val description: String = "",
    val scheduledDate: Instant? = null,
    val exercises: List<TrainingExercise> = emptyList(),
    val difficulty: TemplateDifficulty? = null,
    val category: TemplateCategory? = null,
    val estimatedDuration: Int? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: String? = null,
    val saveSuccess: Boolean = false
) : UiState {
    val hasChanges: Boolean
        get() = training?.let {
            title != it.title ||
            description != (it.description ?: "") ||
            scheduledDate != it.scheduledDate ||
            difficulty != it.difficulty ||
            category != it.category ||
            estimatedDuration != it.estimatedDuration
        } ?: false

    val isTrainerAssigned: Boolean
        get() = training?.trainingType == TrainingType.TRAINER_ASSIGNED
}

/**
 * Events for Edit Training screen
 */
sealed class EditTrainingEvent : UiEvent {
    data object Refresh : EditTrainingEvent()
    data class UpdateTitle(val title: String) : EditTrainingEvent()
    data class UpdateDescription(val description: String) : EditTrainingEvent()
    data class UpdateScheduledDate(val date: Instant) : EditTrainingEvent()
    data class UpdateDifficulty(val difficulty: TemplateDifficulty?) : EditTrainingEvent()
    data class UpdateCategory(val category: TemplateCategory?) : EditTrainingEvent()
    data class UpdateEstimatedDuration(val duration: Int?) : EditTrainingEvent()
    data object SaveChanges : EditTrainingEvent()
}
