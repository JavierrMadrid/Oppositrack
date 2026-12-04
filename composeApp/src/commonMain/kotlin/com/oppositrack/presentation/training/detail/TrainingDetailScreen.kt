package com.oppositrack.presentation.training.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingFlat
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.Attachment
import com.oppositrack.domain.model.Comment
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.PassingCriteria
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingExercise
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.model.displayName
import com.oppositrack.presentation.adjustment.CreateAdjustmentRequestDialog
import com.oppositrack.presentation.components.CommentComposer
import com.oppositrack.presentation.components.CommentItem
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.components.ResultInputDialog
import com.oppositrack.presentation.components.TrainerSeal
import com.oppositrack.presentation.components.trainerSealText
import com.oppositrack.presentation.motion.CompletionMillis
import com.oppositrack.presentation.motion.motionDurationMillis
import com.oppositrack.presentation.motion.rememberReduceMotionEnabled
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.util.MediaKind
import com.oppositrack.presentation.util.rememberAudioPlayer
import com.oppositrack.presentation.util.rememberMediaPickerLauncher
import com.oppositrack.presentation.util.rememberUrlOpener
import kotlinx.datetime.TimeZone
import kotlinx.coroutines.launch
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Training Detail screen
 *
 * Shows detailed information about a training session
 * with options to complete or edit
 *
 * @param trainingId ID of the training to display
 * @param isEditMode Whether the screen is opened in edit mode (from HomeScreen)
 * @param onNavigateBack Callback to navigate back
 * @param onNavigateToEdit Callback to navigate to edit mode (if not already in edit mode)
 * @param onNavigateToRecordResult Callback to navigate to record result screen
 * @param onNavigateToTrainingDetail Callback to open the detail of a duplicated training (F-14)
 * @param onNavigateToFullSimulationSummary Callback to open the global summary of a full
 *   simulation (F-04). Receives (groupId, clientId) of the training.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainingDetailScreen(
    trainingId: String,
    isEditMode: Boolean,
    onNavigateBack: () -> Unit,
    onNavigateToEdit: (() -> Unit)? = null,
    onNavigateToEditSimulation: (() -> Unit)? = null,
    onNavigateToRecordResult: ((String, String, String, String) -> Unit)? = null, // (physicalTestId, testName, testUnit, trainingId)
    onNavigateToTrainingDetail: ((String) -> Unit)? = null,
    onNavigateToFullSimulationSummary: ((groupId: String, clientId: String) -> Unit)? = null
) {
    val viewModel = koinViewModel<TrainingDetailViewModel> {
        parametersOf(trainingId, isEditMode)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // P-07 · diálogo "Pedir ajuste" del cliente sobre esta sesión
    var showAdjustmentRequest by remember { mutableStateOf(false) }

    // P-17 · selector de audio/vídeo, reproductor y apertura externa
    var attachmentPendingDelete by remember { mutableStateOf<Attachment?>(null) }
    val audioPlayer = rememberAudioPlayer(
        onCompleted = { viewModel.onEvent(TrainingDetailEvent.AttachmentPlaybackFinished) },
        onError = { viewModel.onEvent(TrainingDetailEvent.ReportAttachmentError(it)) }
    )
    val openUrl = rememberUrlOpener(
        onError = { viewModel.onEvent(TrainingDetailEvent.ReportAttachmentError(it)) }
    )
    val mediaPicker = rememberMediaPickerLauncher(
        onPicked = { picked ->
            viewModel.onEvent(
                TrainingDetailEvent.UploadAttachment(
                    fileName = picked.fileName,
                    mimeType = picked.mimeType,
                    fileData = picked.fileData,
                    durationSeconds = picked.durationSeconds
                )
            )
        },
        onError = { viewModel.onEvent(TrainingDetailEvent.ReportAttachmentError(it)) }
    )

    // El ViewModel decide qué suena; esta composición solo obedece.
    LaunchedEffect(state.playingAttachmentId) {
        val playingId = state.playingAttachmentId
        val attachment = state.attachments.firstOrNull { it.id == playingId }
        if (attachment == null) {
            audioPlayer.stop()
        } else {
            audioPlayer.play(attachment.fileUrl)
        }
    }

    // Refresh data when returning from EditTrainingScreen
    LaunchedEffect(Unit) {
        viewModel.onEvent(TrainingDetailEvent.Refresh)
    }

    // Navigate back when training is completed or deleted.
    // F-09: while the feedback dialog is open we stay here, so the user can
    // register their RPE/notes (or skip) before leaving.
    LaunchedEffect(state.trainingCompleted, state.trainingDeleted, state.showFeedbackDialog) {
        if (state.trainingDeleted || (state.trainingCompleted && !state.showFeedbackDialog)) {
            onNavigateBack()
        }
    }

    // F-14: open the detail of the freshly duplicated training.
    LaunchedEffect(state.duplicatedTrainingId) {
        val newTrainingId = state.duplicatedTrainingId
        if (newTrainingId != null) {
            onNavigateToTrainingDetail?.invoke(newTrainingId)
            viewModel.onEvent(TrainingDetailEvent.DuplicatedTrainingHandled)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Detalle del Entrenamiento") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                },
                actions = {
                    // F-14: duplicate training (not available for notes)
                    if (state.canDuplicate && !state.isLoading) {
                        IconButton(
                            onClick = {
                                viewModel.onEvent(TrainingDetailEvent.OpenDuplicateDatePicker)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Duplicar entrenamiento"
                            )
                        }
                    }

                    // Delete button
                    if (state.canDelete && !state.isLoading) {
                        IconButton(
                            onClick = {
                                viewModel.onEvent(TrainingDetailEvent.OpenDeleteDialog)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Eliminar entrenamiento",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            // Bottom action buttons
            if (state.training != null && !state.isLoading) {
                BottomActionBar(
                    training = state.training!!,
                    canEdit = state.canEdit,
                    canComplete = state.canComplete,
                    onCompleteClick = {
                        viewModel.onEvent(TrainingDetailEvent.CompleteTraining)
                    },
                    onEditClick = {
                        viewModel.onEvent(TrainingDetailEvent.EditTraining)
                        if (state.training?.isTestSimulation == true) {
                            onNavigateToEditSimulation?.invoke()
                        } else {
                            onNavigateToEdit?.invoke()
                        }
                    }
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                state.error != null -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Text(
                            text = state.error!!,
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                state.training != null -> {
                    TrainingDetailContent(
                        state = state,
                        onEvent = viewModel::onEvent,
                        onRecordResult = onNavigateToRecordResult,
                        onNavigateToFullSimulationSummary = onNavigateToFullSimulationSummary,
                        onRequestAdjustment = { showAdjustmentRequest = true },
                        onAttachMedia = mediaPicker,
                        onOpenAttachment = { openUrl(it.fileUrl) },
                        onRequestDeleteAttachment = { attachmentPendingDelete = it },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    // Show result input dialog for TEST_SIMULATION
    state.physicalTest?.let { physicalTest ->
        if (state.showResultDialog && state.training != null) {
            ResultInputDialog(
                testName = physicalTest.name,
                testUnit = physicalTest.measurementUnit,
                physicalTest = physicalTest,
                userGender = state.userGender,
                onDismiss = {
                    viewModel.onEvent(TrainingDetailEvent.DismissResultDialog)
                },
                onConfirm = { result, notes ->
                    viewModel.onEvent(
                        TrainingDetailEvent.CompleteWithResult(result, notes)
                    )
                }
            )
        }
    }

    // Delete confirmation dialog
    if (state.showDeleteDialog && state.training != null) {
        AlertDialog(
            onDismissRequest = {
                viewModel.onEvent(TrainingDetailEvent.CloseDeleteDialog)
            },
            title = { Text("Eliminar entrenamiento") },
            text = {
                Text(
                    "¿Estás seguro de que quieres eliminar \"${state.training!!.title}\"?\n\n" +
                    "Esta acción no se puede deshacer. Se eliminarán todos los ejercicios asociados."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.onEvent(TrainingDetailEvent.DeleteTraining)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.onEvent(TrainingDetailEvent.CloseDeleteDialog)
                    }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    // F-09 · RPE + notes dialog (after completing, or editing them later)
    if (state.showFeedbackDialog) {
        SessionFeedbackDialog(
            initialRpe = state.feedbackRpe,
            initialNotes = state.feedbackNotes,
            initialSleepQuality = state.feedbackSleepQuality,
            initialPainLevel = state.feedbackPainLevel,
            initialEnergyLevel = state.feedbackEnergyLevel,
            isSaving = state.isSavingFeedback,
            isPostCompletion = state.trainingCompleted && !state.trainingDeleted,
            error = state.feedbackError,
            onSave = { rpe, notes, sleepQuality, painLevel, energyLevel ->
                viewModel.onEvent(
                    TrainingDetailEvent.SaveFeedback(
                        rpe = rpe,
                        notes = notes,
                        sleepQuality = sleepQuality,
                        painLevel = painLevel,
                        energyLevel = energyLevel
                    )
                )
            },
            onSkip = {
                viewModel.onEvent(TrainingDetailEvent.SkipFeedback)
            }
        )
    }

    // P-07 · pedir un ajuste sobre esta sesión (solo cliente)
    if (showAdjustmentRequest) {
        CreateAdjustmentRequestDialog(
            trainingId = trainingId,
            onDismiss = { showAdjustmentRequest = false },
            onSent = {
                showAdjustmentRequest = false
                scope.launch {
                    snackbarHostState.showSnackbar("Solicitud enviada a tu entrenador")
                }
            }
        )
    }

    // F-14 · duplicate training date picker
    if (state.showDuplicateDatePicker && state.training != null) {
        DuplicateTrainingDatePickerDialog(
            initialDate = defaultDuplicateDate(
                sourceDate = state.training!!.scheduledDate,
                now = Clock.System.now()
            ),
            isDuplicating = state.isDuplicating,
            error = state.duplicateError,
            onConfirm = { date ->
                viewModel.onEvent(TrainingDetailEvent.ConfirmDuplicate(date))
            },
            onDismiss = {
                viewModel.onEvent(TrainingDetailEvent.CloseDuplicateDatePicker)
            }
        )
    }

    // P-17 · confirmación de borrado de un adjunto
    attachmentPendingDelete?.let { attachment ->
        AlertDialog(
            onDismissRequest = { attachmentPendingDelete = null },
            title = { Text("Eliminar adjunto") },
            text = {
                Text(
                    "¿Quieres eliminar «${attachment.fileName}»?\n\n" +
                        "Esta acción no se puede deshacer."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        attachmentPendingDelete = null
                        viewModel.onEvent(TrainingDetailEvent.DeleteAttachment(attachment.id))
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { attachmentPendingDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

/**
 * Main content showing training details
 */
@Composable
private fun TrainingDetailContent(
    state: TrainingDetailState,
    onEvent: (TrainingDetailEvent) -> Unit,
    onRecordResult: ((String, String, String, String) -> Unit)?,
    onNavigateToFullSimulationSummary: ((String, String) -> Unit)?,
    onRequestAdjustment: () -> Unit,
    onAttachMedia: (MediaKind) -> Unit,
    onOpenAttachment: (Attachment) -> Unit,
    onRequestDeleteAttachment: (Attachment) -> Unit,
    modifier: Modifier = Modifier
) {
    val training = state.training ?: return
    val physicalTest = state.physicalTest
    val testResult = state.testResult
    val userGender = state.userGender
    val exerciseTests = state.exerciseTests
    val canRegisterResult = state.canRegisterResult
    val scrollState = rememberScrollState()

    // V-07 · un solo observador de «reducir movimiento» para toda la pantalla.
    val reduceMotion = rememberReduceMotionEnabled()

    Column(
        modifier = modifier
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Title and Type
        ModernCard {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Training type badge
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = when (training.trainingType) {
                            TrainingType.FREE -> "Entrenamiento Libre"
                            TrainingType.TEST_SIMULATION -> "Simulación de Prueba"
                            TrainingType.TRAINER_ASSIGNED -> "Asignado por Entrenador"
                            TrainingType.NOTE -> "Nota"
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Title
                Text(
                    text = training.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )

                // P-02 · sello del entrenador (solo cuando lo ve el cliente)
                trainerSealText(training, isTrainerView = !state.isClient)?.let { sealText ->
                    TrainerSeal(text = sealText)
                }

                // Description
                if (!training.description.isNullOrBlank()) {
                    Text(
                        text = training.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // F-03 · esta prueba forma parte de un simulacro completo
        if (training.isPartOfSimulationGroup) {
            val groupId = training.simulationGroupId
            val openSummary: (() -> Unit)? = if (groupId != null) {
                onNavigateToFullSimulationSummary?.let { navigate ->
                    { navigate(groupId, training.clientId) }
                }
            } else {
                null
            }
            FullSimulationGroupCard(onOpenSummary = openSummary)
        }

        // F-08 · Session mode card (client only, not for completed trainings)
        if (state.canShowSessionCard) {
            SessionCard(
                isActive = state.isSessionActive,
                isStarting = state.isStartingSession,
                elapsedSeconds = state.elapsedSeconds,
                completedExercises = state.completedExerciseCount,
                totalExercises = state.totalExerciseCount,
                restDurationSeconds = state.restDurationSeconds,
                restRemainingSeconds = state.restRemainingSeconds,
                isRestRunning = state.isRestRunning,
                restFinished = state.restFinished,
                error = state.sessionError,
                onStartSession = { onEvent(TrainingDetailEvent.StartSession) },
                onSelectPreset = { onEvent(TrainingDetailEvent.SelectRestPreset(it)) },
                onStartRest = { onEvent(TrainingDetailEvent.StartRest(state.restDurationSeconds)) },
                onPauseRest = { onEvent(TrainingDetailEvent.PauseRest) },
                onResumeRest = { onEvent(TrainingDetailEvent.ResumeRest) },
                onResetRest = { onEvent(TrainingDetailEvent.ResetRest) },
                onRestFinishedHandled = { onEvent(TrainingDetailEvent.RestFinishedHandled) }
            )
        }

        // Template Info Section (only for TRAINER_ASSIGNED trainings with template metadata)
        if (training.trainingType == TrainingType.TRAINER_ASSIGNED &&
            (training.difficulty != null || training.category != null || training.estimatedDuration != null)
        ) {
            TemplateInfoSection(
                difficulty = training.difficulty,
                category = training.category,
                estimatedDuration = training.estimatedDuration
            )
        }

        // Details Card
        ModernCard {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Detalles",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                HorizontalDivider()

                // Scheduled Date and Time
                DetailRow(
                    icon = Icons.Default.Event,
                    label = "Fecha y hora",
                    value = formatDateTime(training.scheduledDate)
                )

                // Status
                DetailRow(
                    icon = Icons.Default.Flag,
                    label = "Estado",
                    value = when (training.status) {
                        TrainingStatus.SCHEDULED -> "Programado"
                        TrainingStatus.IN_PROGRESS -> "En Progreso"
                        TrainingStatus.COMPLETED -> "Completado"
                        TrainingStatus.MISSED -> "Perdido"
                        TrainingStatus.CANCELLED -> "Cancelado"
                    },
                    valueColor = when (training.status) {
                        TrainingStatus.SCHEDULED -> MaterialTheme.colorScheme.secondary
                        TrainingStatus.IN_PROGRESS -> MaterialTheme.colorScheme.primary
                        TrainingStatus.COMPLETED -> MaterialTheme.colorScheme.tertiary
                        TrainingStatus.MISSED -> MaterialTheme.colorScheme.error
                        TrainingStatus.CANCELLED -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                // Exercises count or Passing criteria for TEST_SIMULATION
                if (training.trainingType == TrainingType.TEST_SIMULATION && physicalTest != null) {
                    val criteria = when (userGender) {
                        com.oppositrack.domain.model.Gender.MALE -> physicalTest.passingCriteriaMale
                        com.oppositrack.domain.model.Gender.FEMALE -> physicalTest.passingCriteriaFemale
                        null -> physicalTest.passingCriteriaMale // Default to male if gender not set
                    }

                    DetailRow(
                        icon = Icons.Default.CheckCircle,
                        label = "Criterio de aptitud",
                        value = criteria?.let { formatPassingCriteria(it, physicalTest.measurementUnit) } ?: "No especificado"
                    )
                } else {
                    DetailRow(
                        icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                        label = "Ejercicios",
                        value = "${training.exercises.size} ejercicio${if (training.exercises.size != 1) "s" else ""}"
                    )
                }
            }
        }

        // P-07 · el cliente puede avisar a su entrenador sobre esta sesión
        if (state.isClient && !training.isCompleted && training.trainingType != TrainingType.NOTE) {
            AdjustmentRequestCard(onRequestAdjustment = onRequestAdjustment)
        }

        // F-09 · Feedback of a completed training
        if (state.canShowFeedbackCard) {
            SessionFeedbackCard(
                rpe = training.rpe,
                notes = training.sessionNotes,
                canEdit = state.isClient,
                onEdit = { onEvent(TrainingDetailEvent.OpenFeedbackDialog) },
                sleepQuality = training.sleepQuality,
                painLevel = training.painLevel,
                energyLevel = training.energyLevel
            )
        }

        // P-06 · comentarios anclados a la sesión (cliente y entrenador)
        CommentsCard(
            comments = state.comments,
            commentText = state.commentText,
            isSending = state.isSendingComment,
            error = state.commentError,
            canComment = state.canComment,
            onTextChange = { onEvent(TrainingDetailEvent.UpdateCommentText(it)) },
            onSend = { onEvent(TrainingDetailEvent.SendComment) }
        )

        // P-17 · notas de voz y vídeo de la sesión
        if (state.hasAttachments || state.canAttachMedia || state.isUploadingAttachment) {
            AttachmentsCard(
                attachments = state.attachments,
                authorNames = state.attachmentAuthorNames,
                training = training,
                currentUserId = state.currentUserId,
                canAttach = state.canAttachMedia,
                isLoading = state.isLoadingAttachments,
                isUploading = state.isUploadingAttachment,
                uploadingFileName = state.uploadingAttachmentName,
                deletingIds = state.deletingAttachmentIds,
                playingAttachmentId = state.playingAttachmentId,
                error = state.attachmentError,
                onAttach = onAttachMedia,
                onPlayAudio = { onEvent(TrainingDetailEvent.ToggleAttachmentPlayback(it.id)) },
                onOpen = onOpenAttachment,
                onDelete = onRequestDeleteAttachment,
                onDismissError = { onEvent(TrainingDetailEvent.ClearAttachmentError) }
            )
        }

        // Exercises Card (if any)
        if (training.exercises.isNotEmpty()) {
            ModernCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Ejercicios",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    HorizontalDivider()

                    training.exercises.forEachIndexed { index, exercise ->
                        val physicalTest = exercise.physicalTestId?.let { exerciseTests[it] }

                        ExerciseCard(
                            index = index,
                            exercise = exercise,
                            physicalTest = physicalTest,
                            userGender = userGender,
                            canRegisterResult = canRegisterResult,
                            trainingId = training.id,
                            onRecordResult = onRecordResult,
                            showCheck = state.canCheckExercises,
                            isUpdating = exercise.id in state.updatingExerciseIds,
                            reduceMotion = reduceMotion,
                            onToggleCompleted = { completed ->
                                onEvent(
                                    TrainingDetailEvent.ToggleExercise(
                                        exerciseId = exercise.id,
                                        completed = completed
                                    )
                                )
                            }
                        )

                        if (index < training.exercises.size - 1) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        }
                    }
                }
            }
        }

        // Test Result Card (if available)
        if (testResult != null && physicalTest != null) {
            ModernCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Resultado de la Prueba",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    HorizontalDivider()

                    // Test name
                    Text(
                        text = physicalTest.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )

                    // Result value
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Resultado:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatTestResultValue(testResult.value, physicalTest.measurementUnit),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Passed status
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (testResult.passed) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (testResult.passed) "✓ Aprobado" else "✗ No Aprobado",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (testResult.passed) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                }
                            )
                        }
                    }

                    // Notes (if any)
                    if (!testResult.notes.isNullOrBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Notas:",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = testResult.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Bottom spacer for action buttons
        Spacer(modifier = Modifier.height(80.dp))
    }
}

/**
 * P-06 · tarjeta "Comentarios" de la sesión.
 *
 * Lista los comentarios con autor, fecha y contenido. Cliente y entrenador
 * tienen el campo de alta; si el usuario no participa en la sesión, la tarjeta
 * solo muestra lo que ya haya y el campo desaparece.
 */
@Composable
private fun CommentsCard(
    comments: List<Comment>,
    commentText: String,
    isSending: Boolean,
    error: String?,
    canComment: Boolean,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit
) {
    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Comment,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconMedium),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Comentarios",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (comments.isNotEmpty()) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = comments.size.toString(),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            HorizontalDivider()

            if (comments.isEmpty()) {
                Text(
                    text = "Todavía no hay comentarios en esta sesión.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                comments.forEachIndexed { index, comment ->
                    CommentItem(comment = comment)
                    if (index < comments.lastIndex) HorizontalDivider()
                }
            }

            if (canComment) {
                HorizontalDivider()
                CommentComposer(
                    text = commentText,
                    onTextChange = onTextChange,
                    onSend = onSend,
                    isSending = isSending,
                    error = error,
                    placeholder = "Comenta la sesión con tu entrenador…"
                )
            }
        }
    }
}

/**
 * F-03 · tarjeta que enlaza una prueba del simulacro con su resumen global.
 *
 * El botón solo se muestra cuando la pantalla recibe el callback de navegación;
 * así el componente sigue siendo compatible con usos que no navegan.
 */
@Composable
private fun FullSimulationGroupCard(onOpenSummary: (() -> Unit)?) {
    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(Sizes.touchTarget),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Checklist,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.iconMedium),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    Text(
                        text = "Simulacro completo",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Esta prueba forma parte de un simulacro. Consulta el resultado global de todas las pruebas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (onOpenSummary != null) {
                OutlinedButton(
                    onClick = onOpenSummary,
                    modifier = Modifier.fillMaxWidth(),
                    shape = ButtonShape
                ) {
                    Text("Ver resumen")
                }
            }
        }
    }
}

/**
 * Detail row component
 */
@Composable
private fun DetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(36.dp),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = valueColor,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * Bottom action bar with Complete and Edit buttons
 */
@Composable
private fun BottomActionBar(
    training: Training,
    canEdit: Boolean,
    canComplete: Boolean = true,
    onCompleteClick: () -> Unit,
    onEditClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Edit button
            OutlinedButton(
                onClick = onEditClick,
                modifier = Modifier.weight(1f),
                shape = ButtonShape,
                enabled = canEdit,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.primary,
                    disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Editar",
                    modifier = Modifier.padding(vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Complete button (only show if not already completed, and only for the client)
            if (!training.isCompleted && canComplete) {
                Button(
                    onClick = onCompleteClick,
                    modifier = Modifier.weight(1f),
                    shape = ButtonShape,
                    enabled = canComplete,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Completar",
                        modifier = Modifier.padding(vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * P-07 · tarjeta desde la que el cliente pide un ajuste de esta sesión.
 *
 * Vive en el detalle del entrenamiento porque la solicitud se ancla a la
 * sesión concreta ([trainingId] se pasa al caso de uso desde el diálogo).
 */
@Composable
private fun AdjustmentRequestCard(
    onRequestAdjustment: () -> Unit
) {
    ModernCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Icon(
                imageVector = Icons.Default.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(Sizes.iconLarge)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                Text(
                    text = "¿Necesitas un ajuste?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Si hoy no puedes, te duele algo o quieres cambiar la carga, avisa a tu entrenador.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(Spacing.md))

        OutlinedButton(
            onClick = onRequestAdjustment,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Sizes.buttonMinHeight),
            shape = ButtonShape
        ) {
            Text("Pedir ajuste")
        }
    }
}

/**
 * Template info section showing difficulty, category, and estimated duration
 * Only shown for TRAINER_ASSIGNED trainings
 */
@Composable
private fun TemplateInfoSection(
    difficulty: TemplateDifficulty?,
    category: TemplateCategory?,
    estimatedDuration: Int?
) {
    ModernCard {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Información general",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            HorizontalDivider()

            // Difficulty
            if (difficulty != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when (difficulty) {
                            TemplateDifficulty.BEGINNER -> Icons.AutoMirrored.Filled.TrendingDown
                            TemplateDifficulty.INTERMEDIATE -> Icons.AutoMirrored.Filled.TrendingFlat
                            TemplateDifficulty.ADVANCED -> Icons.AutoMirrored.Filled.TrendingUp
                        },
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Dificultad",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val difficultyContainer = when (difficulty) {
                            TemplateDifficulty.BEGINNER -> MaterialTheme.colorScheme.tertiaryContainer
                            TemplateDifficulty.INTERMEDIATE -> MaterialTheme.colorScheme.secondaryContainer
                            TemplateDifficulty.ADVANCED -> MaterialTheme.colorScheme.errorContainer
                        }
                        val difficultyContent = when (difficulty) {
                            TemplateDifficulty.BEGINNER -> MaterialTheme.colorScheme.onTertiaryContainer
                            TemplateDifficulty.INTERMEDIATE -> MaterialTheme.colorScheme.onSecondaryContainer
                            TemplateDifficulty.ADVANCED -> MaterialTheme.colorScheme.onErrorContainer
                        }
                        Surface(
                            color = difficultyContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = difficulty.displayName(),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = difficultyContent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Category
            if (category != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Category,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Categoría",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = category.displayName(),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Estimated Duration
            if (estimatedDuration != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Duración Estimada",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$estimatedDuration minutos",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

/**
 * Format Instant to "dd/MM/yyyy HH:mm" string
 */
private fun formatDateTime(instant: Instant): String {
    val localDateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())
    val day = localDateTime.day.toString().padStart(2, '0')
    val month = localDateTime.month.number.toString().padStart(2, '0')
    val year = localDateTime.year
    val hour = localDateTime.hour.toString().padStart(2, '0')
    val minute = localDateTime.minute.toString().padStart(2, '0')
    return "$day/$month/$year $hour:$minute"
}

/**
 * Format test result value based on measurement unit
 */
private fun formatTestResultValue(value: Double, unit: com.oppositrack.domain.model.TestUnit): String {
    return when (unit) {
        com.oppositrack.domain.model.TestUnit.TIME -> {
            val hours = (value / 3600).toInt()
            val minutes = ((value % 3600) / 60).toInt()
            val seconds = value % 60
            val secondsText = if (seconds % 1.0 == 0.0) {
                seconds.toInt().toString()
            } else {
                ((seconds * 10).toInt() / 10.0).toString()
            }
            buildString {
                if (hours > 0) append("${hours}h ")
                if (minutes > 0 || hours > 0) append("${minutes}m ")
                append("${secondsText}s")
            }.trim()
        }
        com.oppositrack.domain.model.TestUnit.REPETITIONS -> "${value.toInt()} repeticiones"
        com.oppositrack.domain.model.TestUnit.DISTANCE -> "${(value * 100).toInt() / 100.0} m"
        com.oppositrack.domain.model.TestUnit.POINTS -> "${(value * 10).toInt() / 10.0} puntos"
        com.oppositrack.domain.model.TestUnit.CENTIMETERS -> "${value.toInt()} cm"
    }
}

/**
 * Format passing criteria based on measurement unit
 */
private fun formatPassingCriteria(criteria: com.oppositrack.domain.model.PassingCriteria, unit: com.oppositrack.domain.model.TestUnit): String {
    return when {
        // If target value exists, use it (e.g., "10 puntos")
        criteria.targetValue != null -> formatTestResultValue(criteria.targetValue, unit)

        // If minValue exists and maxValue exists (range)
        criteria.minValue != null && criteria.maxValue != null -> {
            val minFormatted = formatTestResultValue(criteria.minValue, unit)
            val maxFormatted = formatTestResultValue(criteria.maxValue, unit)
            "Entre $minFormatted y $maxFormatted"
        }

        // If only minValue exists (minimum required)
        criteria.minValue != null -> {
            val formatted = formatTestResultValue(criteria.minValue, unit)
            "Mínimo $formatted"
        }

        // If only maxValue exists (maximum allowed)
        criteria.maxValue != null -> {
            val formatted = formatTestResultValue(criteria.maxValue, unit)
            "Máximo $formatted"
        }

        else -> "No especificado"
    }
}

/**
 * Expandable Exercise Card
 * Shows exercise details with expand/collapse functionality
 */
@Composable
private fun ExerciseCard(
    index: Int,
    exercise: TrainingExercise,
    physicalTest: PhysicalTest?,
    userGender: Gender?,
    canRegisterResult: Boolean,
    trainingId: String,
    onRecordResult: ((String, String, String, String) -> Unit)?,
    showCheck: Boolean = false,
    isUpdating: Boolean = false,
    reduceMotion: Boolean = false,
    onToggleCompleted: (Boolean) -> Unit = {}
) {
    var isExpanded by remember { mutableStateOf(false) }
    val completed = exercise.isCompleted

    // V-07 · al marcar el ejercicio, el check da un golpe de escala breve
    // (0,85 → 1). No se anima en la primera composición —los ya completados no
    // deben «saltar» al abrir la pantalla— ni cuando se pide reducir movimiento.
    val checkScale = remember(exercise.id) { Animatable(1f) }
    var wasCompleted by remember(exercise.id) { mutableStateOf(completed) }
    LaunchedEffect(completed) {
        val justCompleted = completed && !wasCompleted
        wasCompleted = completed
        if (justCompleted && !reduceMotion) {
            checkScale.snapTo(0.85f)
            checkScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = motionDurationMillis(CompletionMillis, reduceMotion),
                    easing = FastOutSlowInEasing
                )
            )
        } else {
            checkScale.snapTo(1f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { isExpanded = !isExpanded },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // CABECERA
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // F-08: check control (its own click area, so it never toggles expansion)
            if (showCheck) {
                Box(
                    modifier = Modifier.size(Sizes.touchTarget),
                    contentAlignment = Alignment.Center
                ) {
                    if (isUpdating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Sizes.iconMedium),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Checkbox(
                            checked = completed,
                            onCheckedChange = { onToggleCompleted(it) },
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = checkScale.value
                                    scaleY = checkScale.value
                                }
                                .semantics {
                                    contentDescription =
                                        "Ejercicio ${index + 1}: ${exercise.exerciseName}"
                                }
                        )
                    }
                }
                Spacer(modifier = Modifier.width(Spacing.xs))
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Título
                Text(
                    text = "${index + 1}. ${exercise.exerciseName}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (completed) {
                        TextDecoration.LineThrough
                    } else {
                        null
                    },
                    color = if (completed) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )

                // Sets y reps
                if (exercise.sets != null || exercise.repetitions != null) {
                    Text(
                        text = buildString {
                            exercise.sets?.let { append("$it series") }
                            if (exercise.sets != null && exercise.repetitions != null) {
                                append(" × ")
                            }
                            exercise.repetitions?.let { append("$it reps") }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Chips row
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    physicalTest?.let {
                        MeasurementUnitChip(unit = it.measurementUnit)
                    }
                }
            }

            // Expand icon
            Icon(
                imageVector = Icons.Default.ExpandMore,
                contentDescription = if (isExpanded) "Contraer" else "Expandir",
                modifier = Modifier.rotate(if (isExpanded) 180f else 0f),
                tint = MaterialTheme.colorScheme.primary
            )
        }

        // CONTENIDO EXPANDIDO
        AnimatedVisibility(visible = isExpanded) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                HorizontalDivider()

                // Descripción
                if (!physicalTest?.description.isNullOrBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Descripción",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = physicalTest.description,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                // Target value
                if (exercise.targetValue != null && physicalTest != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Objetivo",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatTestResultValue(exercise.targetValue, physicalTest.measurementUnit),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Notes
                if (!exercise.notes.isNullOrBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Notas",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = exercise.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Botón registrar resultado
                if (physicalTest != null && onRecordResult != null && canRegisterResult && exercise.physicalTestId != null) {
                    FilledTonalButton(
                        onClick = {
                            onRecordResult(
                                exercise.physicalTestId,
                                physicalTest.name,
                                physicalTest.measurementUnit.name,
                                trainingId
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = ButtonShape
                    ) {
                        Icon(
                            imageVector = Icons.Default.FitnessCenter,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Registrar resultado")
                    }
                }
            }
        }
    }
}

/**
 * Chip showing measurement unit with color coding
 */
@Composable
private fun MeasurementUnitChip(unit: TestUnit) {
    if (unit == TestUnit.REPETITIONS) return
    val (text, color) = when (unit) {
        TestUnit.TIME -> "TIEMPO" to MaterialTheme.colorScheme.primaryContainer
        TestUnit.DISTANCE -> "DISTANCIA" to MaterialTheme.colorScheme.tertiaryContainer
        TestUnit.POINTS -> "PUNTOS" to MaterialTheme.colorScheme.primaryContainer
        TestUnit.CENTIMETERS -> "CENTÍMETROS" to MaterialTheme.colorScheme.secondaryContainer
    }

    Surface(
        color = color,
        shape = MaterialTheme.shapes.extraSmall
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}
