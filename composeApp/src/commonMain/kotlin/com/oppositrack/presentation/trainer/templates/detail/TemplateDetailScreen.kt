package com.oppositrack.presentation.trainer.templates.detail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.*
import androidx.compose.foundation.shape.CircleShape
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.TextFieldShape
import kotlinx.datetime.*
import kotlinx.datetime.number
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

/**
 * Screen for creating or editing a training template
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplateDetailScreen(
    templateId: String? = null,
    viewModel: TemplateDetailViewModel = koinInject { parametersOf(templateId) },
    onNavigateBack: () -> Unit = {},
    onAssignTemplate: ((String) -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Handle save success
    LaunchedEffect(state.saveSuccess) {
        if (state.saveSuccess) {
            onNavigateBack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when {
                            state.mode == com.oppositrack.presentation.trainer.templates.detail.DetailMode.TRAINING -> "Nuevo Entrenamiento"
                            state.isEditMode -> "Editar Plantilla"
                            else -> "Nueva Plantilla"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                },
                actions = {
                    // Asignar solo tiene sentido con una plantilla ya guardada
                    if (
                        templateId != null &&
                        onAssignTemplate != null &&
                        state.mode == DetailMode.TEMPLATE &&
                        state.isEditMode
                    ) {
                        IconButton(onClick = { onAssignTemplate(templateId) }) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = "Asignar a clientes o grupos"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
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
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Basic Information Section
                        item {
                            BasicInformationSection(
                                state = state,
                                onEvent = viewModel::onEvent
                            )
                        }

                        // Exercises Section (header + rows grouped in one card)
                        item {
                            ExercisesSection(
                                exercises = state.exercises,
                                isTrainingMode = state.mode == DetailMode.TRAINING,
                                onAddClick = { viewModel.onEvent(TemplateDetailEvent.ShowAddExerciseDialog) },
                                onEdit = { orderIndex ->
                                    viewModel.onEvent(TemplateDetailEvent.EditExercise(orderIndex))
                                },
                                onMoveUp = { exerciseId ->
                                    viewModel.onEvent(TemplateDetailEvent.MoveExerciseUp(exerciseId))
                                },
                                onMoveDown = { exerciseId ->
                                    viewModel.onEvent(TemplateDetailEvent.MoveExerciseDown(exerciseId))
                                },
                                onRemove = { exerciseId ->
                                    viewModel.onEvent(TemplateDetailEvent.RemoveExercise(exerciseId))
                                }
                            )
                        }

                        // Save/Assign button
                        item {
                            Button(
                                onClick = { viewModel.onEvent(TemplateDetailEvent.SaveTemplate) },
                                enabled = !state.isSaving,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                                    .height(56.dp),
                                shape = ButtonShape
                            ) {
                                if (state.isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Guardando...")
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (state.mode == com.oppositrack.presentation.trainer.templates.detail.DetailMode.TEMPLATE) {
                                            "Guardar"
                                        } else {
                                            "Asignar"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Error snackbar
            state.error?.let { error ->
                Snackbar(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                    action = {
                        TextButton(onClick = { viewModel.onEvent(TemplateDetailEvent.DismissError) }) {
                            Text("OK")
                        }
                    }
                ) {
                    Text(error)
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
                        tonalElevation = 8.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Guardando...")
                        }
                    }
                }
            }
        }

        // Add Exercise Dialog
        if (state.showAddExerciseDialog) {
            AddExerciseDialog(
                state = state,
                onEvent = viewModel::onEvent,
                onDismiss = { viewModel.onEvent(TemplateDetailEvent.HideAddExerciseDialog) }
            )
        }

        // Date Picker Dialog (TRAINING mode only)
        if (state.showDatePicker && state.scheduledDate != null) {
            val scheduledInstant = state.scheduledDate!!  // Safe to use !! after null check
            val scheduledDateTime = scheduledInstant.toLocalDateTime(TimeZone.currentSystemDefault())
            val datePickerState = rememberDatePickerState(
                initialSelectedDateMillis = scheduledInstant.toEpochMilliseconds()
            )

            DatePickerDialog(
                onDismissRequest = { viewModel.onEvent(TemplateDetailEvent.CloseDatePicker) },
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val selectedDate = kotlin.time.Instant.fromEpochMilliseconds(millis)
                                .toLocalDateTime(TimeZone.currentSystemDefault()).date
                            // Combine new date with existing time
                            val newInstant = selectedDate.atTime(scheduledDateTime.hour, scheduledDateTime.minute)
                                .toInstant(TimeZone.currentSystemDefault())
                            viewModel.onEvent(TemplateDetailEvent.ScheduledDateChanged(newInstant))
                        }
                        viewModel.onEvent(TemplateDetailEvent.CloseDatePicker)
                    }) {
                        Text("Aceptar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.onEvent(TemplateDetailEvent.CloseDatePicker) }) {
                        Text("Cancelar")
                    }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }

        // Time Picker Dialog (TRAINING mode only)
        if (state.showTimePicker && state.scheduledDate != null) {
            val scheduledInstant = state.scheduledDate!!  // Safe to use !! after null check
            val scheduledDateTime = scheduledInstant.toLocalDateTime(TimeZone.currentSystemDefault())
            val timePickerState = rememberTimePickerState(
                initialHour = scheduledDateTime.hour,
                initialMinute = scheduledDateTime.minute,
                is24Hour = true
            )

            AlertDialog(
                onDismissRequest = { viewModel.onEvent(TemplateDetailEvent.CloseTimePicker) },
                title = { Text("Seleccionar hora") },
                text = { TimePicker(state = timePickerState) },
                confirmButton = {
                    TextButton(onClick = {
                        // Combine existing date with new time
                        val newInstant = scheduledDateTime.date.atTime(timePickerState.hour, timePickerState.minute)
                            .toInstant(TimeZone.currentSystemDefault())
                        viewModel.onEvent(TemplateDetailEvent.ScheduledDateChanged(newInstant))
                        viewModel.onEvent(TemplateDetailEvent.CloseTimePicker)
                    }) {
                        Text("Aceptar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.onEvent(TemplateDetailEvent.CloseTimePicker) }) {
                        Text("Cancelar")
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BasicInformationSection(
    state: TemplateDetailState,
    onEvent: (TemplateDetailEvent) -> Unit
) {
    ModernCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Información Básica",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Name/Title
            OutlinedTextField(
                value = state.name,
                onValueChange = { onEvent(TemplateDetailEvent.NameChanged(it)) },
                label = {
                    Text(
                        if (state.mode == DetailMode.TRAINING)
                            "Título del entrenamiento"
                        else
                            "Nombre de la plantilla"
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                shape = TextFieldShape,
                singleLine = true
            )

            // Description
            OutlinedTextField(
                value = state.description,
                onValueChange = { onEvent(TemplateDetailEvent.DescriptionChanged(it)) },
                label = { Text("Descripción") },
                modifier = Modifier.fillMaxWidth(),
                shape = TextFieldShape,
                minLines = 3,
                maxLines = 5
            )

            // Date and Time selection (only in TRAINING mode)
            if (state.mode == com.oppositrack.presentation.trainer.templates.detail.DetailMode.TRAINING && state.scheduledDate != null) {
                val scheduledDateTime = state.scheduledDate.toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault())

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Date selector
                    OutlinedButton(
                        onClick = { onEvent(TemplateDetailEvent.OpenDatePicker) },
                        modifier = Modifier.weight(1f),
                        shape = ButtonShape
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${scheduledDateTime.day}/${scheduledDateTime.month.number}/${scheduledDateTime.year}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    // Time selector
                    OutlinedButton(
                        onClick = { onEvent(TemplateDetailEvent.OpenTimePicker) },
                        modifier = Modifier.weight(1f),
                        shape = ButtonShape
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${scheduledDateTime.hour.toString().padStart(2, '0')}:${scheduledDateTime.minute.toString().padStart(2, '0')}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            // Category, difficulty, and duration (visible in both TEMPLATE and TRAINING modes)
            // Category — full width
            var categoryExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = categoryExpanded,
                onExpandedChange = { categoryExpanded = !categoryExpanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = state.category.displayName(),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Categoría") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                    shape = TextFieldShape,
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = categoryExpanded,
                    onDismissRequest = { categoryExpanded = false }
                ) {
                    TemplateCategory.entries.filter { it != TemplateCategory.TEST_SIMULATION }.forEach { category ->
                        DropdownMenuItem(
                            text = { Text(category.displayName()) },
                            onClick = {
                                onEvent(TemplateDetailEvent.CategoryChanged(category))
                                categoryExpanded = false
                            }
                        )
                    }
                }
            }

            // Difficulty — full width
            var difficultyExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = difficultyExpanded,
                onExpandedChange = { difficultyExpanded = !difficultyExpanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = state.difficulty.displayName(),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Dificultad") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = difficultyExpanded) },
                    shape = TextFieldShape,
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = difficultyExpanded,
                    onDismissRequest = { difficultyExpanded = false }
                ) {
                    TemplateDifficulty.entries.forEach { difficulty ->
                        DropdownMenuItem(
                            text = { Text(difficulty.displayName()) },
                            onClick = {
                                onEvent(TemplateDetailEvent.DifficultyChanged(difficulty))
                                difficultyExpanded = false
                            }
                        )
                    }
                }
            }

            // Estimated Duration
            OutlinedTextField(
                value = state.estimatedDuration.toString(),
                onValueChange = {
                    it.toIntOrNull()?.let { duration ->
                        onEvent(TemplateDetailEvent.DurationChanged(duration))
                    }
                },
                label = { Text("Duración estimada (min)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = TextFieldShape,
                singleLine = true
            )
        }
    }
}

@Composable
private fun ExercisesSection(
    exercises: List<TemplateExercise>,
    isTrainingMode: Boolean,
    onAddClick: () -> Unit,
    onEdit: (Int) -> Unit,
    onMoveUp: (String) -> Unit,
    onMoveDown: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    ModernCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Section header: title, helper text and add action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.FitnessCenter,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Ejercicios (${exercises.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = when {
                                exercises.isNotEmpty() -> "Ordena y edita los ejercicios de la sección"
                                isTrainingMode -> "Añade ejercicios al entrenamiento"
                                else -> "Añade ejercicios a la plantilla"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                FilledTonalButton(
                    onClick = onAddClick,
                    shape = ButtonShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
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

            HorizontalDivider(
                modifier = Modifier.padding(top = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            if (exercises.isEmpty()) {
                // Compact empty state, inside the same section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FitnessCenter,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    )
                    Text(
                        text = "Sin ejercicios",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Usa «Añadir» para crear el primero",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                exercises.forEachIndexed { index, exercise ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    ExerciseRow(
                        exercise = exercise,
                        canMoveUp = index > 0,
                        canMoveDown = index < exercises.lastIndex,
                        onEdit = { onEdit(exercise.orderIndex) },
                        onMoveUp = { onMoveUp(exercise.id) },
                        onMoveDown = { onMoveDown(exercise.id) },
                        onRemove = { onRemove(exercise.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExerciseRow(
    exercise: TemplateExercise,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Order badge
        Surface(
            modifier = Modifier.size(30.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${exercise.orderIndex + 1}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = exercise.exerciseName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val details = buildList {
                exercise.sets?.let { add("$it series") }
                exercise.repetitions?.let { add("$it reps") }
                exercise.restTime?.let { add("${it}s descanso") }
            }
            if (details.isNotEmpty()) {
                Text(
                    text = details.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            exercise.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                Text(
                    text = notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Compact 2x2 action grid: keeps width for the exercise details
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row {
                IconButton(
                    onClick = onMoveUp,
                    enabled = canMoveUp,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Mover arriba",
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = canMoveDown,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Mover abajo",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Row {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Editar",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(36.dp)
                ) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddExerciseDialog(
    state: TemplateDetailState,
    onEvent: (TemplateDetailEvent) -> Unit,
    onDismiss: () -> Unit
) {
    BasicAlertDialog(
        onDismissRequest = onDismiss
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = if (state.editingExerciseIndex != null) "Editar Ejercicio" else "Añadir Ejercicio",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                // Exercise name — free text input
                OutlinedTextField(
                    value = state.selectedExerciseName,
                    onValueChange = { onEvent(TemplateDetailEvent.ExerciseNameChanged(it)) },
                    label = { Text("Nombre del ejercicio") },
                    placeholder = { Text("Ej: Dominadas, Carrera 1000m, Press banca...") },
                    shape = TextFieldShape,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // Optional fields in 2 columns
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.selectedSets?.toString() ?: "",
                        onValueChange = {
                            onEvent(TemplateDetailEvent.SetsChanged(it.toIntOrNull()))
                        },
                        label = { Text("Series") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = TextFieldShape,
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = state.selectedRepetitions?.toString() ?: "",
                        onValueChange = {
                            onEvent(TemplateDetailEvent.RepetitionsChanged(it.toIntOrNull()))
                        },
                        label = { Text("Reps") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = TextFieldShape,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Rest time (only for templates)
                if (state.mode == DetailMode.TEMPLATE) {
                    OutlinedTextField(
                        value = state.selectedRestTime?.toString() ?: "",
                        onValueChange = {
                            onEvent(TemplateDetailEvent.RestTimeChanged(it.toIntOrNull()))
                        },
                        label = { Text("Descanso (s)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = TextFieldShape,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = state.selectedNotes,
                    onValueChange = { onEvent(TemplateDetailEvent.NotesChanged(it)) },
                    label = { Text("Notas (opcional)") },
                    shape = TextFieldShape,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )

                // Dialog Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancelar")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onEvent(TemplateDetailEvent.AddExercise) },
                        enabled = state.selectedExerciseName.isNotBlank(),
                        shape = ButtonShape
                    ) {
                        Icon(
                            imageVector = if (state.editingExerciseIndex != null) Icons.Default.Check else Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (state.editingExerciseIndex != null) "Guardar" else "Añadir")
                    }
                }
            }
        }
    }
}
