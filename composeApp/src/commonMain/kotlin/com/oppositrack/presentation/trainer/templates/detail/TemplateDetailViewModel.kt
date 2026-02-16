package com.oppositrack.presentation.trainer.templates.detail

import androidx.lifecycle.viewModelScope
import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.*
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.template.CreateTemplateUseCase
import com.oppositrack.domain.usecase.template.GetTemplateByIdUseCase
import com.oppositrack.domain.usecase.template.UpdateTemplateUseCase
import kotlinx.coroutines.launch

/**
 * ViewModel for Template Detail/Edit screen
 */
class TemplateDetailViewModel(
    private val templateId: String?,
    private val getTemplateByIdUseCase: GetTemplateByIdUseCase,
    private val createTemplateUseCase: CreateTemplateUseCase,
    private val updateTemplateUseCase: UpdateTemplateUseCase,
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
        isEditMode = templateId != null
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
            TemplateDetailEvent.ShowAddExerciseDialog -> {
                updateState { copy(showAddExerciseDialog = true) }
            }
            TemplateDetailEvent.HideAddExerciseDialog -> {
                updateState {
                    copy(
                        showAddExerciseDialog = false,
                        selectedExerciseCategory = null,
                        selectedPhysicalTestId = null,
                        selectedTargetValue = null,
                        selectedSets = null,
                        selectedRepetitions = null,
                        selectedRestTime = null,
                        selectedNotes = ""
                    )
                }
            }
            is TemplateDetailEvent.SelectExerciseCategory -> {
                updateState { copy(selectedExerciseCategory = event.category) }
            }
            is TemplateDetailEvent.SelectPhysicalTest -> {
                updateState { copy(selectedPhysicalTestId = event.testId) }
            }
            is TemplateDetailEvent.TargetValueChanged -> {
                updateState { copy(selectedTargetValue = event.value) }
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
        val testId = state.value.selectedPhysicalTestId
        if (testId == null) {
            updateState { copy(error = "Selecciona un ejercicio") }
            return
        }

        val newExercise = TemplateExercise(
            id = "", // Will be generated when saving
            templateId = templateId ?: "",
            physicalTestId = testId,
            targetValue = state.value.selectedTargetValue,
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
                selectedPhysicalTestId = null,
                selectedTargetValue = null,
                selectedSets = null,
                selectedRepetitions = null,
                selectedRestTime = null,
                selectedNotes = ""
            )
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

            // Validate
            if (state.value.name.isBlank()) {
                updateState {
                    copy(
                        error = "El nombre es requerido",
                        isSaving = false
                    )
                }
                return@launch
            }

            if (state.value.estimatedDuration <= 0) {
                updateState {
                    copy(
                        error = "La duración debe ser mayor a 0",
                        isSaving = false
                    )
                }
                return@launch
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
    }
}

/**
 * State for Template Detail screen
 */
data class TemplateDetailState(
    val isEditMode: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false,

    // Template fields
    val name: String = "",
    val description: String = "",
    val category: TemplateCategory = TemplateCategory.MIXED,
    val difficulty: TemplateDifficulty = TemplateDifficulty.INTERMEDIATE,
    val estimatedDuration: Int = 60,
    val exercises: List<TemplateExercise> = emptyList(),

    // Add exercise dialog
    val showAddExerciseDialog: Boolean = false,
    val availablePhysicalTests: List<PhysicalTest> = emptyList(),
    val selectedExerciseCategory: TemplateCategory? = null,
    val selectedPhysicalTestId: String? = null,
    val selectedTargetValue: Double? = null,
    val selectedSets: Int? = null,
    val selectedRepetitions: Int? = null,
    val selectedRestTime: Int? = null,
    val selectedNotes: String = "",

    val error: String? = null
) : UiState {
    // Get unique exercises filtered by category
    val filteredExercises: List<PhysicalTest>
        get() {
            val uniqueTests = availablePhysicalTests.distinctBy { it.name.trim().lowercase() }
            return if (selectedExerciseCategory != null) {
                uniqueTests.filter { categorizeExercise(it) == selectedExerciseCategory }
            } else {
                uniqueTests
            }
        }
}

/**
 * Categorize exercise based on its name and characteristics
 */
private fun categorizeExercise(test: PhysicalTest): TemplateCategory {
    val name = test.name.lowercase()

    return when {
        // Cardio keywords
        name.contains("carrera") || name.contains("correr") ||
        name.contains("natación") || name.contains("nadar") ||
        name.contains("ciclismo") || name.contains("bici") ||
        name.contains("remo") || name.contains("cardio") ||
        name.contains("resistencia aeróbica") ||
        name.contains("cooper") || name.contains("1000") ||
        name.contains("2000") || name.contains("3000") -> TemplateCategory.CARDIO

        // Strength keywords
        name.contains("fuerza") || name.contains("press") ||
        name.contains("dominada") || name.contains("flexion") ||
        name.contains("sentadilla") || name.contains("peso muerto") ||
        name.contains("levantamiento") || name.contains("curl") ||
        name.contains("banco") || name.contains("barra") ||
        name.contains("tracción") -> TemplateCategory.STRENGTH

        // Flexibility keywords
        name.contains("flexibilidad") || name.contains("estiramiento") ||
        name.contains("movilidad") || name.contains("yoga") ||
        name.contains("pilates") -> TemplateCategory.FLEXIBILITY

        // Test simulation - if it's part of a physical test
        name.contains("prueba") || name.contains("test") ||
        name.contains("oposición") || name.contains("examen") -> TemplateCategory.TEST_SIMULATION

        // Default to mixed
        else -> TemplateCategory.MIXED
    }
}

/**
 * Events for Template Detail screen
 */
sealed class TemplateDetailEvent : UiEvent {
    data class NameChanged(val name: String) : TemplateDetailEvent()
    data class DescriptionChanged(val description: String) : TemplateDetailEvent()
    data class CategoryChanged(val category: TemplateCategory) : TemplateDetailEvent()
    data class DifficultyChanged(val difficulty: TemplateDifficulty) : TemplateDetailEvent()
    data class DurationChanged(val duration: Int) : TemplateDetailEvent()

    data object ShowAddExerciseDialog : TemplateDetailEvent()
    data object HideAddExerciseDialog : TemplateDetailEvent()
    data class SelectExerciseCategory(val category: TemplateCategory?) : TemplateDetailEvent()
    data class SelectPhysicalTest(val testId: String) : TemplateDetailEvent()
    data class TargetValueChanged(val value: Double?) : TemplateDetailEvent()
    data class SetsChanged(val sets: Int?) : TemplateDetailEvent()
    data class RepetitionsChanged(val repetitions: Int?) : TemplateDetailEvent()
    data class RestTimeChanged(val restTime: Int?) : TemplateDetailEvent()
    data class NotesChanged(val notes: String) : TemplateDetailEvent()
    data object AddExercise : TemplateDetailEvent()

    data class RemoveExercise(val exerciseId: String) : TemplateDetailEvent()
    data class MoveExerciseUp(val exerciseId: String) : TemplateDetailEvent()
    data class MoveExerciseDown(val exerciseId: String) : TemplateDetailEvent()

    data object SaveTemplate : TemplateDetailEvent()
}
