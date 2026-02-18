package com.oppositrack.presentation.training.detail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingFlat
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.model.displayName
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.components.ResultInputDialog
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.StatusCompleted
import com.oppositrack.presentation.theme.StatusInProgress
import com.oppositrack.presentation.theme.StatusScheduled
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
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
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainingDetailScreen(
    trainingId: String,
    isEditMode: Boolean,
    onNavigateBack: () -> Unit,
    onNavigateToEdit: (() -> Unit)? = null,
    onNavigateToRecordResult: ((String, String, String, String) -> Unit)? = null // (physicalTestId, testName, testUnit, trainingId)
) {
    val viewModel = koinViewModel<TrainingDetailViewModel> {
        parametersOf(trainingId, isEditMode)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Navigate back when training is completed
    LaunchedEffect(state.trainingCompleted) {
        if (state.trainingCompleted) {
            onNavigateBack()
        }
    }

    Scaffold(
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
                        onNavigateToEdit?.invoke()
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
                        training = state.training!!,
                        physicalTest = state.physicalTest,
                        testResult = state.testResult,
                        userGender = state.userGender,
                        exerciseTests = state.exerciseTests,
                        canRegisterResult = state.canRegisterResult,
                        onRecordResult = onNavigateToRecordResult,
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
}

/**
 * Main content showing training details
 */
@Composable
private fun TrainingDetailContent(
    training: Training,
    physicalTest: com.oppositrack.domain.model.PhysicalTest?,
    testResult: com.oppositrack.domain.model.TestResult?,
    userGender: com.oppositrack.domain.model.Gender?,
    exerciseTests: Map<String, com.oppositrack.domain.model.PhysicalTest>,
    canRegisterResult: Boolean,
    onRecordResult: ((String, String, String, String) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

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
                    icon = Icons.Default.Schedule,
                    label = "Fecha y Hora",
                    value = formatDateTime(training.scheduledDate)
                )

                // Status
                DetailRow(
                    icon = Icons.Default.FitnessCenter,
                    label = "Estado",
                    value = when (training.status) {
                        TrainingStatus.SCHEDULED -> "Programado"
                        TrainingStatus.IN_PROGRESS -> "En Progreso"
                        TrainingStatus.COMPLETED -> "Completado"
                        TrainingStatus.MISSED -> "Perdido"
                        TrainingStatus.CANCELLED -> "Cancelado"
                    },
                    valueColor = when (training.status) {
                        TrainingStatus.SCHEDULED -> StatusScheduled
                        TrainingStatus.IN_PROGRESS -> StatusInProgress
                        TrainingStatus.COMPLETED -> StatusCompleted
                        TrainingStatus.MISSED -> MaterialTheme.colorScheme.error
                        TrainingStatus.CANCELLED -> MaterialTheme.colorScheme.error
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
                        icon = Icons.Default.FitnessCenter,
                        label = "Requisito Mínimo",
                        value = criteria?.let { formatPassingCriteria(it, physicalTest.measurementUnit) } ?: "No especificado"
                    )
                } else {
                    DetailRow(
                        icon = Icons.Default.FitnessCenter,
                        label = "Ejercicios",
                        value = "${training.exercises.size} ejercicio${if (training.exercises.size != 1) "s" else ""}"
                    )
                }
            }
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
                        val physicalTestInfo = exerciseTests[exercise.physicalTestId]

                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Exercise title
                            Text(
                                text = "${index + 1}. ${physicalTestInfo?.name ?: "Ejercicio ${exercise.physicalTestId}"}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )

                            // Sets and reps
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

                            // Notes
                            if (!exercise.notes.isNullOrBlank()) {
                                Text(
                                    text = exercise.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Record result button
                            if (physicalTestInfo != null && onRecordResult != null && canRegisterResult) {
                                FilledTonalButton(
                                    onClick = {
                                        onRecordResult(
                                            exercise.physicalTestId,
                                            physicalTestInfo.name,
                                            physicalTestInfo.measurementUnit.name,
                                            training.id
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
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary
        )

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
                text = "Información del Template",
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
                            TemplateDifficulty.BEGINNER -> Icons.Default.TrendingDown
                            TemplateDifficulty.INTERMEDIATE -> Icons.Default.TrendingFlat
                            TemplateDifficulty.ADVANCED -> Icons.Default.TrendingUp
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
                        Surface(
                            color = when (difficulty) {
                                TemplateDifficulty.BEGINNER -> MaterialTheme.colorScheme.tertiaryContainer
                                TemplateDifficulty.INTERMEDIATE -> MaterialTheme.colorScheme.secondaryContainer
                                TemplateDifficulty.ADVANCED -> MaterialTheme.colorScheme.errorContainer
                            },
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = difficulty.displayName(),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = when (difficulty) {
                                    TemplateDifficulty.BEGINNER -> MaterialTheme.colorScheme.onTertiaryContainer
                                    TemplateDifficulty.INTERMEDIATE -> MaterialTheme.colorScheme.onSecondaryContainer
                                    TemplateDifficulty.ADVANCED -> MaterialTheme.colorScheme.onErrorContainer
                                },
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
            val totalSeconds = value.toInt()
            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60
            buildString {
                if (hours > 0) append("${hours}h ")
                if (minutes > 0 || hours > 0) append("${minutes}m ")
                append("${seconds}s")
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
            when (unit) {
                com.oppositrack.domain.model.TestUnit.TIME -> "Máximo $formatted"
                else -> "Mínimo $formatted"
            }
        }

        // If only maxValue exists (maximum allowed)
        criteria.maxValue != null -> {
            val formatted = formatTestResultValue(criteria.maxValue, unit)
            when (unit) {
                com.oppositrack.domain.model.TestUnit.TIME -> "Mínimo $formatted"
                else -> "Máximo $formatted"
            }
        }

        else -> "No especificado"
    }
}
