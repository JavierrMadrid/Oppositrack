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
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.CompleteTrainingUseCase
import com.oppositrack.domain.usecase.training.GetTrainingDetailUseCase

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
        }
    }

    private fun loadTrainingDetail() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            // Load user gender first
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    updateState { copy(userGender = user?.gender) }
                },
                onError = { _, _ ->
                    // Continue without gender
                }
            )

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

                    // Load physical test details if this is a TEST_SIMULATION
                    if (training.isTestSimulation && training.physicalTestId != null) {
                        loadPhysicalTestDetails(training.physicalTestId)
                    }

                    // Load test result if training is completed and has a result
                    if (training.isTestSimulation && training.isCompleted) {
                        loadTestResult(training.id)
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
                    // Non-critical error, just log it
                    println("Warning: Could not load physical test details")
                }
            )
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
                    println("Info: No test result found for this training")
                }
            )
        }
    }

    /**
     * Handle complete training button click
     * For TEST_SIMULATION, show result input dialog
     * For FREE training, complete immediately
     */
    private fun handleCompleteTraining() {
        val training = state.value.training ?: return

        if (training.isTestSimulation) {
            // Show result input dialog
            updateState { copy(showResultDialog = true) }
        } else {
            // Complete immediately for FREE training
            completeTrainingWithResult(null, null)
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
}

/**
 * State for Training Detail screen
 */
data class TrainingDetailState(
    val training: Training? = null,
    val physicalTest: PhysicalTest? = null,
    val testResult: TestResult? = null,
    val userGender: Gender? = null,
    val isEditMode: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null,
    val trainingCompleted: Boolean = false,
    val showResultDialog: Boolean = false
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
    data class CompleteWithResult(
        val result: TestResultInput,
        val notes: String?
    ) : TrainingDetailEvent()
    data object DismissResultDialog : TrainingDetailEvent()
    data object EditTraining : TrainingDetailEvent()
    data object NavigateBack : TrainingDetailEvent()
}
