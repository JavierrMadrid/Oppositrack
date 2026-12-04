package com.oppositrack.presentation.training.detail

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Attachment
import com.oppositrack.domain.model.AttachmentType
import com.oppositrack.domain.model.Comment
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.PassingCriteria
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TestResultInput
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.repository.UserRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.AddCommentUseCase
import com.oppositrack.domain.usecase.training.AddSessionMediaUseCase
import com.oppositrack.domain.usecase.training.CompleteTrainingUseCase
import com.oppositrack.domain.usecase.training.DeleteSessionMediaUseCase
import com.oppositrack.domain.usecase.training.DeleteTrainingUseCase
import com.oppositrack.domain.usecase.training.DuplicateTrainingUseCase
import com.oppositrack.domain.usecase.training.GetTrainingDetailUseCase
import com.oppositrack.domain.usecase.training.SetExerciseCompletedUseCase
import com.oppositrack.domain.usecase.training.StartTrainingSessionUseCase
import com.oppositrack.domain.usecase.training.UpdateTrainingFeedbackUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * ViewModel for Training Detail screen
 *
 * Features:
 * - Show training details (title, description, exercises, etc.)
 * - F-08 · session mode: start the session, check exercises and use a rest timer
 * - F-09 · post-session feedback: RPE + notes when the training is completed
 * - F-14 · duplicate the training into another date
 * - Complete training (with result input for TEST_SIMULATION)
 * - Navigate to edit mode
 */
class TrainingDetailViewModel(
    private val getTrainingDetailUseCase: GetTrainingDetailUseCase,
    private val completeTrainingUseCase: CompleteTrainingUseCase,
    private val deleteTrainingUseCase: DeleteTrainingUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val startTrainingSessionUseCase: StartTrainingSessionUseCase,
    private val setExerciseCompletedUseCase: SetExerciseCompletedUseCase,
    private val updateTrainingFeedbackUseCase: UpdateTrainingFeedbackUseCase,
    private val duplicateTrainingUseCase: DuplicateTrainingUseCase,
    private val addCommentUseCase: AddCommentUseCase,
    private val addSessionMediaUseCase: AddSessionMediaUseCase,
    private val deleteSessionMediaUseCase: DeleteSessionMediaUseCase,
    private val trainingRepository: TrainingRepository,
    private val userRepository: UserRepository,
    private val oppositionRepository: OppositionRepository,
    private val testResultRepository: TestResultRepository,
    private val trainingId: String,
    private val isEditMode: Boolean
) : BaseViewModel<TrainingDetailState, TrainingDetailEvent>() {

    /**
     * Tokens used to cancel the timer loops without keeping a [kotlinx.coroutines.Job]
     * reference (the base ViewModel only exposes the launch helper). Incrementing the
     * token makes the running loop exit on its next iteration.
     */
    private var sessionTickerToken = 0
    private var restTickerToken = 0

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

            // ── F-08 · modo sesión ───────────────────────────────────────────
            TrainingDetailEvent.StartSession -> startSession()
            is TrainingDetailEvent.ToggleExercise -> toggleExercise(
                exerciseId = event.exerciseId,
                completed = event.completed
            )
            is TrainingDetailEvent.SelectRestPreset -> selectRestPreset(event.seconds)
            is TrainingDetailEvent.StartRest -> startRest(event.seconds)
            TrainingDetailEvent.PauseRest -> pauseRest()
            TrainingDetailEvent.ResumeRest -> resumeRest()
            TrainingDetailEvent.ResetRest -> resetRest()
            TrainingDetailEvent.RestFinishedHandled -> updateState { copy(restFinished = false) }
            TrainingDetailEvent.DismissSessionError -> updateState { copy(sessionError = null) }

            // ── F-09 · RPE y bienestar ───────────────────────────────────────
            TrainingDetailEvent.OpenFeedbackDialog -> openFeedbackDialog()
            TrainingDetailEvent.DismissFeedbackDialog -> updateState {
                copy(showFeedbackDialog = false, feedbackError = null)
            }
            TrainingDetailEvent.SkipFeedback -> updateState {
                copy(showFeedbackDialog = false, feedbackError = null)
            }
            is TrainingDetailEvent.SaveFeedback -> saveFeedback(
                rpe = event.rpe,
                notes = event.notes,
                sleepQuality = event.sleepQuality,
                painLevel = event.painLevel,
                energyLevel = event.energyLevel
            )

            // ── F-14 · duplicar entrenamiento ────────────────────────────────
            TrainingDetailEvent.OpenDuplicateDatePicker -> updateState {
                copy(showDuplicateDatePicker = true, duplicateError = null)
            }
            TrainingDetailEvent.CloseDuplicateDatePicker -> updateState {
                copy(showDuplicateDatePicker = false, duplicateError = null)
            }
            is TrainingDetailEvent.ConfirmDuplicate -> duplicateTraining(event.date)
            TrainingDetailEvent.DuplicatedTrainingHandled -> updateState {
                copy(duplicatedTrainingId = null)
            }

            // ── P-06 · comentarios anclados ─────────────────────────────────
            is TrainingDetailEvent.UpdateCommentText -> updateState {
                copy(commentText = event.text, commentError = null)
            }
            TrainingDetailEvent.SendComment -> sendComment()

            // ── P-17 · notas de voz y vídeo ─────────────────────────────────
            is TrainingDetailEvent.UploadAttachment -> uploadAttachment(event)
            is TrainingDetailEvent.DeleteAttachment -> deleteAttachment(event.attachmentId)
            is TrainingDetailEvent.ToggleAttachmentPlayback -> toggleAttachmentPlayback(
                event.attachmentId
            )
            TrainingDetailEvent.AttachmentPlaybackFinished -> updateState {
                copy(playingAttachmentId = null)
            }
            is TrainingDetailEvent.ReportAttachmentError -> updateState {
                copy(playingAttachmentId = null, attachmentError = event.message)
            }
            TrainingDetailEvent.ClearAttachmentError -> updateState {
                copy(attachmentError = null)
            }
        }
    }

    // =========================================================================
    // CARGA
    // =========================================================================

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
                    updateState {
                        copy(
                            userGender = user?.gender,
                            currentUserId = user?.id,
                            currentUserRole = user?.role,
                            currentUserName = user?.name
                        )
                    }
                },
                onError = { _, _ ->
                    // Continue without gender
                }
            )

            trainingResult.handleResult(
                onSuccess = { training ->
                    val sessionActive = training.startedAt != null &&
                        training.status == TrainingStatus.IN_PROGRESS

                    updateState {
                        copy(
                            training = training,
                            isLoading = false,
                            attachments = training.attachments.sortedByDescending { it.createdAt },
                            elapsedSeconds = if (sessionActive) {
                                elapsedSince(training.startedAt)
                            } else {
                                0L
                            }
                        )
                    }

                    // P-17 · renueva las URLs firmadas (1 h) y los nombres de autor.
                    refreshAttachments()

                    // A session started earlier (or on another device) keeps ticking.
                    if (sessionActive) startSessionTicker()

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
        // Una sola consulta IN en lugar de N consultas por ejercicio.
        val ids = physicalTestIds.distinct()
        if (ids.isEmpty()) return

        launch {
            oppositionRepository.getPhysicalTestsByIds(ids).handleResult(
                onSuccess = { testsMap ->
                    updateState { copy(exerciseTests = testsMap) }
                },
                onError = { _, _ ->
                    // Non-critical error, continue without exercise test details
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
                }
            )
        }
    }

    // =========================================================================
    // F-08 · MODO SESIÓN
    // =========================================================================

    private fun startSession() {
        val current = state.value.training ?: return
        if (!state.value.canStartSession || state.value.isStartingSession) return

        updateState { copy(isStartingSession = true, sessionError = null) }
        launch {
            val result = startTrainingSessionUseCase(
                StartTrainingSessionUseCase.Params(trainingId = current.id)
            )
            result.handleResult(
                onSuccess = { updated ->
                    updateState {
                        copy(
                            training = updated,
                            isStartingSession = false,
                            sessionError = null,
                            elapsedSeconds = elapsedSince(updated.startedAt)
                        )
                    }
                    startSessionTicker()
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isStartingSession = false,
                            sessionError = message ?: "No se pudo iniciar la sesión"
                        )
                    }
                }
            )
        }
    }

    private fun toggleExercise(exerciseId: String, completed: Boolean) {
        val current = state.value.training ?: return
        if (!state.value.canManageSession) return
        if (exerciseId in state.value.updatingExerciseIds) return

        updateState {
            copy(
                updatingExerciseIds = updatingExerciseIds + exerciseId,
                sessionError = null
            )
        }

        launch {
            val result = setExerciseCompletedUseCase(
                SetExerciseCompletedUseCase.Params(
                    trainingId = current.id,
                    exerciseId = exerciseId,
                    completed = completed
                )
            )
            result.handleResult(
                onSuccess = { updatedExercise ->
                    updateState {
                        val exercises = training?.exercises
                            ?.map { if (it.id == updatedExercise.id) updatedExercise else it }
                            ?: emptyList()
                        copy(
                            training = training?.copy(exercises = exercises),
                            updatingExerciseIds = updatingExerciseIds - exerciseId
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            updatingExerciseIds = updatingExerciseIds - exerciseId,
                            sessionError = message ?: "No se pudo guardar el ejercicio"
                        )
                    }
                }
            )
        }
    }

    private fun selectRestPreset(seconds: Int) {
        if (seconds <= 0) return
        restTickerToken++
        updateState {
            copy(
                restDurationSeconds = seconds,
                restRemainingSeconds = seconds,
                isRestRunning = false,
                restFinished = false
            )
        }
    }

    private fun startRest(seconds: Int) {
        val duration = if (seconds > 0) seconds else state.value.restDurationSeconds
        if (duration <= 0) return
        updateState {
            copy(
                restDurationSeconds = duration,
                restRemainingSeconds = duration,
                isRestRunning = true,
                restFinished = false
            )
        }
        startRestTicker()
    }

    private fun pauseRest() {
        restTickerToken++
        updateState { copy(isRestRunning = false) }
    }

    private fun resumeRest() {
        if (state.value.isRestRunning) return
        if (state.value.restRemainingSeconds <= 0) return
        updateState { copy(isRestRunning = true, restFinished = false) }
        startRestTicker()
    }

    private fun resetRest() {
        restTickerToken++
        updateState {
            copy(
                restRemainingSeconds = restDurationSeconds,
                isRestRunning = false,
                restFinished = false
            )
        }
    }

    private fun startSessionTicker() {
        val token = ++sessionTickerToken
        launch {
            while (token == sessionTickerToken) {
                refreshElapsed()
                delay(1_000)
            }
        }
    }

    private fun stopSessionTicker() {
        sessionTickerToken++
    }

    private fun refreshElapsed() {
        updateState {
            val startedAt = training?.startedAt
            val active = training?.status == TrainingStatus.IN_PROGRESS && startedAt != null
            copy(elapsedSeconds = if (active) elapsedSince(startedAt) else elapsedSeconds)
        }
    }

    private fun startRestTicker() {
        val token = ++restTickerToken
        launch {
            while (token == restTickerToken) {
                delay(1_000)
                if (token != restTickerToken) break

                var finished = false
                updateState {
                    if (!isRestRunning) return@updateState this
                    val next = (restRemainingSeconds - 1).coerceAtLeast(0)
                    finished = next == 0
                    copy(
                        restRemainingSeconds = next,
                        isRestRunning = !finished,
                        restFinished = finished
                    )
                }
                if (finished) {
                    restTickerToken++
                    break
                }
            }
        }
    }

    /** Seconds elapsed since [startedAt], never negative. */
    private fun elapsedSince(startedAt: Instant?): Long {
        if (startedAt == null) return 0L
        return (Clock.System.now() - startedAt).inWholeSeconds.coerceAtLeast(0L)
    }

    // =========================================================================
    // COMPLETAR / ELIMINAR
    // =========================================================================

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
     *
     * F-09: after a successful completion the feedback dialog opens and the
     * screen navigates back only once the user saves or skips it.
     */
    private fun completeTrainingDirectly() {
        launch {
            updateState { copy(isLoading = true) }
            val result = completeTrainingUseCase(CompleteTrainingUseCase.Params(trainingId = trainingId))
            result.handleResult(
                onSuccess = {
                    onTrainingCompleted()
                },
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
                    onTrainingCompleted()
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
     * Shared post-completion handling: timers stop, the training is marked as
     * completed locally and the F-09 feedback dialog is shown before navigating back.
     */
    private fun onTrainingCompleted() {
        stopSessionTicker()
        restTickerToken++
        updateState {
            val previous = training
            copy(
                isLoading = false,
                training = previous?.copy(
                    status = TrainingStatus.COMPLETED,
                    completedAt = Clock.System.now()
                ),
                isRestRunning = false,
                trainingCompleted = true,
                showFeedbackDialog = true,
                feedbackRpe = previous?.rpe,
                feedbackNotes = previous?.sessionNotes.orEmpty(),
                feedbackSleepQuality = previous?.sleepQuality,
                feedbackPainLevel = previous?.painLevel,
                feedbackEnergyLevel = previous?.energyLevel,
                feedbackError = null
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
                    stopSessionTicker()
                    restTickerToken++
                    updateState {
                        copy(
                            isLoading = false,
                            isRestRunning = false,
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

    // =========================================================================
    // F-09 · RPE Y BIENESTAR
    // =========================================================================

    private fun openFeedbackDialog() {
        val previous = state.value.training ?: return
        updateState {
            copy(
                showFeedbackDialog = true,
                feedbackRpe = previous.rpe,
                feedbackNotes = previous.sessionNotes.orEmpty(),
                feedbackSleepQuality = previous.sleepQuality,
                feedbackPainLevel = previous.painLevel,
                feedbackEnergyLevel = previous.energyLevel,
                feedbackError = null
            )
        }
    }

    /**
     * Saves the whole feedback block. The three check-in values are always sent
     * (null = not registered) so editing only the RPE never clears a previous
     * check-in.
     */
    private fun saveFeedback(
        rpe: Int?,
        notes: String?,
        sleepQuality: Int?,
        painLevel: Int?,
        energyLevel: Int?
    ) {
        val current = state.value.training ?: return
        if (state.value.isSavingFeedback) return

        updateState { copy(isSavingFeedback = true, feedbackError = null) }
        launch {
            val result = updateTrainingFeedbackUseCase(
                UpdateTrainingFeedbackUseCase.Params(
                    trainingId = current.id,
                    rpe = rpe,
                    sessionNotes = notes,
                    sleepQuality = sleepQuality,
                    painLevel = painLevel,
                    energyLevel = energyLevel
                )
            )
            result.handleResult(
                onSuccess = { updated ->
                    updateState {
                        copy(
                            training = updated,
                            isSavingFeedback = false,
                            showFeedbackDialog = false,
                            feedbackRpe = updated.rpe,
                            feedbackNotes = updated.sessionNotes.orEmpty(),
                            feedbackSleepQuality = updated.sleepQuality,
                            feedbackPainLevel = updated.painLevel,
                            feedbackEnergyLevel = updated.energyLevel,
                            feedbackError = null
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSavingFeedback = false,
                            feedbackError = message
                                ?: "No se pudieron guardar tus sensaciones. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    // =========================================================================
    // F-14 · DUPLICAR ENTRENAMIENTO
    // =========================================================================

    private fun duplicateTraining(targetDate: LocalDate) {
        val current = state.value.training ?: return
        if (state.value.isDuplicating) return

        val userId = state.value.currentUserId
        if (userId.isNullOrBlank()) {
            updateState { copy(duplicateError = "No se pudo identificar tu usuario") }
            return
        }

        updateState { copy(isDuplicating = true, duplicateError = null) }
        launch {
            val target = combineDateWithSourceTime(
                date = targetDate,
                sourceDate = current.scheduledDate,
                zone = TimeZone.currentSystemDefault()
            )
            val result = duplicateTrainingUseCase(
                DuplicateTrainingUseCase.Params(
                    trainingId = current.id,
                    currentUserId = userId,
                    targetDate = target
                )
            )
            result.handleResult(
                onSuccess = { newTraining ->
                    updateState {
                        copy(
                            isDuplicating = false,
                            showDuplicateDatePicker = false,
                            duplicateError = null,
                            duplicatedTrainingId = newTraining.id
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isDuplicating = false,
                            duplicateError = message
                                ?: "No se pudo duplicar el entrenamiento"
                        )
                    }
                }
            )
        }
    }

    // =========================================================================
    // P-06 · COMENTARIOS ANCLADOS
    // =========================================================================

    /**
     * Publica un comentario en la sesión abierta y lo añade a la lista local.
     *
     * No recarga la pantalla: el comentario que devuelve el backend se añade a
     * [Training.comments], que es lo que pinta la tarjeta. Cliente y entrenador
     * pueden comentar; el backend/RLS decide si el usuario puede ver la sesión.
     */
    private fun sendComment() {
        val training = state.value.training ?: return
        if (state.value.isSendingComment) return

        val authorId = state.value.currentUserId
        if (authorId.isNullOrBlank()) {
            updateState {
                copy(commentError = "No se pudo identificar tu usuario. Vuelve a iniciar sesión.")
            }
            return
        }

        val content = state.value.commentText.trim()
        if (content.isEmpty()) {
            updateState { copy(commentError = "Escribe un comentario antes de enviarlo") }
            return
        }
        if (content.length > AddCommentUseCase.MAX_LENGTH) {
            updateState {
                copy(
                    commentError = "El comentario no puede superar los " +
                        "${AddCommentUseCase.MAX_LENGTH} caracteres"
                )
            }
            return
        }

        updateState { copy(isSendingComment = true, commentError = null) }
        launch {
            addCommentUseCase(
                AddCommentUseCase.Params(
                    trainingId = training.id,
                    authorId = authorId,
                    content = content
                )
            ).handleResult(
                onSuccess = { comment ->
                    updateState {
                        val latest = this.training ?: return@updateState this
                        copy(
                            training = latest.copy(comments = latest.comments + comment),
                            isSendingComment = false,
                            commentText = "",
                            commentError = null
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSendingComment = false,
                            commentError = message
                                ?: "No se pudo publicar el comentario. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    // =========================================================================
    // P-17 · NOTAS DE VOZ Y VÍDEO
    // =========================================================================

    /** Duración y tamaño validados también en dominio; aquí se avisa antes. */
    private fun validateAttachment(fileName: String, mimeType: String, size: Int, duration: Int?): String? {
        val normalizedMime = mimeType.substringBefore(';').trim().lowercase()
        val durationRange = AddSessionMediaUseCase.MIN_DURATION_SECONDS..
            AddSessionMediaUseCase.MAX_DURATION_SECONDS
        return when {
            fileName.isBlank() -> "El archivo no tiene nombre"
            size <= 0 -> "El archivo está vacío"
            size.toLong() > AddSessionMediaUseCase.MAX_SIZE_BYTES ->
                "El archivo no puede superar los 25 MB"
            !normalizedMime.startsWith("audio/") && !normalizedMime.startsWith("video/") ->
                "Solo se pueden adjuntar notas de voz o vídeos"
            duration != null && duration !in durationRange ->
                "La duración debe estar entre 1 y 60 segundos"
            else -> null
        }
    }

    /**
     * Sube el archivo elegido en el selector del sistema.
     *
     * El estado se mantiene mientras el caso de uso habla con Storage; la
     * pantalla pinta una barra indeterminada porque el contrato del
     * repositorio no expone progreso por bytes.
     */
    private fun uploadAttachment(event: TrainingDetailEvent.UploadAttachment) {
        if (state.value.isUploadingAttachment) return

        if (!state.value.canAttachMedia) {
            updateState {
                copy(attachmentError = "No puedes adjuntar archivos en esta sesión")
            }
            return
        }

        val userId = state.value.currentUserId
        if (userId.isNullOrBlank()) {
            updateState {
                copy(
                    attachmentError = "No se pudo identificar tu usuario. Vuelve a iniciar sesión."
                )
            }
            return
        }

        val validationError = validateAttachment(
            fileName = event.fileName,
            mimeType = event.mimeType,
            size = event.fileData.size,
            duration = event.durationSeconds
        )
        if (validationError != null) {
            updateState { copy(attachmentError = validationError) }
            return
        }

        updateState {
            copy(
                isUploadingAttachment = true,
                uploadingAttachmentName = event.fileName,
                attachmentError = null
            )
        }

        launch {
            addSessionMediaUseCase(
                AddSessionMediaUseCase.Params(
                    trainingId = trainingId,
                    uploadedBy = userId,
                    fileName = event.fileName,
                    mimeType = event.mimeType,
                    fileData = event.fileData,
                    durationSeconds = event.durationSeconds
                )
            ).handleResult(
                onSuccess = { attachment ->
                    updateState {
                        val merged = (attachments + attachment)
                            .distinctBy { it.id }
                            .sortedByDescending { it.createdAt }
                        copy(
                            training = training?.copy(attachments = merged),
                            attachments = merged,
                            attachmentAuthorNames = attachmentAuthorNames +
                                (attachment.uploadedBy to (currentUserName ?: "Tú")),
                            isUploadingAttachment = false,
                            uploadingAttachmentName = null,
                            attachmentError = null
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isUploadingAttachment = false,
                            uploadingAttachmentName = null,
                            attachmentError = message
                                ?: "No se pudo subir el archivo. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    /** Borra un adjunto propio o de la sesión (el entrenador puede borrar todos). */
    private fun deleteAttachment(attachmentId: String) {
        val attachment = state.value.attachments.firstOrNull { it.id == attachmentId } ?: return
        if (state.value.isDeletingAttachment(attachmentId)) return

        if (!state.value.canDeleteAttachment(attachment)) {
            updateState {
                copy(attachmentError = "No tienes permiso para borrar este adjunto")
            }
            return
        }

        updateState {
            copy(
                deletingAttachmentIds = deletingAttachmentIds + attachmentId,
                attachmentError = null
            )
        }

        launch {
            deleteSessionMediaUseCase(
                DeleteSessionMediaUseCase.Params(attachmentId = attachmentId)
            ).handleResult(
                onSuccess = {
                    updateState {
                        val remaining = attachments.filterNot { it.id == attachmentId }
                        copy(
                            training = training?.copy(attachments = remaining),
                            attachments = remaining,
                            deletingAttachmentIds = deletingAttachmentIds - attachmentId,
                            playingAttachmentId = if (playingAttachmentId == attachmentId) {
                                null
                            } else {
                                playingAttachmentId
                            }
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            deletingAttachmentIds = deletingAttachmentIds - attachmentId,
                            attachmentError = message ?: "No se pudo borrar el adjunto"
                        )
                    }
                }
            )
        }
    }

    /** Alterna reproducción/pausa de una nota de voz (el vídeo se abre fuera). */
    private fun toggleAttachmentPlayback(attachmentId: String) {
        val attachment = state.value.attachments.firstOrNull { it.id == attachmentId } ?: return
        if (attachment.fileType != AttachmentType.AUDIO) return

        updateState {
            copy(
                playingAttachmentId = if (playingAttachmentId == attachmentId) null else attachmentId,
                attachmentError = null
            )
        }
    }

    /**
     * Vuelve a pedir los adjuntos al repositorio para renovar las URLs firmadas
     * y resolver los nombres de autor en una sola consulta batch.
     */
    private fun refreshAttachments() {
        updateState { copy(isLoadingAttachments = true) }
        launch {
            trainingRepository.getAttachments(trainingId).handleResult(
                onSuccess = { list ->
                    val sorted = list.sortedByDescending { it.createdAt }
                    updateState {
                        copy(
                            training = training?.copy(attachments = sorted),
                            attachments = sorted,
                            isLoadingAttachments = false
                        )
                    }
                    loadAttachmentAuthors(sorted.map { it.uploadedBy })
                },
                onError = { _, _ ->
                    // Si Storage falla, se conserva lo que ya traía el detalle.
                    updateState { copy(isLoadingAttachments = false) }
                    loadAttachmentAuthors(state.value.attachments.map { it.uploadedBy })
                }
            )
        }
    }

    private fun loadAttachmentAuthors(userIds: List<String>) {
        val ids = userIds.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return

        launch {
            userRepository.getUsersByIds(ids).handleResult(
                onSuccess = { users ->
                    updateState {
                        copy(
                            attachmentAuthorNames = attachmentAuthorNames +
                                users.associate { it.id to it.name }
                        )
                    }
                },
                onError = { _, _ ->
                    // Sin nombres se cae a "Tú"/"Entrenador" en la tarjeta.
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
    val currentUserRole: UserRole? = null,
    val currentUserName: String? = null,
    val exerciseTests: Map<String, PhysicalTest> = emptyMap(), // physicalTestId -> PhysicalTest
    val isEditMode: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null,
    val trainingCompleted: Boolean = false,
    val showResultDialog: Boolean = false,
    val showDeleteDialog: Boolean = false,
    val trainingDeleted: Boolean = false,

    // ── F-08 · modo sesión ───────────────────────────────────────────────
    val isStartingSession: Boolean = false,
    val sessionError: String? = null,
    val elapsedSeconds: Long = 0L,
    val restDurationSeconds: Int = DEFAULT_REST_SECONDS,
    val restRemainingSeconds: Int = DEFAULT_REST_SECONDS,
    val isRestRunning: Boolean = false,
    val restFinished: Boolean = false,
    val updatingExerciseIds: Set<String> = emptySet(),

    // ── F-09 · RPE y bienestar ───────────────────────────────────────────
    val showFeedbackDialog: Boolean = false,
    val feedbackRpe: Int? = null,
    val feedbackNotes: String = "",
    // P-04 · check-in de 3 toques (1-5); null = sin registrar
    val feedbackSleepQuality: Int? = null,
    val feedbackPainLevel: Int? = null,
    val feedbackEnergyLevel: Int? = null,
    val isSavingFeedback: Boolean = false,
    val feedbackError: String? = null,

    // ── F-14 · duplicar entrenamiento ────────────────────────────────────
    val showDuplicateDatePicker: Boolean = false,
    val isDuplicating: Boolean = false,
    val duplicateError: String? = null,
    val duplicatedTrainingId: String? = null,

    // ── P-06 · comentarios anclados ──────────────────────────────────────
    val commentText: String = "",
    val isSendingComment: Boolean = false,
    val commentError: String? = null,

    // ── P-17 · notas de voz y vídeo ──────────────────────────────────────
    val attachments: List<Attachment> = emptyList(),
    val attachmentAuthorNames: Map<String, String> = emptyMap(),
    val isLoadingAttachments: Boolean = false,
    val isUploadingAttachment: Boolean = false,
    val uploadingAttachmentName: String? = null,
    val deletingAttachmentIds: Set<String> = emptySet(),
    val playingAttachmentId: String? = null,
    val attachmentError: String? = null
) : UiState {

    /** Comentarios anclados a esta sesión, del más antiguo al más reciente. */
    val comments: List<Comment>
        get() = training?.comments.orEmpty()

    /** Cliente o entrenador participantes pueden comentar la sesión. */
    val canComment: Boolean
        get() {
            val training = training ?: return false
            val userId = currentUserId ?: return false
            if (userId == training.clientId || userId == training.trainerId) return true
            // El entrenador actual del cliente también puede comentar; RLS valida
            // la relación exacta y devuelve error si no aplica.
            return currentUserRole == UserRole.TRAINER
        }

    /** P-17 · cliente y entrenador de la sesión pueden adjuntar audio/vídeo. */
    val canAttachMedia: Boolean
        get() {
            val training = training ?: return false
            val userId = currentUserId ?: return false
            return userId == training.clientId || userId == training.trainerId
        }

    /** P-17 · solo el uploader o el entrenador de la sesión pueden borrar. */
    fun canDeleteAttachment(attachment: Attachment): Boolean {
        val training = training ?: return false
        val userId = currentUserId ?: return false
        if (attachment.uploadedBy == userId) return true
        return userId == training.trainerId
    }

    fun isDeletingAttachment(attachmentId: String): Boolean =
        attachmentId in deletingAttachmentIds

    /** P-17 · adjuntos visibles aunque la carga inicial aún no haya terminado. */
    val hasAttachments: Boolean
        get() = attachments.isNotEmpty()

    /** Texto por encima del máximo del dominio: se avisa en el formulario. */
    val isCommentTooLong: Boolean
        get() = commentText.length > AddCommentUseCase.MAX_LENGTH

    /** Habilita "Enviar" solo con un comentario válido y sin envío en curso. */
    val canSendComment: Boolean
        get() = canComment && !isSendingComment && commentText.isNotBlank() && !isCommentTooLong

    /** True while the user is the owner (client) of this training. */
    val isClient: Boolean
        get() = currentUserId != null && training != null && currentUserId == training.clientId

    /** F-08: a session is active when it was really started and is in progress. */
    val isSessionActive: Boolean
        get() {
            val training = training ?: return false
            return training.status == TrainingStatus.IN_PROGRESS && training.startedAt != null
        }

    /** Only the client starts the session and checks exercises; the trainer just watches. */
    val canManageSession: Boolean
        get() = isClient && training?.canBeEdited == true

    val canStartSession: Boolean
        get() = canManageSession && !isSessionActive

    /** F-08: show the session card only for editable trainings owned by the client. */
    val canShowSessionCard: Boolean
        get() = isClient && training != null && training.canBeEdited && !training.isNote

    /** F-08: checks on exercises are only visible during an active client session. */
    val canCheckExercises: Boolean
        get() = canManageSession && isSessionActive

    val completedExerciseCount: Int
        get() = training?.exercises?.count { it.isCompleted } ?: 0

    val totalExerciseCount: Int
        get() = training?.exercises?.size ?: 0

    /** F-09: the feedback card is shown for completed, non-note trainings. */
    val canShowFeedbackCard: Boolean
        get() {
            val training = training ?: return false
            return training.isCompleted && !training.isNote
        }

    /** F-14: notes cannot be duplicated and only participants can do it. */
    val canDuplicate: Boolean
        get() {
            val training = training ?: return false
            val userId = currentUserId ?: return false
            if (training.isNote) return false
            if (userId == training.clientId || userId == training.trainerId) return true
            // El entrenador actual del cliente también puede duplicar; el caso
            // de uso valida la relación exacta y devuelve un error si no aplica.
            return currentUserRole == UserRole.TRAINER
        }

    val canEdit: Boolean
        get() = !isEditMode && training?.canBeEdited == true &&
                (currentUserId == training.clientId || currentUserId == training.trainerId)

    val canComplete: Boolean
        get() = training?.canBeEdited == true && currentUserId == training.clientId

    val canRegisterResult: Boolean
        get() = training?.canBeEdited == true && currentUserId == training.clientId

    val canDelete: Boolean
        get() {
            if (currentUserId == null || training == null) return false
            return when {
                currentUserId == training.clientId -> true
                currentUserId == training.trainerId -> !training.isCompleted
                else -> false
            }
        }

    companion object {
        const val DEFAULT_REST_SECONDS = 60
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

    // F-08 · modo sesión
    data object StartSession : TrainingDetailEvent()
    data class ToggleExercise(
        val exerciseId: String,
        val completed: Boolean
    ) : TrainingDetailEvent()
    data class SelectRestPreset(val seconds: Int) : TrainingDetailEvent()
    data class StartRest(val seconds: Int) : TrainingDetailEvent()
    data object PauseRest : TrainingDetailEvent()
    data object ResumeRest : TrainingDetailEvent()
    data object ResetRest : TrainingDetailEvent()
    data object RestFinishedHandled : TrainingDetailEvent()
    data object DismissSessionError : TrainingDetailEvent()

    // F-09 · RPE y bienestar
    data object OpenFeedbackDialog : TrainingDetailEvent()
    data object DismissFeedbackDialog : TrainingDetailEvent()
    data object SkipFeedback : TrainingDetailEvent()
    data class SaveFeedback(
        val rpe: Int?,
        val notes: String?,
        // P-04 · se envían siempre los 3 valores actuales del check-in
        val sleepQuality: Int? = null,
        val painLevel: Int? = null,
        val energyLevel: Int? = null
    ) : TrainingDetailEvent()

    // F-14 · duplicar entrenamiento
    data object OpenDuplicateDatePicker : TrainingDetailEvent()
    data object CloseDuplicateDatePicker : TrainingDetailEvent()
    data class ConfirmDuplicate(val date: LocalDate) : TrainingDetailEvent()
    data object DuplicatedTrainingHandled : TrainingDetailEvent()

    // P-06 · comentarios anclados
    data class UpdateCommentText(val text: String) : TrainingDetailEvent()
    data object SendComment : TrainingDetailEvent()

    // P-17 · notas de voz y vídeo
    data class UploadAttachment(
        val fileName: String,
        val mimeType: String,
        val fileData: ByteArray,
        val durationSeconds: Int? = null
    ) : TrainingDetailEvent()
    data class DeleteAttachment(val attachmentId: String) : TrainingDetailEvent()
    data class ToggleAttachmentPlayback(val attachmentId: String) : TrainingDetailEvent()
    data object AttachmentPlaybackFinished : TrainingDetailEvent()
    data class ReportAttachmentError(val message: String) : TrainingDetailEvent()
    data object ClearAttachmentError : TrainingDetailEvent()
}