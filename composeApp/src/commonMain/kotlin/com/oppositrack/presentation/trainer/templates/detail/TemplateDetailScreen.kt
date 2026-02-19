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
    onNavigateBack: () -> Unit = {}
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
                        modifier = Modifier.fillMaxSize(),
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

                        // Exercises Section
                        item {
                            ExercisesHeader(
                                exerciseCount = state.exercises.size,
                                onAddClick = { viewModel.onEvent(TemplateDetailEvent.ShowAddExerciseDialog) }
                            )
                        }

                        items(
                            items = state.exercises,
                            key = { "${it.physicalTestId}_${it.orderIndex}" }
                        ) { exercise ->
                            ExerciseCard(
                                exercise = exercise,
                                physicalTest = state.availablePhysicalTests.find { it.id == exercise.physicalTestId },
                                canMoveUp = state.exercises.indexOf(exercise) > 0,
                                canMoveDown = state.exercises.indexOf(exercise) < state.exercises.size - 1,
                                onMoveUp = { viewModel.onEvent(TemplateDetailEvent.MoveExerciseUp(exercise.id)) },
                                onMoveDown = { viewModel.onEvent(TemplateDetailEvent.MoveExerciseDown(exercise.id)) },
                                onRemove = { viewModel.onEvent(TemplateDetailEvent.RemoveExercise(exercise.id)) }
                            )
                        }

                        // Empty state for exercises
                        if (state.exercises.isEmpty()) {
                            item {
                                EmptyExercisesState()
                            }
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
                                            "Guardar plantilla"
                                        } else {
                                            "Asignar entrenamiento"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = if (state.mode == DetailMode.TEMPLATE) {
                                        "Guardar"
                                    } else {
                                        "Asignar"
                                    }
                                )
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
                        TextButton(onClick = { /* Dismiss handled automatically */ }) {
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                            text = "${scheduledDateTime.dayOfMonth}/${scheduledDateTime.monthNumber}/${scheduledDateTime.year}",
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
            // Category and Difficulty Row
            Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Category
                    var categoryExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = categoryExpanded,
                        onExpandedChange = { categoryExpanded = !categoryExpanded },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = state.category.displayName(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Categoría") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                            shape = TextFieldShape,
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = categoryExpanded,
                            onDismissRequest = { categoryExpanded = false }
                        ) {
                            TemplateCategory.entries.forEach { category ->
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

                    // Difficulty
                    var difficultyExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = difficultyExpanded,
                        onExpandedChange = { difficultyExpanded = !difficultyExpanded },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = state.difficulty.displayName(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Dificultad") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = difficultyExpanded) },
                            shape = TextFieldShape,
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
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
                }

                // Estimated Duration
                OutlinedTextField(
                    value = state.estimatedDuration.toString(),
                    onValueChange = {
                        it.toIntOrNull()?.let { duration ->
                            onEvent(TemplateDetailEvent.DurationChanged(duration))
                        }
                    },
                    label = { Text("Duración estimada (minutos)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    shape = TextFieldShape,
                    singleLine = true
                )
        }
    }
}

@Composable
private fun ExercisesHeader(
    exerciseCount: Int,
    onAddClick: () -> Unit
) {
    ModernCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.FitnessCenter,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Ejercicios ($exerciseCount)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            FilledTonalButton(
                onClick = onAddClick,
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
    }
}

@Composable
private fun ExerciseCard(
    exercise: TemplateExercise,
    physicalTest: PhysicalTest?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    ModernCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Order badge
            Surface(
                modifier = Modifier.size(36.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${exercise.orderIndex + 1}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = physicalTest?.name ?: "Ejercicio desconocido",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                // Exercise details
                val details = buildList {
                    exercise.sets?.let { add("$it series") }
                    exercise.repetitions?.let { add("$it reps") }
                    exercise.restTime?.let { add("${it}s descanso") }
                }
                if (details.isNotEmpty()) {
                    Text(
                        text = details.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                exercise.notes?.let { notes ->
                    Text(
                        text = notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Actions
            Row {
                IconButton(
                    onClick = onMoveUp,
                    enabled = canMoveUp
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Mover arriba"
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = canMoveDown
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Mover abajo"
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Eliminar",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyExercisesState() {
    ModernCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.FitnessCenter,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            )
            Text(
                text = "Sin ejercicios",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Añade ejercicios a tu plantilla",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
                    text = "Añadir Ejercicio",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                // Category Selector
                var categoryExpanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = { categoryExpanded = !categoryExpanded }
                ) {
                    OutlinedTextField(
                        value = state.selectedExerciseCategory?.displayName() ?: "Todas las categorías",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Categoría") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                        shape = TextFieldShape,
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false }
                    ) {
                        // "All categories" option
                        DropdownMenuItem(
                            text = { Text("Todas las categorías") },
                            onClick = {
                                onEvent(TemplateDetailEvent.SelectExerciseCategory(null))
                                categoryExpanded = false
                            }
                        )
                        HorizontalDivider()
                        // Category options
                        TemplateCategory.entries.forEach { category ->
                            DropdownMenuItem(
                                text = { Text(category.displayName()) },
                                onClick = {
                                    onEvent(TemplateDetailEvent.SelectExerciseCategory(category))
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }

                // Physical Test Selector (filtered by category)
                var testExpanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = testExpanded,
                    onExpandedChange = { testExpanded = !testExpanded }
                ) {
                    OutlinedTextField(
                        value = state.filteredExercises.find { it.id == state.selectedPhysicalTestId }?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Ejercicio") },
                        placeholder = { Text("Selecciona un ejercicio") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = testExpanded) },
                        shape = TextFieldShape,
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = testExpanded,
                        onDismissRequest = { testExpanded = false }
                    ) {
                        if (state.filteredExercises.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("No hay ejercicios disponibles", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                                onClick = { },
                                enabled = false
                            )
                        } else {
                            state.filteredExercises.forEach { test ->
                                DropdownMenuItem(
                                    text = { Text(test.name) },
                                    onClick = {
                                        onEvent(TemplateDetailEvent.SelectPhysicalTest(test.id))
                                        testExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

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
                        enabled = state.selectedPhysicalTestId != null,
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
            }
        }
    }
}
