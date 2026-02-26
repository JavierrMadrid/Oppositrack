package com.oppositrack.presentation.training.detail

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.PassingCriteria
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TestResultInput
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.CompleteTrainingUseCase
import com.oppositrack.domain.usecase.training.DeleteTrainingUseCase
import com.oppositrack.domain.usecase.training.GetTrainingDetailUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * ViewModel for Training Detail screen
 *
 * Features:
 * - Show training details (title, description, exercises, etc.)
 * - Complete training (with result input for TEST_SIMULATION)
 * - Navigate to edit mode
 */
class TrainingDetailViewModel(
    private val getTrainingDetailUseCase: GetTrainingDetailUseCase,
    private val completeTrainingUseCase: CompleteTrainingUseCase,
    private val deleteTrainingUseCase: DeleteTrainingUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val oppositionRepository: OppositionRepository,
    private val testResultRepository: TestResultRepository,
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
            TrainingDetailEvent.CompleteTraining -> handleCompleteTraining()
            is TrainingDetailEvent.CompleteWithResult -> completeTrainingWithResult(
                event.result,
                event.notes
            )
            TrainingDetailEvent.DismissResultDialog -> updateState { copy(showResultDialog = false) }
            TrainingDetailEvent.EditTraining -> {
                // Navigation handled by screen
            }
            TrainingDetailEvent.NavigateBack -> {
                // Navigation handled by screen
            }
            TrainingDetailEvent.OpenDeleteDialog -> {
                updateState { copy(showDeleteDialog = true) }
            }
            TrainingDetailEvent.CloseDeleteDialog -> {
                updateState { copy(showDeleteDialog = false) }
            }
            TrainingDetailEvent.DeleteTraining -> deleteTraining()
        }
    }

    private fun loadTrainingDetail() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            // Load user and training in parallel for better performance
            val (userResult, trainingResult) = coroutineScope {
                val userDeferred = async { getCurrentUserUseCase() }
                val trainingDeferred = async {
                    val params = GetTrainingDetailUseCase.Params(trainingId = trainingId)
                    getTrainingDetailUseCase(params)
                }
                userDeferred.await() to trainingDeferred.await()
            }

            // Update user gender and ID
            userResult.handleResult(
                onSuccess = { user ->
                    updateState { copy(userGender = user?.gender, currentUserId = user?.id) }
                },
                onError = { _, _ ->
                    // Continue without gender
                }
            )

            trainingResult.handleResult(
                onSuccess = { training ->
                    updateState {
                        copy(
                            training = training,
                            isLoading = false
                        )
                    }

                    // Load physical test and test result in parallel if applicable
                    if (training.isTestSimulation) {
                        coroutineScope {
                            val physicalTestDeferred = training.physicalTestId?.let { testId ->
                                async { loadPhysicalTestDetails(testId) }
                            }
                            val testResultDeferred = if (training.isCompleted) {
                                async { loadTestResult(training.id) }
                            } else null

                            physicalTestDeferred?.await()
                            testResultDeferred?.await()
                        }
                    }

                    // Load physical tests for all exercises (only for TEST_SIMULATION trainings)
                    if (training.exercises.isNotEmpty()) {
                        val testIds = training.exercises.mapNotNull { it.physicalTestId }
                        if (testIds.isNotEmpty()) {
                            loadExercisePhysicalTests(testIds)
                        }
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

    private fun loadPhysicalTestDetails(testId: String) {
        launch {
            val result = oppositionRepository.getPhysicalTestById(testId)
            result.handleResult(
                onSuccess = { physicalTest ->
                    updateState { copy(physicalTest = physicalTest) }
                },
                onError = { _, _ ->
                    // Non-critical error, continue without physical test details
                }
            )
        }
    }

    private fun loadExercisePhysicalTests(physicalTestIds: List<String>) {
        launch {
            val testsMap = mutableMapOf<String, PhysicalTest>()

            physicalTestIds.forEach { testId ->
                val result = oppositionRepository.getPhysicalTestById(testId)
                result.handleResult(
                    onSuccess = { physicalTest ->
                        testsMap[testId] = physicalTest
                    },
                    onError = { _, _ ->
                        // Non-critical error, continue loading others
                    }
                )
            }

            updateState { copy(exerciseTests = testsMap) }
        }
    }

    private fun loadTestResult(trainingId: String) {
        launch {
            val result = testResultRepository.getTestResultByTrainingId(trainingId)
            result.handleResult(
                onSuccess = { testResult ->
                    updateState { copy(testResult = testResult) }
                },
                onError = { _, _ ->
                    // Non-critical error, test result might not exist yet
                }
            )
        }
    }

    /**
     * Handle complete training button click.
     * - TEST_SIMULATION: show result input dialog (records test result)
     * - FREE / TRAINER_ASSIGNED: mark as COMPLETED directly with no extra steps
     * - NOTE: cannot be completed
     */
    private fun handleCompleteTraining() {
        val training = state.value.training ?: return
        when (training.trainingType) {
            TrainingType.TEST_SIMULATION -> updateState { copy(showResultDialog = true) }
            TrainingType.FREE, TrainingType.TRAINER_ASSIGNED -> completeTrainingDirectly()
            TrainingType.NOTE -> { /* Notes are not completable */ }
        }
    }

    /**
     * Directly marks a FREE or TRAINER_ASSIGNED training as COMPLETED.
     * No test result dialog, no extra user fetch – just marks it done.
     */
    private fun completeTrainingDirectly() {
        launch {
            updateState { copy(isLoading = true) }
            val result = completeTrainingUseCase(CompleteTrainingUseCase.Params(trainingId = trainingId))
            result.handleResult(
                onSuccess = { updateState { copy(isLoading = false, trainingCompleted = true) } },
                onError = { _, message ->
                    updateState { copy(isLoading = false, error = message ?: "Error al completar entrenamiento") }
                }
            )
        }
    }

    /**
     * Complete the training with optional test result
     */
    private fun completeTrainingWithResult(
        result: TestResultInput?,
        notes: String?
    ) {
        launch {
            updateState { copy(isLoading = true, showResultDialog = false) }

            // Get current user to determine gender-specific passing criteria
            val userResult = getCurrentUserUseCase()
            var passingCriteria: PassingCriteria? = null

            userResult.handleResult(
                onSuccess = { user ->
                    val physicalTest = state.value.physicalTest
                    if (physicalTest != null && user != null) {
                        passingCriteria = when (user.gender) {
                            Gender.MALE -> physicalTest.passingCriteriaMale
                            Gender.FEMALE -> physicalTest.passingCriteriaFemale
                            null -> physicalTest.passingCriteriaMale // Default to male if not set
                        }
                    }
                },
                onError = { _, _ ->
                    // Use male criteria as fallback
                    passingCriteria = state.value.physicalTest?.passingCriteriaMale
                }
            )

            val params = CompleteTrainingUseCase.Params(
                trainingId = trainingId,
                testResult = result,
                passingCriteria = passingCriteria,
                notes = notes
            )
            val useCaseResult = completeTrainingUseCase(params)

            useCaseResult.handleResult(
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

    /**
     * Delete the training
     * Only client or trainer can delete
     */
    private fun deleteTraining() {
        updateState { copy(isLoading = true, showDeleteDialog = false) }

        launch {
            val result = deleteTrainingUseCase(trainingId)

            result.handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            isLoading = false,
                            trainingDeleted = true
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            showDeleteDialog = false,
                            error = message ?: "Error al eliminar entrenamiento"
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
    val physicalTest: PhysicalTest? = null,
    val testResult: TestResult? = null,
    val userGender: Gender? = null,
    val currentUserId: String? = null,
    val exerciseTests: Map<String, PhysicalTest> = emptyMap(), // physicalTestId -> PhysicalTest
    val isEditMode: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null,
    val trainingCompleted: Boolean = false,
    val showResultDialog: Boolean = false,
    val showDeleteDialog: Boolean = false,
    val trainingDeleted: Boolean = false
) : UiState {
    // El entrenador solo puede editar entrenamientos que él asignó y que no estén completados
    val canEdit: Boolean
        get() = !isEditMode && training?.canBeEdited == true &&
                (currentUserId == training?.clientId || currentUserId == training?.trainerId)

    // Solo el cliente del entrenamiento puede completarlo, no el entrenador
    val canComplete: Boolean
        get() = training?.canBeEdited == true && currentUserId == training.clientId

    // Solo el cliente del entrenamiento puede registrar resultados, no el entrenador
    val canRegisterResult: Boolean
        get() = training?.canBeEdited == true && currentUserId == training.clientId

    // Permisos de eliminación:
    // - Cliente: puede eliminar sus propios entrenamientos
    // - Entrenador: solo puede eliminar entrenamientos que asignó él y que NO estén completados
    val canDelete: Boolean
        get() {
            if (currentUserId == null || training == null) return false
            return when {
                currentUserId == training.clientId -> true
                currentUserId == training.trainerId -> !training.isCompleted
                else -> false
            }
        }
}

/**
 * Events for Training Detail screen
 */
sealed class TrainingDetailEvent : UiEvent {
    data object Refresh : TrainingDetailEvent()
    data object CompleteTraining : TrainingDetailEvent()
    data class CompleteWithResult(
        val result: TestResultInput,
        val notes: String?
    ) : TrainingDetailEvent()
    data object DismissResultDialog : TrainingDetailEvent()
    data object EditTraining : TrainingDetailEvent()
    data object NavigateBack : TrainingDetailEvent()
    data object OpenDeleteDialog : TrainingDetailEvent()
    data object CloseDeleteDialog : TrainingDetailEvent()
    data object DeleteTraining : TrainingDetailEvent()
}
