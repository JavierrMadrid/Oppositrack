package com.oppositrack.presentation.template.assign

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.presentation.components.ModernCard
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant

/**
 * Assign Template Screen (TRAINER role)
 * Allows trainer to assign a template to clients/groups with schedule
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignTemplateScreen(
    viewModel: AssignTemplateViewModel,
    onNavigateBack: () -> Unit,
    onAssignmentSuccess: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    // Handle assignment success
    LaunchedEffect(state.isAssigning) {
        if (!state.isAssigning && state.error == null &&
            (state.selectedClientIds.isNotEmpty() || state.selectedGroupIds.isNotEmpty())) {
            // Check if we just finished assigning
            onAssignmentSuccess()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Asignar Plantilla") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { paddingValues ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Template info card
                state.template?.let { template ->
                    item {
                        TemplateInfoCard(template = template)
                    }
                }

                // Date and time selection
                item {
                    DateTimeSection(
                        selectedDate = state.selectedDate,
                        selectedTime = state.selectedTime,
                        onDateClick = { viewModel.onEvent(AssignTemplateEvent.OpenDatePicker) },
                        onTimeClick = { viewModel.onEvent(AssignTemplateEvent.OpenTimePicker) }
                    )
                }

                // Client selection
                if (state.clients.isNotEmpty()) {
                    item {
                        Text(
                            text = "Seleccionar Clientes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    items(state.clients) { client ->
                        ClientCheckboxItem(
                            client = client,
                            isSelected = state.selectedClientIds.contains(client.id),
                            onToggle = {
                                viewModel.onEvent(AssignTemplateEvent.ToggleClient(client.id))
                            }
                        )
                    }
                }

                // Group selection
                if (state.groups.isNotEmpty()) {
                    item {
                        Text(
                            text = "Seleccionar Grupos",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 16.dp)
                        )
                    }

                    items(state.groups) { group ->
                        GroupCheckboxItem(
                            group = group,
                            isSelected = state.selectedGroupIds.contains(group.id),
                            onToggle = {
                                viewModel.onEvent(AssignTemplateEvent.ToggleGroup(group.id))
                            }
                        )
                    }
                }

                // Notes field
                item {
                    OutlinedTextField(
                        value = state.notes,
                        onValueChange = {
                            viewModel.onEvent(AssignTemplateEvent.UpdateNotes(it))
                        },
                        label = { Text("Notas (opcional)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 5
                    )
                }

                // Error message
                state.error?.let { error ->
                    item {
                        Text(
                            text = error,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                // Assign button
                item {
                    Button(
                        onClick = { viewModel.onEvent(AssignTemplateEvent.AssignTemplate) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.isAssigning
                    ) {
                        if (state.isAssigning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = if (state.isAssigning) "Asignando..." else "Asignar Entrenamiento"
                        )
                    }
                }

                // Bottom spacer
                item {
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }

    // Date picker dialog
    if (state.showDatePicker) {
        DatePickerModal(
            selectedDate = state.selectedDate,
            onDateSelected = {
                viewModel.onEvent(AssignTemplateEvent.SelectDate(it))
            },
            onDismiss = {
                viewModel.onEvent(AssignTemplateEvent.CloseDatePicker)
            }
        )
    }

    // Time picker dialog
    if (state.showTimePicker) {
        TimePickerModal(
            selectedTime = state.selectedTime,
            onTimeSelected = {
                viewModel.onEvent(AssignTemplateEvent.SelectTime(it))
            },
            onDismiss = {
                viewModel.onEvent(AssignTemplateEvent.CloseTimePicker)
            }
        )
    }
}

@Composable
private fun TemplateInfoCard(template: com.oppositrack.domain.model.TrainingTemplate) {
    ModernCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = template.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            if (template.description.isNotBlank()) {
                Text(
                    text = template.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = {},
                    label = { Text("${template.exerciseCount} ejercicios") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.FitnessCenter,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
                AssistChip(
                    onClick = {},
                    label = { Text("${template.estimatedDuration} min") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun DateTimeSection(
    selectedDate: LocalDate?,
    selectedTime: LocalTime?,
    onDateClick: () -> Unit,
    onTimeClick: () -> Unit
) {
    ModernCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Fecha y Hora",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Date button
                OutlinedButton(
                    onClick = onDateClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = selectedDate?.toString() ?: "Fecha"
                    )
                }

                // Time button
                OutlinedButton(
                    onClick = onTimeClick,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = selectedTime?.let {
                            "${it.hour.toString().padStart(2, '0')}:${it.minute.toString().padStart(2, '0')}"
                        } ?: "Hora"
                    )
                }
            }
        }
    }
}

@Composable
private fun ClientCheckboxItem(
    client: User,
    isSelected: Boolean,
    onToggle: () -> Unit
) {
    ModernCard(
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = client.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = client.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggle() }
            )
        }
    }
}

@Composable
private fun GroupCheckboxItem(
    group: TrainerGroup,
    isSelected: Boolean,
    onToggle: () -> Unit
) {
    ModernCard(
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                if (group.description != null && group.description.isNotBlank()) {
                    Text(
                        text = group.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggle() }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerModal(
    selectedDate: LocalDate?,
    onDateSelected: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = selectedDate?.atTime(12, 0)
            ?.toInstant(TimeZone.currentSystemDefault())
            ?.toEpochMilliseconds()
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerModal(
    selectedTime: LocalTime?,
    onTimeSelected: (LocalTime) -> Unit,
    onDismiss: () -> Unit
) {
    val timePickerState = rememberTimePickerState(
        initialHour = selectedTime?.hour ?: 12,
        initialMinute = selectedTime?.minute ?: 0,
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                onTimeSelected(
                    LocalTime(
                        hour = timePickerState.hour,
                        minute = timePickerState.minute
                    )
                )
            }) {
                Text("Aceptar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
        text = {
            TimePicker(state = timePickerState)
        }
    )
}
