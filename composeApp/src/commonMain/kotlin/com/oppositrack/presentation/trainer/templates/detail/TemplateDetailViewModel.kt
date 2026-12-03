package com.oppositrack.presentation.trainer.templates.detail

import androidx.lifecycle.viewModelScope
import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.*
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.group.GetGroupMembersUseCase
import com.oppositrack.domain.usecase.template.CreateTemplateUseCase
import com.oppositrack.domain.usecase.template.GetTemplateByIdUseCase
import com.oppositrack.domain.usecase.template.UpdateTemplateUseCase
import com.oppositrack.domain.usecase.training.CreateTrainingUseCase
import kotlinx.coroutines.launch
import kotlin.time.Instant

/**
 * Mode for template detail screen
 */
enum class DetailMode {
    TEMPLATE,  // Create/edit reusable template
    TRAINING   // Create training directly for a client (same exercise interface)
}

/**
 * ViewModel for Template Detail/Edit screen
 * Supports two modes:
 * - TEMPLATE: Creates/edits a reusable template
 * - TRAINING: Creates a training directly for a client or group with detailed exercises
 */
class TemplateDetailViewModel(
    private val templateId: String?,
    private val mode: DetailMode = DetailMode.TEMPLATE,
    private val clientId: String? = null,  // For individual client (mode = TRAINING)
    private val groupId: String? = null,   // For group - creates trainings for all members (mode = TRAINING)
    private val scheduledDate: Instant? = null,  // Required when mode = TRAINING
    private val getTemplateByIdUseCase: GetTemplateByIdUseCase,
    private val createTemplateUseCase: CreateTemplateUseCase,
    private val updateTemplateUseCase: UpdateTemplateUseCase,
    private val createTrainingUseCase: CreateTrainingUseCase,
    private val getGroupMembersUseCase: GetGroupMembersUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val oppositionRepository: OppositionRepository
) : BaseViewModel<TemplateDetailState, TemplateDetailEvent>() {

    init {
        loadOppositions()
        if (templateId != null) {
            loadTemplate()
        }
    }

    override fun initialState() = TemplateDetailState(
        mode = mode,
        isEditMode = templateId != null,
        scheduledDate = scheduledDate
    )

    override fun onEvent(event: TemplateDetailEvent) {
        when (event) {
            is TemplateDetailEvent.NameChanged -> {
                updateState { copy(name = event.name) }
            }
            is TemplateDetailEvent.DescriptionChanged -> {
                updateState { copy(description = event.description) }
            }
            is TemplateDetailEvent.CategoryChanged -> {
                updateState { copy(category = event.category) }
            }
            is TemplateDetailEvent.DifficultyChanged -> {
                updateState { copy(difficulty = event.difficulty) }
            }
            is TemplateDetailEvent.DurationChanged -> {
                updateState { copy(estimatedDuration = event.duration) }
            }
            is TemplateDetailEvent.ScheduledDateChanged -> {
                updateState { copy(scheduledDate = event.date) }
            }
            TemplateDetailEvent.OpenDatePicker -> {
                updateState { copy(showDatePicker = true) }
            }
            TemplateDetailEvent.CloseDatePicker -> {
                updateState { copy(showDatePicker = false) }
            }
            TemplateDetailEvent.OpenTimePicker -> {
                updateState { copy(showTimePicker = true) }
            }
            TemplateDetailEvent.CloseTimePicker -> {
                updateState { copy(showTimePicker = false) }
            }
            TemplateDetailEvent.ShowAddExerciseDialog -> {
                updateState { copy(showAddExerciseDialog = true) }
            }
            TemplateDetailEvent.HideAddExerciseDialog -> {
                updateState {
                    copy(
                        showAddExerciseDialog = false,
                        editingExerciseIndex = null,
                        selectedExerciseName = "",
                        selectedSets = null,
                        selectedRepetitions = null,
                        selectedRestTime = null,
                        selectedNotes = ""
                    )
                }
            }
            is TemplateDetailEvent.ExerciseNameChanged -> {
                updateState { copy(selectedExerciseName = event.name) }
            }
            is TemplateDetailEvent.EditExercise -> {
                val exercise = state.value.exercises.find { it.orderIndex == event.orderIndex } ?: return
                updateState {
                    copy(
                        showAddExerciseDialog = true,
                        editingExerciseIndex = exercise.orderIndex,
                        selectedExerciseName = exercise.exerciseName,
                        selectedSets = exercise.sets,
                        selectedRepetitions = exercise.repetitions,
                        selectedRestTime = exercise.restTime,
                        selectedNotes = exercise.notes ?: ""
                    )
                }
            }
            is TemplateDetailEvent.SetsChanged -> {
                updateState { copy(selectedSets = event.sets) }
            }
            is TemplateDetailEvent.RepetitionsChanged -> {
                updateState { copy(selectedRepetitions = event.repetitions) }
            }
            is TemplateDetailEvent.RestTimeChanged -> {
                updateState { copy(selectedRestTime = event.restTime) }
            }
            is TemplateDetailEvent.NotesChanged -> {
                updateState { copy(selectedNotes = event.notes) }
            }
            TemplateDetailEvent.AddExercise -> {
                addExercise()
            }
            is TemplateDetailEvent.RemoveExercise -> {
                removeExercise(event.exerciseId)
            }
            is TemplateDetailEvent.MoveExerciseUp -> {
                moveExercise(event.exerciseId, moveUp = true)
            }
            is TemplateDetailEvent.MoveExerciseDown -> {
                moveExercise(event.exerciseId, moveUp = false)
            }
            TemplateDetailEvent.DismissError -> updateState { copy(error = null) }
            TemplateDetailEvent.SaveTemplate -> {
                saveTemplate()
            }
        }
    }

    private fun loadOppositions() {
        viewModelScope.launch {
            oppositionRepository.getAllOppositions().onSuccess { oppositions ->
                val allTests = oppositions.flatMap { it.physicalTests }
                updateState { copy(availablePhysicalTests = allTests) }
            }
        }
    }

    private fun loadTemplate() {
        viewModelScope.launch {
            updateState { copy(isLoading = true) }

            getTemplateByIdUseCase(templateId!!).onSuccess { template ->
                updateState {
                    copy(
                        name = template.name,
                        description = template.description,
                        category = template.category,
                        difficulty = template.difficulty,
                        estimatedDuration = template.estimatedDuration,
                        exercises = template.exercises,
                        isLoading = false
                    )
                }
            }.onError { _, message ->
                updateState {
                    copy(
                        error = message ?: "Error al cargar plantilla",
                        isLoading = false
                    )
                }
            }
        }
    }

    private fun addExercise() {
        val exerciseName = state.value.selectedExerciseName.trim()
        if (exerciseName.isBlank()) {
            updateState { copy(error = "Escribe el nombre del ejercicio") }
            return
        }

        val editingIndex = state.value.editingExerciseIndex
        if (editingIndex != null) {
            // Update existing exercise
            updateState {
                copy(
                    exercises = exercises.map { ex ->
                        if (ex.orderIndex == editingIndex) ex.copy(
                            exerciseName = exerciseName,
                            sets = selectedSets,
                            repetitions = selectedRepetitions,
                            restTime = selectedRestTime,
                            notes = selectedNotes.takeIf { it.isNotBlank() }
                        ) else ex
                    },
                    showAddExerciseDialog = false,
                    editingExerciseIndex = null,
                    selectedExerciseName = "",
                    selectedSets = null,
                    selectedRepetitions = null,
                    selectedRestTime = null,
                    selectedNotes = ""
                )
            }
        } else {
            // Add new exercise
            val newExercise = TemplateExercise(
                id = "",
                templateId = templateId ?: "",
                exerciseName = exerciseName,
                sets = state.value.selectedSets,
                repetitions = state.value.selectedRepetitions,
                restTime = state.value.selectedRestTime,
                notes = state.value.selectedNotes.takeIf { it.isNotBlank() },
                orderIndex = state.value.exercises.size
            )
            updateState {
                copy(
                    exercises = exercises + newExercise,
                    showAddExerciseDialog = false,
                    selectedExerciseName = "",
                    selectedSets = null,
                    selectedRepetitions = null,
                    selectedRestTime = null,
                    selectedNotes = ""
                )
            }
        }
    }

    private fun removeExercise(exerciseId: String) {
        updateState {
            copy(
                exercises = exercises.filter { it.id != exerciseId }
                    .mapIndexed { index, exercise ->
                        exercise.copy(orderIndex = index)
                    }
            )
        }
    }

    private fun moveExercise(exerciseId: String, moveUp: Boolean) {
        val exercises = state.value.exercises.toMutableList()
        val index = exercises.indexOfFirst { it.id == exerciseId }
        if (index == -1) return

        val newIndex = if (moveUp) index - 1 else index + 1
        if (newIndex < 0 || newIndex >= exercises.size) return

        // Swap exercises
        val temp = exercises[index]
        exercises[index] = exercises[newIndex]
        exercises[newIndex] = temp

        // Update order indices
        updateState {
            copy(
                exercises = exercises.mapIndexed { idx, exercise ->
                    exercise.copy(orderIndex = idx)
                }
            )
        }
    }

    private fun saveTemplate() {
        viewModelScope.launch {
            updateState { copy(isSaving = true, error = null) }

            // Validate title/name
            if (state.value.name.isBlank()) {
                updateState {
                    copy(
                        error = if (mode == DetailMode.TEMPLATE) "El nombre es requerido" else "El título es requerido",
                        isSaving = false
                    )
                }
                return@launch
            }

            // Validate at least one exercise
            if (state.value.exercises.isEmpty()) {
                updateState {
                    copy(
                        error = "Debes agregar al menos un ejercicio",
                        isSaving = false
                    )
                }
                return@launch
            }

            when (mode) {
                DetailMode.TEMPLATE -> saveAsTemplate()
                DetailMode.TRAINING -> saveAsTraining()
            }
        }
    }

    private suspend fun saveAsTemplate() {
        // Validate template-specific fields
        if (state.value.estimatedDuration <= 0) {
            updateState {
                copy(
                    error = "La duración debe ser mayor a 0",
                    isSaving = false
                )
            }
            return
        }

        getCurrentUserUseCase().onSuccess { user ->
            if (templateId != null) {
                // Update existing template
                updateTemplateUseCase(
                    UpdateTemplateUseCase.Params(
                        templateId = templateId,
                        name = state.value.name,
                        description = state.value.description,
                        category = state.value.category,
                        difficulty = state.value.difficulty,
                        estimatedDuration = state.value.estimatedDuration,
                        exercises = state.value.exercises
                    )
                ).onSuccess {
                    updateState { copy(isSaving = false, saveSuccess = true) }
                }.onError { _, message ->
                    updateState {
                        copy(
                            error = message ?: "Error al actualizar plantilla",
                            isSaving = false
                        )
                    }
                }
            } else {
                // Create new template
                createTemplateUseCase(
                    CreateTemplateUseCase.Params(
                        trainerId = user!!.id,
                        name = state.value.name,
                        description = state.value.description,
                        category = state.value.category,
                        difficulty = state.value.difficulty,
                        estimatedDuration = state.value.estimatedDuration,
                        exercises = state.value.exercises
                    )
                ).onSuccess {
                    updateState { copy(isSaving = false, saveSuccess = true) }
                }.onError { _, message ->
                    updateState {
                        copy(
                            error = message ?: "Error al crear plantilla",
                            isSaving = false
                        )
                    }
                }
            }
        }.onError { _, message ->
            updateState {
                copy(
                    error = message ?: "Error al obtener usuario",
                    isSaving = false
                )
            }
        }
    }

    private suspend fun saveAsTraining() {
        // Validate training-specific requirements
        if ((clientId == null && groupId == null) || scheduledDate == null) {
            updateState {
                copy(
                    error = "Datos de cliente/grupo y fecha requeridos",
                    isSaving = false
                )
            }
            return
        }

        // Convert TemplateExercises to TrainingExercise
        val exercisesList = state.value.exercises.map { exercise ->
            TrainingExercise(
                id = "", // Will be generated by backend
                trainingId = "", // Will be set by backend
                exerciseName = exercise.exerciseName,
                physicalTestId = null,
                sets = exercise.sets,
                repetitions = exercise.repetitions,
                notes = exercise.notes,
                orderIndex = exercise.orderIndex
            )
        }

        // If it's a group, create trainings for all members
        if (groupId != null) {
            createTrainingsForGroup(groupId, exercisesList)
        } else {
            // Single client
            createTrainingForClient(clientId!!, exercisesList)
        }
    }

    private suspend fun createTrainingForClient(targetClientId: String, exercisesList: List<TrainingExercise>) {
        // Get current user (trainer) first
        getCurrentUserUseCase().onSuccess { user ->
            if (user == null) {
                updateState {
                    copy(
                        error = "No se pudo obtener el usuario actual",
                        isSaving = false
                    )
                }
                return
            }

            createTrainingUseCase(
                CreateTrainingUseCase.Params(
                    clientId = targetClientId,
                    trainerId = user.id,  // Set trainer ID from current user
                    groupId = null,
                    trainingType = TrainingType.TRAINER_ASSIGNED,
                    title = state.value.name.trim(),
                    description = state.value.description.trim().ifBlank { null },
                    physicalTestId = null,
                    difficulty = state.value.difficulty,
                    category = state.value.category,
                    estimatedDuration = state.value.estimatedDuration,
                    scheduledDate = scheduledDate!!,
                    exercises = exercisesList,
                    templateId = templateId
                )
            ).onSuccess { _ ->
                updateState { copy(isSaving = false, saveSuccess = true) }
            }.onError { _, message ->
                updateState {
                    copy(
                        error = message ?: "Error al crear entrenamiento",
                        isSaving = false
                    )
                }
            }
        }.onError { _, message ->
            updateState {
                copy(
                    error = message ?: "Error al obtener usuario",
                    isSaving = false
                )
            }
        }
    }

    private suspend fun createTrainingsForGroup(targetGroupId: String, exercisesList: List<TrainingExercise>) {
        // Get current user first to set trainerId
        getCurrentUserUseCase().onSuccess { user ->
            if (user == null) {
                updateState {
                    copy(
                        error = "No se pudo obtener el usuario actual",
                        isSaving = false
                    )
                }
                return
            }

            // Get all members of the group
            getGroupMembersUseCase(targetGroupId).onSuccess { members ->
                if (members.isEmpty()) {
                    updateState {
                        copy(
                            error = "El grupo no tiene miembros",
                            isSaving = false
                        )
                    }
                    return
                }

                // Create a training for each member
                var successCount = 0
                var errorOccurred = false

                members.forEach { member ->
                    createTrainingUseCase(
                        CreateTrainingUseCase.Params(
                            clientId = member.id,
                            trainerId = user.id,  // Use current user's ID
                            groupId = targetGroupId,
                            trainingType = TrainingType.TRAINER_ASSIGNED,
                            title = state.value.name.trim(),
                            description = state.value.description.trim().ifBlank { null },
                            physicalTestId = null,
                            difficulty = state.value.difficulty,
                            category = state.value.category,
                            estimatedDuration = state.value.estimatedDuration,
                            scheduledDate = scheduledDate!!,
                            exercises = exercisesList,
                            templateId = templateId
                        )
                    ).onSuccess { _ ->
                        successCount++
                    }.onError { _, message ->
                        errorOccurred = true
                    }
                }

                if (errorOccurred) {
                    updateState {
                        copy(
                            error = "Se crearon $successCount de ${members.size} entrenamientos. Algunos fallaron.",
                            isSaving = false,
                            saveSuccess = successCount > 0
                        )
                    }
                } else {
                    updateState {
                        copy(
                            isSaving = false,
                            saveSuccess = true
                        )
                    }
                }
            }.onError { _, message ->
                updateState {
                    copy(
                        error = message ?: "Error al obtener miembros del grupo",
                        isSaving = false
                    )
                }
            }
        }.onError { _, message ->
            updateState {
                copy(
                    error = message ?: "Error al obtener usuario",
                    isSaving = false
                )
            }
        }
    }
}


/**
 * State for Template Detail screen
 * Supports both TEMPLATE and TRAINING modes
 */
data class TemplateDetailState(
    val mode: DetailMode = DetailMode.TEMPLATE,
    val isEditMode: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false,

    // Common fields (used in both modes)
    val name: String = "",  // "name" for template, "title" for training
    val description: String = "",
    val exercises: List<TemplateExercise> = emptyList(),

    // Template-only fields (hidden when mode = TRAINING)
    val category: TemplateCategory = TemplateCategory.MIXED,
    val difficulty: TemplateDifficulty = TemplateDifficulty.INTERMEDIATE,
    val estimatedDuration: Int = 60,

    // Training-only fields (hidden when mode = TEMPLATE)
    val scheduledDate: Instant? = null,
    val showDatePicker: Boolean = false,
    val showTimePicker: Boolean = false,

    // Add/edit exercise dialog
    val showAddExerciseDialog: Boolean = false,
    val availablePhysicalTests: List<PhysicalTest> = emptyList(),
    val editingExerciseIndex: Int? = null,
    val selectedExerciseName: String = "",
    val selectedSets: Int? = null,
    val selectedRepetitions: Int? = null,
    val selectedRestTime: Int? = null,
    val selectedNotes: String = "",

    val error: String? = null
) : UiState


/**
 * Events for Template Detail screen
 */
sealed class TemplateDetailEvent : UiEvent {
    data class NameChanged(val name: String) : TemplateDetailEvent()
    data class DescriptionChanged(val description: String) : TemplateDetailEvent()
    data class CategoryChanged(val category: TemplateCategory) : TemplateDetailEvent()
    data class DifficultyChanged(val difficulty: TemplateDifficulty) : TemplateDetailEvent()
    data class DurationChanged(val duration: Int) : TemplateDetailEvent()

    // Training mode - date/time selection
    data class ScheduledDateChanged(val date: Instant) : TemplateDetailEvent()
    data object OpenDatePicker : TemplateDetailEvent()
    data object CloseDatePicker : TemplateDetailEvent()
    data object OpenTimePicker : TemplateDetailEvent()
    data object CloseTimePicker : TemplateDetailEvent()

    data object ShowAddExerciseDialog : TemplateDetailEvent()
    data object HideAddExerciseDialog : TemplateDetailEvent()
    data class ExerciseNameChanged(val name: String) : TemplateDetailEvent()
    data class EditExercise(val orderIndex: Int) : TemplateDetailEvent()
    data class SetsChanged(val sets: Int?) : TemplateDetailEvent()
    data class RepetitionsChanged(val repetitions: Int?) : TemplateDetailEvent()
    data class RestTimeChanged(val restTime: Int?) : TemplateDetailEvent()
    data class NotesChanged(val notes: String) : TemplateDetailEvent()
    data object AddExercise : TemplateDetailEvent()

    data class RemoveExercise(val exerciseId: String) : TemplateDetailEvent()
    data class MoveExerciseUp(val exerciseId: String) : TemplateDetailEvent()
    data class MoveExerciseDown(val exerciseId: String) : TemplateDetailEvent()

    data object SaveTemplate : TemplateDetailEvent()
    data object DismissError : TemplateDetailEvent()
}
