package com.oppositrack.presentation.trainer.training

import androidx.lifecycle.viewModelScope
import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.*
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.usecase.training.CreateTrainingUseCase
import kotlinx.coroutines.launch
import kotlin.time.Instant

/**
 * ViewModel for creating a training for a client with detailed exercises
 * Similar to creating a template, but creates a Training directly
 */
class CreateTrainingForClientViewModel(
    private val clientId: String,
    private val selectedDate: Instant,
    private val createTrainingUseCase: CreateTrainingUseCase,
    private val oppositionRepository: OppositionRepository
) : BaseViewModel<CreateTrainingForClientState, CreateTrainingForClientEvent>() {

    init {
        loadOppositions()
    }

    override fun initialState() = CreateTrainingForClientState(
        scheduledDate = selectedDate
    )

    override fun onEvent(event: CreateTrainingForClientEvent) {
        when (event) {
            is CreateTrainingForClientEvent.TitleChanged -> {
                updateState { copy(title = event.title) }
            }
            is CreateTrainingForClientEvent.DescriptionChanged -> {
                updateState { copy(description = event.description) }
            }
            CreateTrainingForClientEvent.ShowAddExerciseDialog -> {
                updateState { copy(showAddExerciseDialog = true) }
            }
            CreateTrainingForClientEvent.HideAddExerciseDialog -> {
                updateState {
                    copy(
                        showAddExerciseDialog = false,
                        selectedExerciseCategory = null,
                        selectedPhysicalTestId = null,
                        selectedTargetValue = null,
                        selectedSets = null,
                        selectedRepetitions = null,
                        selectedNotes = ""
                    )
                }
            }
            is CreateTrainingForClientEvent.SelectExerciseCategory -> {
                updateState { copy(selectedExerciseCategory = event.category) }
            }
            is CreateTrainingForClientEvent.SelectPhysicalTest -> {
                updateState { copy(selectedPhysicalTestId = event.testId) }
            }
            is CreateTrainingForClientEvent.TargetValueChanged -> {
                updateState { copy(selectedTargetValue = event.value) }
            }
            is CreateTrainingForClientEvent.SetsChanged -> {
                updateState { copy(selectedSets = event.sets) }
            }
            is CreateTrainingForClientEvent.RepetitionsChanged -> {
                updateState { copy(selectedRepetitions = event.repetitions) }
            }
            is CreateTrainingForClientEvent.NotesChanged -> {
                updateState { copy(selectedNotes = event.notes) }
            }
            CreateTrainingForClientEvent.AddExercise -> {
                addExercise()
            }
            is CreateTrainingForClientEvent.RemoveExercise -> {
                removeExercise(event.index)
            }
            is CreateTrainingForClientEvent.MoveExerciseUp -> {
                moveExercise(event.index, moveUp = true)
            }
            is CreateTrainingForClientEvent.MoveExerciseDown -> {
                moveExercise(event.index, moveUp = false)
            }
            CreateTrainingForClientEvent.CreateTraining -> {
                createTraining()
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

    private fun addExercise() {
        val testId = state.value.selectedPhysicalTestId
        if (testId == null) {
            updateState { copy(error = "Selecciona un ejercicio") }
            return
        }

        // Get exercise name from the test
        val test = state.value.availablePhysicalTests.find { it.id == testId }
        val exerciseName = test?.name ?: "Ejercicio"

        val newExercise = TrainingExerciseInput(
            exerciseName = exerciseName,
            targetValue = state.value.selectedTargetValue,
            sets = state.value.selectedSets,
            repetitions = state.value.selectedRepetitions,
            notes = state.value.selectedNotes.takeIf { it.isNotBlank() },
            orderIndex = state.value.exercises.size
        )

        updateState {
            copy(
                exercises = exercises + newExercise,
                showAddExerciseDialog = false,
                selectedPhysicalTestId = null,
                selectedExerciseCategory = null,
                selectedTargetValue = null,
                selectedSets = null,
                selectedRepetitions = null,
                selectedNotes = ""
            )
        }
    }

    private fun removeExercise(index: Int) {
        updateState {
            copy(
                exercises = exercises.filterIndexed { i, _ -> i != index }
                    .mapIndexed { idx, exercise ->
                        exercise.copy(orderIndex = idx)
                    }
            )
        }
    }

    private fun moveExercise(index: Int, moveUp: Boolean) {
        val exercises = state.value.exercises.toMutableList()
        if (index < 0 || index >= exercises.size) return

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

    private fun createTraining() {
        viewModelScope.launch {
            updateState { copy(isSaving = true, error = null) }

            // Validate
            if (state.value.title.isBlank()) {
                updateState {
                    copy(
                        error = "El título es requerido",
                        isSaving = false
                    )
                }
                return@launch
            }

            // Convert TrainingExerciseInput to TrainingExercise
            val exercisesList = state.value.exercises.map { input ->
                TrainingExercise(
                    id = "", // Will be generated by backend
                    trainingId = "", // Will be set by backend
                    exerciseName = input.exerciseName,
                    physicalTestId = null,  // TRAINER_ASSIGNED exercises don't link to physical_tests
                    targetValue = input.targetValue,
                    sets = input.sets,
                    repetitions = input.repetitions,
                    notes = input.notes,
                    orderIndex = input.orderIndex
                )
            }

            createTrainingUseCase(
                CreateTrainingUseCase.Params(
                    clientId = clientId,
                    trainerId = null, // Will be set by the use case from current user
                    groupId = null,
                    trainingType = TrainingType.TRAINER_ASSIGNED,
                    title = state.value.title.trim(),
                    description = state.value.description.trim().ifBlank { null },
                    physicalTestId = null,
                    scheduledDate = state.value.scheduledDate,
                    exercises = exercisesList
                )
            ).onSuccess { _ ->
                updateState { copy(isSaving = false, createSuccess = true) }
            }.onError { _, message ->
                updateState {
                    copy(
                        error = message ?: "Error al crear entrenamiento",
                        isSaving = false
                    )
                }
            }
        }
    }
}

/**
 * Temporary input model for exercises before they're saved
 */
data class TrainingExerciseInput(
    val exerciseName: String,
    val targetValue: Double? = null,
    val sets: Int? = null,
    val repetitions: Int? = null,
    val notes: String? = null,
    val orderIndex: Int = 0
)

/**
 * State for CreateTrainingForClient screen
 */
data class CreateTrainingForClientState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val createSuccess: Boolean = false,

    // Training fields
    val title: String = "",
    val description: String = "",
    val scheduledDate: Instant,
    val exercises: List<TrainingExerciseInput> = emptyList(),

    // Add exercise dialog
    val showAddExerciseDialog: Boolean = false,
    val availablePhysicalTests: List<PhysicalTest> = emptyList(),
    val selectedExerciseCategory: TemplateCategory? = null,
    val selectedPhysicalTestId: String? = null,
    val selectedTargetValue: Double? = null,
    val selectedSets: Int? = null,
    val selectedRepetitions: Int? = null,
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

        // Test simulation
        name.contains("prueba") || name.contains("test") ||
        name.contains("oposición") || name.contains("examen") -> TemplateCategory.TEST_SIMULATION

        // Default to mixed
        else -> TemplateCategory.MIXED
    }
}

/**
 * Events for CreateTrainingForClient screen
 */
sealed class CreateTrainingForClientEvent : UiEvent {
    data class TitleChanged(val title: String) : CreateTrainingForClientEvent()
    data class DescriptionChanged(val description: String) : CreateTrainingForClientEvent()

    data object ShowAddExerciseDialog : CreateTrainingForClientEvent()
    data object HideAddExerciseDialog : CreateTrainingForClientEvent()
    data class SelectExerciseCategory(val category: TemplateCategory?) : CreateTrainingForClientEvent()
    data class SelectPhysicalTest(val testId: String) : CreateTrainingForClientEvent()
    data class TargetValueChanged(val value: Double?) : CreateTrainingForClientEvent()
    data class SetsChanged(val sets: Int?) : CreateTrainingForClientEvent()
    data class RepetitionsChanged(val repetitions: Int?) : CreateTrainingForClientEvent()
    data class NotesChanged(val notes: String) : CreateTrainingForClientEvent()
    data object AddExercise : CreateTrainingForClientEvent()

    data class RemoveExercise(val index: Int) : CreateTrainingForClientEvent()
    data class MoveExerciseUp(val index: Int) : CreateTrainingForClientEvent()
    data class MoveExerciseDown(val index: Int) : CreateTrainingForClientEvent()

    data object CreateTraining : CreateTrainingForClientEvent()
}
