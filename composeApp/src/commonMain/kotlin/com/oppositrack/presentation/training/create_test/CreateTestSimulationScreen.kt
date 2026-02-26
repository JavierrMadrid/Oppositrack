package com.oppositrack.presentation.training.create_test

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import kotlinx.datetime.*
import kotlinx.datetime.LocalDate
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Screen to create a TEST_SIMULATION training
 *
 * Shows:
 * - Opposition name (info)
 * - Physical test selector
 * - Title and description (auto-filled, read-only)
 * - Scheduled date selector
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateTestSimulationScreen(
    viewModel: CreateTestSimulationViewModel,
    onNavigateBack: (() -> Unit)? = null,
    onTrainingCreated: ((String) -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Recargar datos cuando se muestra la pantalla
    LaunchedEffect(Unit) {
        viewModel.onEvent(CreateTestSimulationEvent.Refresh)
    }

    // Navigate to calendar when training is created
    LaunchedEffect(state.createdTrainingId) {
        state.createdTrainingId?.let { trainingId ->
            onTrainingCreated?.invoke(trainingId)
            // No llamamos a onNavigateBack - onTrainingCreated maneja la navegación
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Simulación de Prueba") },
                navigationIcon = {
                    IconButton(onClick = { onNavigateBack?.invoke() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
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
                state.error != null && state.physicalTests.isEmpty() -> {
                    ErrorContent(
                        error = state.error!!,
                        onRetry = { viewModel.onEvent(CreateTestSimulationEvent.Refresh) },
                        onNavigateBack = onNavigateBack
                    )
                }
                else -> {
                    CreateTestSimulationContent(
                        state = state,
                        onEvent = viewModel::onEvent
                    )
                }
            }
            // Full-screen loading overlay during save
            if (state.isSaving) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

/**
 * Main content with form
 */
@Composable
internal fun CreateTestSimulationContent(
    state: CreateTestSimulationState,
    onEvent: (CreateTestSimulationEvent) -> Unit,
    saveButtonLabel: String = "Crear Simulación",
    oppositionWarning: String? = null
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Opposition warning banner (shown when group has no opposition)
        if (oppositionWarning != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = oppositionWarning,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        // Instructions
        Text(
            text = "Selecciona una prueba física de tu oposición para simular",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Physical test selector
        var expanded by remember { mutableStateOf(false) }

        ModernCard(
            onClick = { if (state.physicalTests.isNotEmpty()) expanded = true }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Prueba Física *",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (state.selectedTest != null) {
                            Text(
                                text = state.selectedTest.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            state.selectedTest.description?.let { desc ->
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Text(
                                text = if (state.physicalTests.isNotEmpty()) {
                                    "Seleccionar prueba..."
                                } else {
                                    "No hay pruebas disponibles"
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Dropdown menu
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier.fillMaxWidth(0.9f)
                ) {
                    state.physicalTests.forEach { test ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = test.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                    test.description?.let { desc ->
                                        Text(
                                            text = desc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            },
                            onClick = {
                                onEvent(CreateTestSimulationEvent.SelectTest(test.id))
                                expanded = false
                            },
                            leadingIcon = {
                                if (test.id == state.selectedTest?.id) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        // Title (read-only, auto-filled)
        if (state.selectedTest != null) {
            ModernCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Título",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = state.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Description (read-only, auto-filled)
        if (state.selectedTest != null && state.description != null) {
            ModernCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Descripción",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = state.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Date selector
        ModernCard(
            onClick = { showDatePicker = true }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Fecha programada",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    val selectedDate = state.scheduledDate
                        .toLocalDateTime(TimeZone.currentSystemDefault())
                        .date
                    Text(
                        text = formatDate(selectedDate),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                }

                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Time selector
        ModernCard(
            onClick = { showTimePicker = true }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hora",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${state.selectedHour.toString().padStart(2, '0')}:${state.selectedMinute.toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                }
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Error message
        state.error?.let { error ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Create button
        Button(
            onClick = { onEvent(CreateTestSimulationEvent.Create) },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            enabled = state.canSave,
            shape = ButtonShape
        ) {
            if (state.isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Creando...")
            } else {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = saveButtonLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    // Date picker dialog
    if (showDatePicker) {
        DatePickerModal(
            selectedDate = state.scheduledDate
                .toLocalDateTime(TimeZone.currentSystemDefault())
                .date,
            onDateSelected = { date ->
                val instant = date.atTime(state.selectedHour, state.selectedMinute)
                    .toInstant(TimeZone.currentSystemDefault())
                onEvent(CreateTestSimulationEvent.DateChanged(instant))
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    // Time picker dialog
    if (showTimePicker) {
        TimePickerModal(
            initialHour = state.selectedHour,
            initialMinute = state.selectedMinute,
            onTimeSelected = { hour, minute ->
                onEvent(CreateTestSimulationEvent.TimeChanged(hour, minute))
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false }
        )
    }
}

/**
 * Error content with retry
 */
@Composable
private fun ErrorContent(
    error: String,
    onRetry: () -> Unit,
    onNavigateBack: (() -> Unit)?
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

        Text(
            text = "Error",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onNavigateBack?.invoke() },
                shape = ButtonShape
            ) {
                Text("Volver")
            }

            Button(
                onClick = onRetry,
                shape = ButtonShape
            ) {
                Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Reintentar")
            }
        }
    }
}

/**
 * Material3 DatePicker modal dialog
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerModal(
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    // Restrict to today and future dates
    val todayUtcMillis = remember {
        Clock.System.now().toLocalDateTime(TimeZone.UTC).date
            .atTime(0, 0).toInstant(TimeZone.UTC).toEpochMilliseconds()
    }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = selectedDate.atTime(12, 0)
            .toInstant(TimeZone.currentSystemDefault())
            .toEpochMilliseconds(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayUtcMillis
        }
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                datePickerState.selectedDateMillis?.let { millis ->
                    val instant = Instant.fromEpochMilliseconds(millis)
                    val date = instant.toLocalDateTime(TimeZone.currentSystemDefault()).date
                    onDateSelected(date)
                }
            }) {
                Text("Aceptar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

/**
 * Material3 TimePicker modal dialog
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerModal(
    initialHour: Int,
    initialMinute: Int,
    onTimeSelected: (hour: Int, minute: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Seleccionar hora") },
        text = { TimePicker(state = timePickerState) },
        confirmButton = {
            TextButton(onClick = {
                onTimeSelected(timePickerState.hour, timePickerState.minute)
            }) {
                Text("Aceptar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

/**
 * Format LocalDate to Spanish format
 */
private fun formatDate(date: LocalDate): String {
    val dayOfWeek = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "Lun"
        DayOfWeek.TUESDAY -> "Mar"
        DayOfWeek.WEDNESDAY -> "Mié"
        DayOfWeek.THURSDAY -> "Jue"
        DayOfWeek.FRIDAY -> "Vie"
        DayOfWeek.SATURDAY -> "Sáb"
        DayOfWeek.SUNDAY -> "Dom"
    }

    val month = when (date.month) {
        Month.JANUARY -> "Ene"
        Month.FEBRUARY -> "Feb"
        Month.MARCH -> "Mar"
        Month.APRIL -> "Abr"
        Month.MAY -> "May"
        Month.JUNE -> "Jun"
        Month.JULY -> "Jul"
        Month.AUGUST -> "Ago"
        Month.SEPTEMBER -> "Sep"
        Month.OCTOBER -> "Oct"
        Month.NOVEMBER -> "Nov"
        Month.DECEMBER -> "Dic"
    }

    return "$dayOfWeek, ${date.day} $month ${date.year}"
}

/**
 * Screen for editing an existing TEST_SIMULATION training.
 * Reuses the same form as CreateTestSimulationScreen but with "Guardar Cambios" button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTestSimulationScreen(
    viewModel: EditTestSimulationViewModel,
    onNavigateBack: (() -> Unit)? = null,
    onTrainingSaved: (() -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.onEvent(CreateTestSimulationEvent.Refresh)
    }

    LaunchedEffect(state.createdTrainingId) {
        state.createdTrainingId?.let {
            onTrainingSaved?.invoke()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Editar Simulación") },
                navigationIcon = {
                    IconButton(onClick = { onNavigateBack?.invoke() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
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
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                state.error != null && state.physicalTests.isEmpty() && state.selectedTest == null -> {
                    ErrorContent(
                        error = state.error!!,
                        onRetry = { viewModel.onEvent(CreateTestSimulationEvent.Refresh) },
                        onNavigateBack = onNavigateBack
                    )
                }
                else -> {
                    CreateTestSimulationContent(
                        state = state,
                        onEvent = viewModel::onEvent,
                        saveButtonLabel = "Guardar Cambios"
                    )
                }
            }
        }
    }
}

/**
 * Screen for creating a TEST_SIMULATION training for a group.
 * Reuses the same form as CreateTestSimulationScreen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGroupTestSimulationScreen(
    viewModel: CreateGroupTestSimulationViewModel,
    onNavigateBack: (() -> Unit)? = null,
    onTrainingCreated: ((String) -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.onEvent(CreateTestSimulationEvent.Refresh)
    }

    LaunchedEffect(state.createdTrainingId) {
        state.createdTrainingId?.let { trainingId ->
            onTrainingCreated?.invoke(trainingId)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Simulación de Prueba") },
                navigationIcon = {
                    IconButton(onClick = { onNavigateBack?.invoke() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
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
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                state.error != null && state.physicalTests.isEmpty() -> {
                    ErrorContent(
                        error = state.error!!,
                        onRetry = { viewModel.onEvent(CreateTestSimulationEvent.Refresh) },
                        onNavigateBack = onNavigateBack
                    )
                }
                else -> {
                    CreateTestSimulationContent(
                        state = state,
                        onEvent = viewModel::onEvent,
                        oppositionWarning = if (state.oppositionMissing)
                            "Este grupo no tiene oposición configurada. Asigna una oposición al grupo para poder crear simulaciones de prueba."
                        else null
                    )
                }
            }
        }
    }
}
