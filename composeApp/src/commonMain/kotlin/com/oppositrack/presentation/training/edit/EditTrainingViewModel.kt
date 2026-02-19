package com.oppositrack.presentation.training.edit

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingExercise
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.usecase.training.GetTrainingDetailUseCase
import com.oppositrack.domain.usecase.training.UpdateTrainingUseCase
import kotlin.time.Instant

/**
 * ViewModel for editing a training
 */
class EditTrainingViewModel(
    private val getTrainingDetailUseCase: GetTrainingDetailUseCase,
    private val updateTrainingUseCase: UpdateTrainingUseCase,
    private val oppositionRepository: OppositionRepository,
    private val trainingId: String
) : BaseViewModel<EditTrainingState, EditTrainingEvent>() {

    override fun initialState() = EditTrainingState()

    init {
        loadTraining()
        loadPhysicalTests()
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
            EditTrainingEvent.ShowAddExerciseDialog -> {
                updateState { copy(showAddExerciseDialog = true) }
            }
            EditTrainingEvent.HideExerciseDialog -> {
                updateState {
                    copy(
                        showAddExerciseDialog = false,
                        editingExerciseIndex = null,
                        selectedExerciseCategory = null,
                        selectedPhysicalTestId = null,
                        selectedSets = null,
                        selectedRepetitions = null,
                        selectedNotes = ""
                    )
                }
            }
            is EditTrainingEvent.ShowEditExerciseDialog -> {
                showEditExerciseDialog(event.index)
            }
            is EditTrainingEvent.SelectExerciseCategory -> {
                updateState { copy(selectedExerciseCategory = event.category) }
            }
            is EditTrainingEvent.SelectPhysicalTest -> {
                updateState { copy(selectedPhysicalTestId = event.testId) }
            }
            is EditTrainingEvent.UpdateSets -> {
                updateState { copy(selectedSets = event.sets) }
            }
            is EditTrainingEvent.UpdateRepetitions -> {
                updateState { copy(selectedRepetitions = event.repetitions) }
            }
            is EditTrainingEvent.UpdateExerciseNotes -> {
                updateState { copy(selectedNotes = event.notes) }
            }
            EditTrainingEvent.SaveExercise -> {
                if (state.value.editingExerciseIndex != null) {
                    updateExercise()
                } else {
                    addExercise()
                }
            }
            is EditTrainingEvent.RemoveExercise -> {
                removeExercise(event.index)
            }
            is EditTrainingEvent.MoveExerciseUp -> {
                moveExercise(event.index, moveUp = true)
            }
            is EditTrainingEvent.MoveExerciseDown -> {
                moveExercise(event.index, moveUp = false)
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
                    // Convert TrainingExercise to TrainingExerciseInput for editing
                    val exerciseInputs = training.exercises.map { exercise ->
                        TrainingExerciseInput(
                            physicalTestId = exercise.physicalTestId,
                            sets = exercise.sets,
                            repetitions = exercise.repetitions,
                            notes = exercise.notes,
                            orderIndex = exercise.orderIndex
                        )
                    }

                    updateState {
                        copy(
                            training = training,
                            title = training.title,
                            description = training.description ?: "",
                            scheduledDate = training.scheduledDate,
                            exercises = training.exercises,
                            exerciseInputs = exerciseInputs,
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

    private fun loadPhysicalTests() {
        launch {
            oppositionRepository.getAllOppositions().handleResult(
                onSuccess = { oppositions ->
                    val allTests = oppositions.flatMap { it.physicalTests }
                    updateState { copy(availablePhysicalTests = allTests) }
                },
                onError = { _, _ ->
                    // Non-critical error, continue without physical tests
                }
            )
        }
    }

    private fun showEditExerciseDialog(index: Int) {
        val exercise = state.value.exerciseInputs.getOrNull(index) ?: return
        updateState {
            copy(
                showAddExerciseDialog = true,
                editingExerciseIndex = index,
                selectedPhysicalTestId = exercise.physicalTestId,
                selectedSets = exercise.sets,
                selectedRepetitions = exercise.repetitions,
                selectedNotes = exercise.notes ?: ""
            )
        }
    }

    private fun addExercise() {
        val testId = state.value.selectedPhysicalTestId
        if (testId == null) {
            updateState { copy(error = "Selecciona un ejercicio") }
            return
        }

        val newExercise = TrainingExerciseInput(
            physicalTestId = testId,
            sets = state.value.selectedSets,
            repetitions = state.value.selectedRepetitions,
            notes = state.value.selectedNotes.takeIf { it.isNotBlank() },
            orderIndex = state.value.exerciseInputs.size
        )

        updateState {
            copy(
                exerciseInputs = exerciseInputs + newExercise,
                showAddExerciseDialog = false,
                selectedPhysicalTestId = null,
                selectedExerciseCategory = null,
                selectedSets = null,
                selectedRepetitions = null,
                selectedNotes = ""
            )
        }
    }

    private fun updateExercise() {
        val index = state.value.editingExerciseIndex ?: return
        val testId = state.value.selectedPhysicalTestId ?: return

        val updatedExercise = TrainingExerciseInput(
            physicalTestId = testId,
            sets = state.value.selectedSets,
            repetitions = state.value.selectedRepetitions,
            notes = state.value.selectedNotes.takeIf { it.isNotBlank() },
            orderIndex = index
        )

        updateState {
            copy(
                exerciseInputs = exerciseInputs.toMutableList().apply {
                    set(index, updatedExercise)
                },
                showAddExerciseDialog = false,
                editingExerciseIndex = null,
                selectedPhysicalTestId = null,
                selectedExerciseCategory = null,
                selectedSets = null,
                selectedRepetitions = null,
                selectedNotes = ""
            )
        }
    }

    private fun removeExercise(index: Int) {
        updateState {
            copy(
                exerciseInputs = exerciseInputs.filterIndexed { i, _ -> i != index }
                    .mapIndexed { idx, exercise ->
                        exercise.copy(orderIndex = idx)
                    }
            )
        }
    }

    private fun moveExercise(index: Int, moveUp: Boolean) {
        val exercises = state.value.exerciseInputs.toMutableList()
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
                exerciseInputs = exercises.mapIndexed { idx, exercise ->
                    exercise.copy(orderIndex = idx)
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
            // Convert TrainingExerciseInput back to TrainingExercise
            val exercisesList = currentState.exerciseInputs.map { input ->
                TrainingExercise(
                    id = "", // Will be generated by backend
                    trainingId = trainingId,
                    physicalTestId = input.physicalTestId,
                    targetValue = input.targetValue,
                    sets = input.sets,
                    repetitions = input.repetitions,
                    notes = input.notes,
                    orderIndex = input.orderIndex
                )
            }

            // Check if exercises changed
            val exercisesChanged = currentState.exerciseInputs.size != currentState.training?.exercises?.size ||
                currentState.exerciseInputs.zip(
                    currentState.training.exercises
                ).any { (input, original) ->
                    input.physicalTestId != original.physicalTestId ||
                    input.sets != original.sets ||
                    input.repetitions != original.repetitions ||
                    input.notes != original.notes
                }

            val params = UpdateTrainingUseCase.Params(
                trainingId = trainingId,
                title = if (currentState.title != currentState.training?.title)
                    currentState.title else null,
                description = if (currentState.description != (currentState.training?.description ?: ""))
                    currentState.description else null,
                scheduledDate = if (currentState.scheduledDate != currentState.training?.scheduledDate)
                    currentState.scheduledDate else null,
                difficulty = if (currentState.difficulty != currentState.training?.difficulty)
                    currentState.difficulty else null,
                category = if (currentState.category != currentState.training?.category)
                    currentState.category else null,
                estimatedDuration = if (currentState.estimatedDuration != currentState.training?.estimatedDuration)
                    currentState.estimatedDuration else null,
                exercises = if (exercisesChanged) exercisesList else null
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
 * Temporary input model for exercises before they're saved
 */
data class TrainingExerciseInput(
    val physicalTestId: String,
    val targetValue: Double? = null,
    val sets: Int? = null,
    val repetitions: Int? = null,
    val notes: String? = null,
    val orderIndex: Int = 0
)

/**
 * State for Edit Training screen
 */
data class EditTrainingState(
    val training: Training? = null,
    val title: String = "",
    val description: String = "",
    val scheduledDate: Instant? = null,
    val exercises: List<TrainingExercise> = emptyList(),
    val exerciseInputs: List<TrainingExerciseInput> = emptyList(),
    val difficulty: TemplateDifficulty? = null,
    val category: TemplateCategory? = null,
    val estimatedDuration: Int? = null,

    // Exercise editing
    val showAddExerciseDialog: Boolean = false,
    val editingExerciseIndex: Int? = null,
    val availablePhysicalTests: List<PhysicalTest> = emptyList(),
    val selectedExerciseCategory: TemplateCategory? = null,
    val selectedPhysicalTestId: String? = null,
    val selectedSets: Int? = null,
    val selectedRepetitions: Int? = null,
    val selectedNotes: String = "",

    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: String? = null,
    val saveSuccess: Boolean = false
) : UiState {
    val hasChanges: Boolean
        get() {
            val exercisesChanged = training?.let { t ->
                exerciseInputs.size != t.exercises.size ||
                exerciseInputs.zip(t.exercises).any { (input, original) ->
                    input.physicalTestId != original.physicalTestId ||
                    input.sets != original.sets ||
                    input.repetitions != original.repetitions ||
                    input.notes != original.notes
                }
            } ?: false

            return training?.let {
                title != it.title ||
                description != (it.description ?: "") ||
                scheduledDate != it.scheduledDate ||
                difficulty != it.difficulty ||
                category != it.category ||
                estimatedDuration != it.estimatedDuration ||
                exercisesChanged
            } ?: false
        }

    val isTrainerAssigned: Boolean
        get() = training?.trainingType == TrainingType.TRAINER_ASSIGNED

    val isTestSimulation: Boolean
        get() = training?.trainingType == TrainingType.TEST_SIMULATION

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
        name.contains("remo") || name.contains("elíptica") -> TemplateCategory.CARDIO

        // Strength keywords
        name.contains("dominadas") || name.contains("flexiones") ||
        name.contains("press") || name.contains("banca") ||
        name.contains("sentadilla") || name.contains("peso muerto") ||
        name.contains("fuerza") -> TemplateCategory.STRENGTH

        // Flexibility keywords
        name.contains("flexibilidad") || name.contains("estiramiento") ||
        name.contains("movilidad") -> TemplateCategory.FLEXIBILITY

        // Test simulation keywords
        name.contains("prueba") || name.contains("test") ||
        name.contains("simulación") -> TemplateCategory.TEST_SIMULATION

        // Default to MIXED if unclear
        else -> TemplateCategory.MIXED
    }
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

    // Exercise editing events
    data object ShowAddExerciseDialog : EditTrainingEvent()
    data class ShowEditExerciseDialog(val index: Int) : EditTrainingEvent()
    data object HideExerciseDialog : EditTrainingEvent()
    data class SelectExerciseCategory(val category: TemplateCategory?) : EditTrainingEvent()
    data class SelectPhysicalTest(val testId: String) : EditTrainingEvent()
    data class UpdateSets(val sets: Int?) : EditTrainingEvent()
    data class UpdateRepetitions(val repetitions: Int?) : EditTrainingEvent()
    data class UpdateExerciseNotes(val notes: String) : EditTrainingEvent()
    data object SaveExercise : EditTrainingEvent()
    data class RemoveExercise(val index: Int) : EditTrainingEvent()
    data class MoveExerciseUp(val index: Int) : EditTrainingEvent()
    data class MoveExerciseDown(val index: Int) : EditTrainingEvent()

    data object SaveChanges : EditTrainingEvent()
}
