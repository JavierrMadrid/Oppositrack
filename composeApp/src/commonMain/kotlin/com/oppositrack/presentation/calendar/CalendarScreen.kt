package com.oppositrack.presentation.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.User
import com.oppositrack.presentation.components.TrainingCard
import com.oppositrack.presentation.components.WeekStrip
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.trainer.calendar.TrainerCalendarEvent
import com.oppositrack.presentation.trainer.calendar.TrainerCalendarState
import com.oppositrack.presentation.trainer.calendar.TrainerCalendarViewModel
import com.oppositrack.presentation.trainer.calendar.TrainingFilterType
import kotlinx.datetime.*
import kotlin.time.Instant
import kotlin.time.Clock
import org.koin.compose.viewmodel.koinViewModel

/**
 * Calendar screen - different content based on user role
 *
 * CLIENT: WeekStrip + Trainings for selected day + FAB to create
 * TRAINER: WeekStrip + Trainings grouped by client + FAB to assign
 *
 * @param isClient True if user is CLIENT, false if TRAINER
 * @param onNavigateToTrainingDetail Optional callback to navigate to training detail
 * @param onNavigateToCreateTraining Optional callback to navigate to create training (CLIENT only)
 * @param onNavigateToCreateTrainingForClient Optional callback to navigate to create training for a specific client (TRAINER only)
 * @param onNavigateToSelectTemplate Optional callback to navigate to template selection for client (TRAINER only)
 */
@Composable
fun CalendarScreen(
    isClient: Boolean,
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)? = null,
    onNavigateToCreateTraining: (() -> Unit)? = null,
    onNavigateToCreateTrainingForClient: ((String, String, LocalDateTime) -> Unit)? = null,
    onNavigateToSelectTemplate: ((String?, String?, LocalDateTime) -> Unit)? = null,  // clientId, groupId, dateTime
    onNavigateToCreateTestSimulation: ((String, LocalDateTime) -> Unit)? = null,  // clientId, dateTime (TRAINER only)
    onNavigateToCreateGroupTestSimulation: ((String, LocalDateTime) -> Unit)? = null  // groupId, dateTime (TRAINER only)
) {
    if (isClient) {
        CalendarScreenClient(
            onNavigateToTrainingDetail = onNavigateToTrainingDetail,
            onNavigateToCreateTraining = onNavigateToCreateTraining
        )
    } else {
        CalendarScreenTrainer(
            onNavigateToTrainingDetail = onNavigateToTrainingDetail,
            onNavigateToCreateTraining = onNavigateToCreateTrainingForClient,
            onNavigateToSelectTemplate = onNavigateToSelectTemplate,
            onNavigateToCreateTestSimulation = onNavigateToCreateTestSimulation,
            onNavigateToCreateGroupTestSimulation = onNavigateToCreateGroupTestSimulation
        )
    }
}

/**
 * Calendar screen for CLIENT role
 */
@Composable
private fun CalendarScreenClient(
    viewModel: CalendarViewModel = koinViewModel(),
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)?,
    onNavigateToCreateTraining: (() -> Unit)?
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    viewModel.onEvent(CalendarEvent.CreateTraining(state.selectedDate))
                    onNavigateToCreateTraining?.invoke()
                },
                containerColor = MaterialTheme.colorScheme.primary,
                shape = ButtonShape
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Crear entrenamiento"
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Header with title and month picker button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Calendario",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )

                // Month picker button
                FilledTonalButton(
                    onClick = { viewModel.onEvent(CalendarEvent.OpenMonthPicker) },
                    shape = ButtonShape
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "Seleccionar mes",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = formatMonthYear(state.selectedDate),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // Week strip
            WeekStrip(
                selectedDate = state.selectedDate,
                onDateSelected = { date ->
                    viewModel.onEvent(CalendarEvent.SelectDate(date))
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // Content: trainings list
            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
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

                state.trainings.isEmpty() -> {
                    // Empty state
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                            Text(
                                text = "No hay entrenamientos",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatDateLong(state.selectedDate),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FilledTonalButton(
                                onClick = {
                                    viewModel.onEvent(CalendarEvent.CreateTraining(state.selectedDate))
                                    onNavigateToCreateTraining?.invoke()
                                },
                                shape = ButtonShape
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Crear entrenamiento")
                            }
                        }
                    }
                }

                else -> {
                    // Trainings list
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Text(
                                text = formatDateLong(state.selectedDate),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }

                        items(state.trainings) { training ->
                            TrainingCard(
                                training = training,
                                onClick = {
                                    viewModel.onEvent(CalendarEvent.NavigateToTrainingDetail(training.id))
                                    onNavigateToTrainingDetail?.invoke(training.id, false)
                                }
                            )
                        }

                        // Bottom spacer for FAB
                        item {
                            Spacer(modifier = Modifier.height(80.dp))
                        }
                    }
                }
            }
        }
    }

    // Month picker dialog (Material3 DatePicker)
    if (state.showMonthPicker) {
        DatePickerModal(
            selectedDate = state.selectedDate,
            onDateSelected = { date ->
                viewModel.onEvent(CalendarEvent.SelectDate(date))
            },
            onDismiss = {
                viewModel.onEvent(CalendarEvent.CloseMonthPicker)
            }
        )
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
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = selectedDate.atTime(12, 0)
            .toInstant(TimeZone.currentSystemDefault())
            .toEpochMilliseconds()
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
 * Calendar screen for TRAINER role
 * Shows trainings for all trainer's clients, grouped by client
 */
@Composable
private fun CalendarScreenTrainer(
    viewModel: TrainerCalendarViewModel = koinViewModel(),
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)? = null,
    onNavigateToCreateTraining: ((String, String, LocalDateTime) -> Unit)? = null,
    onNavigateToSelectTemplate: ((String?, String?, LocalDateTime) -> Unit)? = null,  // clientId, groupId, dateTime
    onNavigateToCreateTestSimulation: ((String, LocalDateTime) -> Unit)? = null,  // clientId, dateTime
    onNavigateToCreateGroupTestSimulation: ((String, LocalDateTime) -> Unit)? = null  // groupId, dateTime
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showCreateTrainingDialog by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateTrainingDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                shape = ButtonShape
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Añadir entrenamiento"
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Header with title and action buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Calendario",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Filter button with badge if filters active
                    BadgedBox(
                        badge = {
                            // Contar solo los filtros compatibles con el tipo actual
                            val activeFiltersCount = listOfNotNull(
                                // Solo contar grupo si tipo != INDIVIDUAL
                                if (state.trainingFilterType != TrainingFilterType.INDIVIDUAL) state.selectedGroup else null,
                                // Solo contar cliente si tipo != GROUP
                                if (state.trainingFilterType != TrainingFilterType.GROUP) state.selectedClient else null,
                                // Opposition siempre cuenta
                                state.selectedOpposition
                            ).size
                            if (activeFiltersCount > 0) {
                                Badge { Text("$activeFiltersCount") }
                            }
                        }
                    ) {
                        IconButton(
                            onClick = { viewModel.onEvent(TrainerCalendarEvent.OpenFilterDialog) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = "Filtros"
                            )
                        }
                    }

                    // Month picker button
                    FilledTonalButton(
                        onClick = { viewModel.onEvent(TrainerCalendarEvent.OpenMonthPicker) },
                        shape = ButtonShape
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "Seleccionar mes",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = formatMonthYear(state.selectedDate),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Week strip
            WeekStrip(
                selectedDate = state.selectedDate,
                onDateSelected = { date ->
                    viewModel.onEvent(TrainerCalendarEvent.SelectDate(date))
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // Segmented button para filtrar por tipo
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                // Opción: Todos
                SegmentedButton(
                    selected = state.trainingFilterType == TrainingFilterType.ALL,
                    onClick = { viewModel.onEvent(TrainerCalendarEvent.FilterByType(TrainingFilterType.ALL)) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3)
                ) {
                    Text(
                        text = "Todos (${state.allCount})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (state.trainingFilterType == TrainingFilterType.ALL) FontWeight.SemiBold else FontWeight.Normal
                    )
                }

                // Opción: Individuales
                SegmentedButton(
                    selected = state.trainingFilterType == TrainingFilterType.INDIVIDUAL,
                    onClick = { viewModel.onEvent(TrainerCalendarEvent.FilterByType(TrainingFilterType.INDIVIDUAL)) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3)
                ) {
                    Text(
                        text = "Individuales (${state.individualCount})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (state.trainingFilterType == TrainingFilterType.INDIVIDUAL) FontWeight.SemiBold else FontWeight.Normal
                    )
                }

                // Opción: Grupos
                SegmentedButton(
                    selected = state.trainingFilterType == TrainingFilterType.GROUP,
                    onClick = { viewModel.onEvent(TrainerCalendarEvent.FilterByType(TrainingFilterType.GROUP)) },
                    shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3)
                ) {
                    Text(
                        text = "Grupos (${state.groupCount})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (state.trainingFilterType == TrainingFilterType.GROUP) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }

            // Filter chips (if filters active)
            val hasActiveFilters = state.selectedGroup != null ||
                                   state.selectedClient != null ||
                                   state.selectedOpposition != null

            if (hasActiveFilters) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Solo mostrar chip de grupo si tipo != INDIVIDUAL
                    if (state.trainingFilterType != TrainingFilterType.INDIVIDUAL) {
                        state.selectedGroup?.let { group ->
                            FilterChip(
                                selected = true,
                                onClick = { viewModel.onEvent(TrainerCalendarEvent.FilterByGroup(null)) },
                                label = { Text("Grupo: ${group.name}") }
                            )
                        }
                    }

                    // Solo mostrar chip de cliente si tipo != GROUP
                    if (state.trainingFilterType != TrainingFilterType.GROUP) {
                        state.selectedClient?.let { client ->
                            FilterChip(
                                selected = true,
                                onClick = { viewModel.onEvent(TrainerCalendarEvent.FilterByClient(null)) },
                                label = { Text("Cliente: ${client.name}") }
                            )
                        }
                    }

                    // Opposition filter applies to all types
                    state.selectedOpposition?.let { opposition ->
                        FilterChip(
                            selected = true,
                            onClick = { viewModel.onEvent(TrainerCalendarEvent.FilterByOpposition(null)) },
                            label = { Text("Oposición: ${opposition.name}") }
                        )
                    }
                }
            }

            // Content
            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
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

                state.filteredTrainings.isEmpty() -> {
                    // Empty state
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                            Text(
                                text = "No hay entrenamientos",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatDateLong(state.selectedDate),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                else -> {
                    // Trainings list grouped by client
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Text(
                                text = formatDateLong(state.selectedDate),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }

                        // Group trainings by client
                        state.trainingsGroupedByClient.entries.forEach { (client, trainings) ->
                            item(key = "header_${client.id}") {
                                // Client header: "Nombre - Oposición" (or just "Nombre" if no opposition)
                                Text(
                                    text = if (!client.oppositionName.isNullOrBlank()) {
                                        "${client.name} - ${client.oppositionName}"
                                    } else {
                                        client.name
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                                )
                            }

                            trainings.forEach { training ->
                                item(key = "training_${training.id}") {
                                    TrainingCard(
                                        training = training,
                                        isTrainerView = true,
                                        groupName = training.groupId?.let { state.groupIdToNameMap[it] },
                                        onClick = {
                                            viewModel.onEvent(
                                                TrainerCalendarEvent.NavigateToTrainingDetail(training.id)
                                            )
                                            onNavigateToTrainingDetail?.invoke(training.id, false)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Month picker dialog
    if (state.showMonthPicker) {
        DatePickerModal(
            selectedDate = state.selectedDate,
            onDateSelected = { date ->
                viewModel.onEvent(TrainerCalendarEvent.SelectDate(date))
            },
            onDismiss = {
                viewModel.onEvent(TrainerCalendarEvent.CloseMonthPicker)
            }
        )
    }

    // Filter dialog
    if (state.showFilterDialog) {
        TrainerCalendarFilterDialog(
            state = state,
            onGroupSelected = { group ->
                viewModel.onEvent(TrainerCalendarEvent.FilterByGroup(group))
            },
            onClientSelected = { client ->
                viewModel.onEvent(TrainerCalendarEvent.FilterByClient(client))
            },
            onOppositionSelected = { opposition ->
                viewModel.onEvent(TrainerCalendarEvent.FilterByOpposition(opposition))
            },
            onClearFilters = {
                viewModel.onEvent(TrainerCalendarEvent.ClearFilters)
            },
            onDismiss = {
                viewModel.onEvent(TrainerCalendarEvent.CloseFilterDialog)
            }
        )
    }

    // Create Training Dialog
    if (showCreateTrainingDialog) {
        CreateTrainingDialog(
            clients = state.availableClients,
            groups = state.availableGroups,
            selectedDate = state.selectedDate,
            onDismiss = { showCreateTrainingDialog = false },
            onConfirm = { id, creationMode, hour, minute ->
                showCreateTrainingDialog = false
                // For "BLANK" mode, use unified training creation screen
                if (creationMode == "BLANK") {
                    val dateTime = state.selectedDate.atTime(hour, minute)
                    onNavigateToCreateTraining?.invoke(id, "", dateTime)
                }
                // For "BLANK_GROUP" mode, would need special handling
                // For now, just treat it as regular blank (TODO: implement group handling)
            },
            onTemplateSelected = { clientId, hour, minute ->
                showCreateTrainingDialog = false
                // Navigate to template list to select a template for this client
                // Will then go to edit screen with client context
                val dateTime = state.selectedDate.atTime(hour, minute)
                onNavigateToSelectTemplate?.invoke(clientId, null, dateTime)
            },
            onGroupTemplateSelected = { groupId, hour, minute ->
                showCreateTrainingDialog = false
                // For groups, navigate to template list with group context
                // Will then go to edit screen and create trainings for all members
                val dateTime = state.selectedDate.atTime(hour, minute)
                onNavigateToSelectTemplate?.invoke(null, groupId, dateTime)
            },
            onTestSimulationSelected = { clientId, hour, minute ->
                showCreateTrainingDialog = false
                val dateTime = state.selectedDate.atTime(hour, minute)
                onNavigateToCreateTestSimulation?.invoke(clientId, dateTime)
            },
            onGroupTestSimulationSelected = { groupId, hour, minute ->
                showCreateTrainingDialog = false
                val dateTime = state.selectedDate.atTime(hour, minute)
                onNavigateToCreateGroupTestSimulation?.invoke(groupId, dateTime)
            }
        )
    }
}

/**
 * Format date as "Mes Año" (e.g., "Enero 2026")
 */
private fun formatMonthYear(date: LocalDate): String {
    val month = when (date.month) {
        Month.JANUARY -> "Enero"
        Month.FEBRUARY -> "Febrero"
        Month.MARCH -> "Marzo"
        Month.APRIL -> "Abril"
        Month.MAY -> "Mayo"
        Month.JUNE -> "Junio"
        Month.JULY -> "Julio"
        Month.AUGUST -> "Agosto"
        Month.SEPTEMBER -> "Septiembre"
        Month.OCTOBER -> "Octubre"
        Month.NOVEMBER -> "Noviembre"
        Month.DECEMBER -> "Diciembre"
    }
    return "$month ${date.year}"
}

/**
 * Format date as "día de mes de año" (e.g., "5 de febrero de 2026")
 */
private fun formatDateLong(date: LocalDate): String {
    val month = when (date.month) {
        Month.JANUARY -> "enero"
        Month.FEBRUARY -> "febrero"
        Month.MARCH -> "marzo"
        Month.APRIL -> "abril"
        Month.MAY -> "mayo"
        Month.JUNE -> "junio"
        Month.JULY -> "julio"
        Month.AUGUST -> "agosto"
        Month.SEPTEMBER -> "septiembre"
        Month.OCTOBER -> "octubre"
        Month.NOVEMBER -> "noviembre"
        Month.DECEMBER -> "diciembre"
    }
    return "${date.day} de $month de ${date.year}"
}

/**
 * Dialog for creating a training for a client or group
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateTrainingDialog(
    clients: List<User>,
    groups: List<TrainerGroup>,
    selectedDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (clientId: String, creationMode: String, hour: Int, minute: Int) -> Unit,
    onTemplateSelected: (clientId: String, hour: Int, minute: Int) -> Unit,
    onGroupTemplateSelected: ((groupId: String, hour: Int, minute: Int) -> Unit)? = null,
    onTestSimulationSelected: ((clientId: String, hour: Int, minute: Int) -> Unit)? = null,
    onGroupTestSimulationSelected: ((groupId: String, hour: Int, minute: Int) -> Unit)? = null
) {
    var assignmentType by remember { mutableStateOf<String?>(null) } // "CLIENT" or "GROUP"
    var selectedClient by remember { mutableStateOf<User?>(null) }
    var selectedGroup by remember { mutableStateOf<TrainerGroup?>(null) }
    var selectedCreationMode by remember { mutableStateOf<String?>(null) } // "TEMPLATE" or "BLANK"
    var expandedClient by remember { mutableStateOf(false) }
    var expandedGroup by remember { mutableStateOf(false) }

    // Time selection (default to current time)
    val currentTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    var selectedHour by remember { mutableStateOf(currentTime.hour) }
    var selectedMinute by remember { mutableStateOf(currentTime.minute) }
    var showTimePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Añadir Entrenamiento",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Fecha: ${formatDateLong(selectedDate)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Time selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Hora:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        shape = ButtonShape
                    ) {
                        Text("${selectedHour.toString().padStart(2, '0')}:${selectedMinute.toString().padStart(2, '0')}")
                    }
                }

                // Assignment type selector
                Text(
                    text = "Asignar a",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            assignmentType = "CLIENT"
                            selectedGroup = null
                        },
                        modifier = Modifier.weight(1f),
                        shape = ButtonShape,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (assignmentType == "CLIENT") {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            contentColor = if (assignmentType == "CLIENT") {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        ),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (assignmentType == "CLIENT") {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        )
                    ) {
                        Text(
                            text = "Cliente",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            assignmentType = "GROUP"
                            selectedClient = null
                        },
                        modifier = Modifier.weight(1f),
                        shape = ButtonShape,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (assignmentType == "GROUP") {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            contentColor = if (assignmentType == "GROUP") {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        ),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (assignmentType == "GROUP") {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        )
                    ) {
                        Text(
                            text = "Grupo",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                // Client selector (shown when CLIENT is selected)
                if (assignmentType == "CLIENT") {
                    ExposedDropdownMenuBox(
                        expanded = expandedClient,
                        onExpandedChange = { expandedClient = it }
                    ) {
                        OutlinedTextField(
                            value = selectedClient?.name ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Cliente") },
                            placeholder = { Text("Selecciona un cliente") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedClient)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        )

                        ExposedDropdownMenu(
                            expanded = expandedClient,
                            onDismissRequest = { expandedClient = false }
                        ) {
                            clients.forEach { client ->
                                DropdownMenuItem(
                                    text = { Text(client.name) },
                                    onClick = {
                                        selectedClient = client
                                        expandedClient = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Group selector (shown when GROUP is selected)
                if (assignmentType == "GROUP") {
                    ExposedDropdownMenuBox(
                        expanded = expandedGroup,
                        onExpandedChange = { expandedGroup = it }
                    ) {
                        OutlinedTextField(
                            value = selectedGroup?.name ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Grupo") },
                            placeholder = { Text("Selecciona un grupo") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedGroup)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        )

                        ExposedDropdownMenu(
                            expanded = expandedGroup,
                            onDismissRequest = { expandedGroup = false }
                        ) {
                            groups.forEach { group ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = group.name,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium
                                            )
                                            group.description?.let { desc ->
                                                if (desc.isNotBlank()) {
                                                    Text(
                                                        text = desc,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    onClick = {
                                        selectedGroup = group
                                        expandedGroup = false
                                    }
                                )
                            }
                        }
                    }

                    // Info message for groups
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "El entrenamiento se asignará a todos los miembros del grupo",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                // Creation mode selector
                Text(
                    text = "Modo de Creación",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { selectedCreationMode = "TEMPLATE" },
                        modifier = Modifier.fillMaxWidth(),
                        shape = ButtonShape,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selectedCreationMode == "TEMPLATE") {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            contentColor = if (selectedCreationMode == "TEMPLATE") {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        ),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selectedCreationMode == "TEMPLATE") {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        )
                    ) {
                        Text(
                            text = "Plantilla",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = { selectedCreationMode = "BLANK" },
                        modifier = Modifier.fillMaxWidth(),
                        shape = ButtonShape,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selectedCreationMode == "BLANK") {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            contentColor = if (selectedCreationMode == "BLANK") {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        ),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selectedCreationMode == "BLANK") {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        )
                    ) {
                        Text(
                            text = "Desde Cero",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    // Opción de simulación de prueba (disponible para clientes y grupos)
                    OutlinedButton(
                        onClick = { selectedCreationMode = "TEST_SIMULATION" },
                        modifier = Modifier.fillMaxWidth(),
                        shape = ButtonShape,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selectedCreationMode == "TEST_SIMULATION") {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            contentColor = if (selectedCreationMode == "TEST_SIMULATION") {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        ),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selectedCreationMode == "TEST_SIMULATION") {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        )
                    ) {
                        Text(
                            text = "Simulación de Prueba",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

            }
        },
        confirmButton = {
            val hasValidSelection = when (assignmentType) {
                "CLIENT" -> selectedClient != null
                "GROUP" -> selectedGroup != null
                else -> false
            }
            val canConfirm = hasValidSelection && selectedCreationMode != null

            Button(
                onClick = {
                    if (selectedCreationMode != null) {
                        when (assignmentType) {
                            "CLIENT" -> {
                                if (selectedClient != null) {
                                    when (selectedCreationMode) {
                                        "TEMPLATE" -> {
                                            // For clients: navigate to template list with client context
                                            // Will then go to edit screen for individual customization
                                            onTemplateSelected(selectedClient!!.id, selectedHour, selectedMinute)
                                        }
                                        "TEST_SIMULATION" -> {
                                            // Navigate to CreateTestSimulationScreen
                                            onTestSimulationSelected?.invoke(selectedClient!!.id, selectedHour, selectedMinute)
                                        }
                                        else -> {
                                            // Create blank training for this client
                                            onConfirm(selectedClient!!.id, selectedCreationMode!!, selectedHour, selectedMinute)
                                        }
                                    }
                                }
                            }
                            "GROUP" -> {
                                if (selectedGroup != null) {
                                    when (selectedCreationMode) {
                                        "TEMPLATE" -> {
                                            // For groups: navigate to template list without context
                                            // Will then use AssignTemplateScreen to select the group
                                            onGroupTemplateSelected?.invoke(selectedGroup!!.id, selectedHour, selectedMinute)
                                        }
                                        "TEST_SIMULATION" -> {
                                            // Navigate to CreateGroupTestSimulationScreen
                                            onGroupTestSimulationSelected?.invoke(selectedGroup!!.id, selectedHour, selectedMinute)
                                        }
                                        else -> {
                                            // For blank mode with groups: pass groupId with special flag
                                            // The handler will create trainings for all group members
                                            onConfirm(selectedGroup!!.id, "BLANK_GROUP", selectedHour, selectedMinute)
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                enabled = canConfirm
            ) {
                Text("Continuar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )

    // Time picker dialog
    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = selectedHour,
            initialMinute = selectedMinute,
            is24Hour = true
        )

        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Seleccionar hora") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(onClick = {
                    selectedHour = timePickerState.hour
                    selectedMinute = timePickerState.minute
                    showTimePicker = false
                }) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

/**
 * Filter dialog for trainer calendar
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrainerCalendarFilterDialog(
    state: TrainerCalendarState,
    onGroupSelected: (TrainerGroup?) -> Unit,
    onClientSelected: (User?) -> Unit,
    onOppositionSelected: (Opposition?) -> Unit,
    onClearFilters: () -> Unit,
    onDismiss: () -> Unit
) {
    var expandedGroup by remember { mutableStateOf(false) }
    var expandedClient by remember { mutableStateOf(false) }
    var expandedOpposition by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Filtros",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Info sobre filtro de tipo activo
                if (state.trainingFilterType != TrainingFilterType.ALL) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = when (state.trainingFilterType) {
                                    TrainingFilterType.INDIVIDUAL -> "Mostrando solo entrenamientos individuales"
                                    TrainingFilterType.GROUP -> "Mostrando solo entrenamientos de grupo"
                                    TrainingFilterType.ALL -> ""
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                // Filter by Group - Deshabilitado si tipo = INDIVIDUAL
                val groupFilterEnabled = state.trainingFilterType != TrainingFilterType.INDIVIDUAL

                ExposedDropdownMenuBox(
                    expanded = expandedGroup && groupFilterEnabled,
                    onExpandedChange = { if (groupFilterEnabled) expandedGroup = it }
                ) {
                    OutlinedTextField(
                        value = state.selectedGroup?.name ?: "Todos los grupos",
                        onValueChange = {},
                        readOnly = true,
                        enabled = groupFilterEnabled,
                        label = { Text("Grupo") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedGroup)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                        supportingText = if (!groupFilterEnabled) {
                            { Text("No disponible con filtro 'Individuales'", style = MaterialTheme.typography.bodySmall) }
                        } else null
                    )

                    ExposedDropdownMenu(
                        expanded = expandedGroup,
                        onDismissRequest = { expandedGroup = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Todos los grupos") },
                            onClick = {
                                onGroupSelected(null)
                                expandedGroup = false
                            }
                        )
                        state.availableGroups.forEach { group ->
                            DropdownMenuItem(
                                text = { Text(group.name) },
                                onClick = {
                                    onGroupSelected(group)
                                    expandedGroup = false
                                }
                            )
                        }
                    }
                }

                // Filter by Client - Deshabilitado si tipo = GROUP
                val clientFilterEnabled = state.trainingFilterType != TrainingFilterType.GROUP

                ExposedDropdownMenuBox(
                    expanded = expandedClient && clientFilterEnabled,
                    onExpandedChange = { if (clientFilterEnabled) expandedClient = it }
                ) {
                    OutlinedTextField(
                        value = state.selectedClient?.name ?: "Todos los clientes",
                        onValueChange = {},
                        readOnly = true,
                        enabled = clientFilterEnabled,
                        label = { Text("Cliente") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedClient)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                        supportingText = if (!clientFilterEnabled) {
                            { Text("No disponible con filtro 'Grupos'", style = MaterialTheme.typography.bodySmall) }
                        } else null
                    )

                    ExposedDropdownMenu(
                        expanded = expandedClient,
                        onDismissRequest = { expandedClient = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Todos los clientes") },
                            onClick = {
                                onClientSelected(null)
                                expandedClient = false
                            }
                        )
                        state.availableClients.forEach { client ->
                            DropdownMenuItem(
                                text = { Text(client.name) },
                                onClick = {
                                    onClientSelected(client)
                                    expandedClient = false
                                }
                            )
                        }
                    }
                }

                // Filter by Opposition
                ExposedDropdownMenuBox(
                    expanded = expandedOpposition,
                    onExpandedChange = { expandedOpposition = it }
                ) {
                    OutlinedTextField(
                        value = state.selectedOpposition?.name ?: "Todas las oposiciones",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Oposición") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedOpposition)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    )

                    ExposedDropdownMenu(
                        expanded = expandedOpposition,
                        onDismissRequest = { expandedOpposition = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Todas las oposiciones") },
                            onClick = {
                                onOppositionSelected(null)
                                expandedOpposition = false
                            }
                        )
                        state.availableOppositions.forEach { opposition ->
                            DropdownMenuItem(
                                text = { Text(opposition.name) },
                                onClick = {
                                    onOppositionSelected(opposition)
                                    expandedOpposition = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onClearFilters()
                    onDismiss()
                }
            ) {
                Text("Limpiar filtros")
            }
        }
    )
}
