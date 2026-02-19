package com.oppositrack.presentation.training.edit

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingFlat
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.displayName
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

/**
 * Screen to edit a training
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTrainingScreen(
    trainingId: String,
    onNavigateBack: (() -> Unit)? = null,
    viewModel: EditTrainingViewModel = koinInject { parametersOf(trainingId) }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Navigate back when save is successful
    LaunchedEffect(state.saveSuccess) {
        if (state.saveSuccess) {
            onNavigateBack?.invoke()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Editar Entrenamiento") },
                navigationIcon = {
                    IconButton(onClick = { onNavigateBack?.invoke() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    // Save button in app bar
                    if (state.hasChanges && !state.isSaving) {
                        TextButton(
                            onClick = { viewModel.onEvent(EditTrainingEvent.SaveChanges) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Guardar")
                        }
                    }
                }
            )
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
                state.error != null && state.training == null -> {
                    ErrorContent(
                        error = state.error!!,
                        onRetry = { viewModel.onEvent(EditTrainingEvent.Refresh) }
                    )
                }
                state.training != null -> {
                    EditTrainingContent(
                        state = state,
                        viewModel = viewModel,
                        onTitleChange = { viewModel.onEvent(EditTrainingEvent.UpdateTitle(it)) },
                        onDescriptionChange = { viewModel.onEvent(EditTrainingEvent.UpdateDescription(it)) },
                        onDifficultyChange = { viewModel.onEvent(EditTrainingEvent.UpdateDifficulty(it)) },
                        onCategoryChange = { viewModel.onEvent(EditTrainingEvent.UpdateCategory(it)) },
                        onEstimatedDurationChange = { viewModel.onEvent(EditTrainingEvent.UpdateEstimatedDuration(it)) },
                        onSave = { viewModel.onEvent(EditTrainingEvent.SaveChanges) }
                    )
                }
            }

            // Loading overlay when saving
            if (state.isSaving) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.size(100.dp),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 8.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Guardando...",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }

    // Show error snackbar
    state.error?.let { error ->
        if (state.training != null) {
            LaunchedEffect(error) {
                snackbarHostState.showSnackbar(
                    message = error,
                    duration = SnackbarDuration.Long
                )
            }
        }
    }

    // Exercise dialog
    if (state.showAddExerciseDialog) {
        ExerciseDialog(
            state = state,
            onDismiss = { viewModel.onEvent(EditTrainingEvent.HideExerciseDialog) },
            onCategoryChange = { viewModel.onEvent(EditTrainingEvent.SelectExerciseCategory(it)) },
            onPhysicalTestChange = { viewModel.onEvent(EditTrainingEvent.SelectPhysicalTest(it)) },
            onSetsChange = { viewModel.onEvent(EditTrainingEvent.UpdateSets(it)) },
            onRepsChange = { viewModel.onEvent(EditTrainingEvent.UpdateRepetitions(it)) },
            onNotesChange = { viewModel.onEvent(EditTrainingEvent.UpdateExerciseNotes(it)) },
            onSave = { viewModel.onEvent(EditTrainingEvent.SaveExercise) }
        )
    }
}

@Composable
private fun EditTrainingContent(
    state: EditTrainingState,
    viewModel: EditTrainingViewModel,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onDifficultyChange: (TemplateDifficulty?) -> Unit,
    onCategoryChange: (TemplateCategory?) -> Unit,
    onEstimatedDurationChange: (Int?) -> Unit,
    onSave: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Training Info Card
        ModernCard {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Información del Entrenamiento",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                // Title
                OutlinedTextField(
                    value = state.title,
                    onValueChange = onTitleChange,
                    label = { Text("Título") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = state.title.isBlank(),
                    supportingText = if (state.title.isBlank()) {
                        { Text("El título es obligatorio") }
                    } else null
                )

                // Description
                OutlinedTextField(
                    value = state.description,
                    onValueChange = onDescriptionChange,
                    label = { Text("Descripción (opcional)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    maxLines = 5
                )

                // Scheduled Date (read-only for now)
                OutlinedTextField(
                    value = state.scheduledDate?.let {
                        val localDateTime = it.toLocalDateTime(TimeZone.currentSystemDefault())
                        "${localDateTime.date} ${localDateTime.time}"
                    } ?: "Sin fecha",
                    onValueChange = {},
                    label = { Text("Fecha programada") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = false,
                    readOnly = true,
                    leadingIcon = {
                        Icon(Icons.Default.Schedule, contentDescription = null)
                    }
                )
            }
        }

        // Template Metadata Card (only for TRAINER_ASSIGNED trainings)
        if (state.isTrainerAssigned) {
            TemplateMetadataCard(
                difficulty = state.difficulty,
                category = state.category,
                estimatedDuration = state.estimatedDuration,
                onDifficultyChange = onDifficultyChange,
                onCategoryChange = onCategoryChange,
                onEstimatedDurationChange = onEstimatedDurationChange
            )
        }

        // Exercises Card (editable) - hidden for TEST_SIMULATION (simulations don't have exercises)
        if (!state.isTestSimulation) {
            EditableExercisesCard(
                state = state,
                onAddExercise = { viewModel.onEvent(EditTrainingEvent.ShowAddExerciseDialog) },
                onEditExercise = { index -> viewModel.onEvent(EditTrainingEvent.ShowEditExerciseDialog(index)) },
                onRemoveExercise = { index -> viewModel.onEvent(EditTrainingEvent.RemoveExercise(index)) },
                onMoveUp = { index -> viewModel.onEvent(EditTrainingEvent.MoveExerciseUp(index)) },
                onMoveDown = { index -> viewModel.onEvent(EditTrainingEvent.MoveExerciseDown(index)) }
            )
        }

        // Save button (bottom)
        Button(
            onClick = onSave,
            modifier = Modifier.fillMaxWidth(),
            shape = ButtonShape,
            enabled = state.hasChanges && state.title.isNotBlank() && !state.isSaving
        ) {
            Icon(
                imageVector = Icons.Default.Save,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (state.hasChanges) "Guardar Cambios" else "Sin Cambios",
                modifier = Modifier.padding(vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

/**
 * Card for editing template metadata (difficulty, category, estimated duration)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TemplateMetadataCard(
    difficulty: TemplateDifficulty?,
    category: TemplateCategory?,
    estimatedDuration: Int?,
    onDifficultyChange: (TemplateDifficulty?) -> Unit,
    onCategoryChange: (TemplateCategory?) -> Unit,
    onEstimatedDurationChange: (Int?) -> Unit
) {
    var expandedDifficulty by remember { mutableStateOf(false) }
    var expandedCategory by remember { mutableStateOf(false) }
    var durationText by remember(estimatedDuration) { mutableStateOf(estimatedDuration?.toString() ?: "") }

    ModernCard {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Información general",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            HorizontalDivider()

            // Difficulty Dropdown
            ExposedDropdownMenuBox(
                expanded = expandedDifficulty,
                onExpandedChange = { expandedDifficulty = !expandedDifficulty }
            ) {
                OutlinedTextField(
                    value = difficulty?.displayName() ?: "No seleccionado",
                    onValueChange = {},
                    label = { Text("Dificultad (opcional)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    readOnly = true,
                    trailingIcon = {
                        Row {
                            if (difficulty != null) {
                                IconButton(onClick = { onDifficultyChange(null) }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Limpiar")
                                }
                            }
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedDifficulty)
                        }
                    }
                )

                ExposedDropdownMenu(
                    expanded = expandedDifficulty,
                    onDismissRequest = { expandedDifficulty = false }
                ) {
                    TemplateDifficulty.entries.forEach { level ->
                        DropdownMenuItem(
                            text = { Text(level.displayName()) },
                            onClick = {
                                onDifficultyChange(level)
                                expandedDifficulty = false
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = when (level) {
                                        TemplateDifficulty.BEGINNER -> Icons.AutoMirrored.Filled.TrendingDown
                                        TemplateDifficulty.INTERMEDIATE -> Icons.AutoMirrored.Filled.TrendingFlat
                                        TemplateDifficulty.ADVANCED -> Icons.AutoMirrored.Filled.TrendingUp
                                    },
                                    contentDescription = null
                                )
                            }
                        )
                    }
                }
            }

            // Category Dropdown
            ExposedDropdownMenuBox(
                expanded = expandedCategory,
                onExpandedChange = { expandedCategory = !expandedCategory }
            ) {
                OutlinedTextField(
                    value = category?.displayName() ?: "No seleccionado",
                    onValueChange = {},
                    label = { Text("Categoría (opcional)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    readOnly = true,
                    trailingIcon = {
                        Row {
                            if (category != null) {
                                IconButton(onClick = { onCategoryChange(null) }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Limpiar")
                                }
                            }
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedCategory)
                        }
                    }
                )

                ExposedDropdownMenu(
                    expanded = expandedCategory,
                    onDismissRequest = { expandedCategory = false }
                ) {
                    TemplateCategory.entries.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat.displayName()) },
                            onClick = {
                                onCategoryChange(cat)
                                expandedCategory = false
                            }
                        )
                    }
                }
            }

            // Estimated Duration Input
            OutlinedTextField(
                value = durationText,
                onValueChange = { newValue ->
                    durationText = newValue
                    // Only update if it's a valid integer or empty
                    if (newValue.isEmpty()) {
                        onEstimatedDurationChange(null)
                    } else {
                        newValue.toIntOrNull()?.let { duration ->
                            if (duration > 0) {
                                onEstimatedDurationChange(duration)
                            }
                        }
                    }
                },
                label = { Text("Duración Estimada (minutos)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Default.Schedule, contentDescription = null)
                },
                trailingIcon = if (durationText.isNotEmpty()) {
                    {
                        IconButton(onClick = {
                            durationText = ""
                            onEstimatedDurationChange(null)
                        }) {
                            Icon(Icons.Default.Clear, contentDescription = "Limpiar")
                        }
                    }
                } else null,
                supportingText = {
                    Text("Tiempo aproximado para completar el entrenamiento")
                }
            )
        }
    }
}

/**
 * Editable exercises card with add/edit/delete/reorder capabilities
 */
@Composable
private fun EditableExercisesCard(
    state: EditTrainingState,
    onAddExercise: () -> Unit,
    onEditExercise: (Int) -> Unit,
    onRemoveExercise: (Int) -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit
) {
    ModernCard {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FitnessCenter,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Ejercicios (${state.exerciseInputs.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Add button
                FilledTonalButton(
                    onClick = onAddExercise,
                    shape = ButtonShape
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Añadir")
                }
            }

            HorizontalDivider()

            if (state.exerciseInputs.isEmpty()) {
                Text(
                    text = "No hay ejercicios. Pulsa 'Añadir' para agregar uno.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                state.exerciseInputs.forEachIndexed { index, exercise ->
                    ExerciseItem(
                        index = index,
                        exercise = exercise,
                        physicalTest = state.availablePhysicalTests.find { it.id == exercise.physicalTestId },
                        canMoveUp = index > 0,
                        canMoveDown = index < state.exerciseInputs.size - 1,
                        onEdit = { onEditExercise(index) },
                        onDelete = { onRemoveExercise(index) },
                        onMoveUp = { onMoveUp(index) },
                        onMoveDown = { onMoveDown(index) }
                    )

                    if (index < state.exerciseInputs.size - 1) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    }
                }
            }
        }
    }
}

/**
 * Single exercise item with edit/delete/move buttons
 */
@Composable
private fun ExerciseItem(
    index: Int,
    exercise: TrainingExerciseInput,
    physicalTest: com.oppositrack.domain.model.PhysicalTest?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${index + 1}. ${physicalTest?.name ?: "Ejercicio desconocido"}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )

                if (exercise.sets != null || exercise.repetitions != null) {
                    Text(
                        text = buildString {
                            exercise.sets?.let { append("$it series") }
                            if (exercise.sets != null && exercise.repetitions != null) append(" × ")
                            exercise.repetitions?.let { append("$it reps") }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (exercise.notes?.isNotBlank() == true) {
                    Text(
                        text = exercise.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Action buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Move up
                IconButton(
                    onClick = onMoveUp,
                    enabled = canMoveUp
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowUpward,
                        contentDescription = "Mover arriba",
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Move down
                IconButton(
                    onClick = onMoveDown,
                    enabled = canMoveDown
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = "Mover abajo",
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Edit
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Editar",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                // Delete
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Eliminar",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

/**
 * Dialog for adding/editing exercises
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExerciseDialog(
    state: EditTrainingState,
    onDismiss: () -> Unit,
    onCategoryChange: (TemplateCategory?) -> Unit,
    onPhysicalTestChange: (String) -> Unit,
    onSetsChange: (Int?) -> Unit,
    onRepsChange: (Int?) -> Unit,
    onNotesChange: (String) -> Unit,
    onSave: () -> Unit
) {
    var expandedCategory by remember { mutableStateOf(false) }
    var expandedTest by remember { mutableStateOf(false) }
    var setsText by remember(state.selectedSets) { mutableStateOf(state.selectedSets?.toString() ?: "") }
    var repsText by remember(state.selectedRepetitions) { mutableStateOf(state.selectedRepetitions?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (state.editingExerciseIndex != null) "Editar Ejercicio" else "Añadir Ejercicio")
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                // Category filter (optional)
                ExposedDropdownMenuBox(
                    expanded = expandedCategory,
                    onExpandedChange = { expandedCategory = !expandedCategory }
                ) {
                    OutlinedTextField(
                        value = state.selectedExerciseCategory?.displayName() ?: "Todas las categorías",
                        onValueChange = {},
                        label = { Text("Filtrar por categoría") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                        readOnly = true,
                        trailingIcon = {
                            Row {
                                if (state.selectedExerciseCategory != null) {
                                    IconButton(onClick = { onCategoryChange(null) }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Limpiar")
                                    }
                                }
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedCategory)
                            }
                        }
                    )

                    ExposedDropdownMenu(
                        expanded = expandedCategory,
                        onDismissRequest = { expandedCategory = false }
                    ) {
                        TemplateCategory.entries.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.displayName()) },
                                onClick = {
                                    onCategoryChange(cat)
                                    expandedCategory = false
                                }
                            )
                        }
                    }
                }

                // Physical test selection (required)
                ExposedDropdownMenuBox(
                    expanded = expandedTest,
                    onExpandedChange = { expandedTest = !expandedTest }
                ) {
                    OutlinedTextField(
                        value = state.selectedPhysicalTestId?.let { id ->
                            state.availablePhysicalTests.find { it.id == id }?.name
                        } ?: "Seleccionar ejercicio",
                        onValueChange = {},
                        label = { Text("Ejercicio *") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                        readOnly = true,
                        isError = state.selectedPhysicalTestId == null,
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedTest)
                        }
                    )

                    ExposedDropdownMenu(
                        expanded = expandedTest,
                        onDismissRequest = { expandedTest = false }
                    ) {
                        state.filteredExercises.forEach { test ->
                            DropdownMenuItem(
                                text = { Text(test.name) },
                                onClick = {
                                    onPhysicalTestChange(test.id)
                                    expandedTest = false
                                }
                            )
                        }
                    }
                }

                // Sets
                OutlinedTextField(
                    value = setsText,
                    onValueChange = { newValue ->
                        setsText = newValue
                        if (newValue.isEmpty()) {
                            onSetsChange(null)
                        } else {
                            newValue.toIntOrNull()?.let { sets ->
                                if (sets > 0) onSetsChange(sets)
                            }
                        }
                    },
                    label = { Text("Series (opcional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // Repetitions
                OutlinedTextField(
                    value = repsText,
                    onValueChange = { newValue ->
                        repsText = newValue
                        if (newValue.isEmpty()) {
                            onRepsChange(null)
                        } else {
                            newValue.toIntOrNull()?.let { reps ->
                                if (reps > 0) onRepsChange(reps)
                            }
                        }
                    },
                    label = { Text("Repeticiones (opcional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // Notes
                OutlinedTextField(
                    value = state.selectedNotes,
                    onValueChange = onNotesChange,
                    label = { Text("Notas (opcional)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onSave,
                enabled = state.selectedPhysicalTestId != null
            ) {
                Text(if (state.editingExerciseIndex != null) "Guardar" else "Añadir")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun ErrorContent(
    error: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Error,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.error
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Error al cargar",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(onClick = onRetry) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Reintentar")
        }
    }
}
