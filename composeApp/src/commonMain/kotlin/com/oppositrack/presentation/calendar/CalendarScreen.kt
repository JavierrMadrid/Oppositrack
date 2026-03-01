package com.oppositrack.presentation.calendar

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FabPosition
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.User
import com.oppositrack.presentation.components.NoteCard
import com.oppositrack.presentation.components.TrainingCard
import com.oppositrack.presentation.components.WeekStrip
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.trainer.calendar.TrainerCalendarEvent
import com.oppositrack.presentation.trainer.calendar.TrainerCalendarState
import com.oppositrack.presentation.trainer.calendar.TrainerCalendarViewModel
import com.oppositrack.presentation.trainer.calendar.TrainingFilterType
import kotlinx.datetime.*
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import kotlin.time.Instant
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
    onNavigateToSelectTemplate: ((String?, String?, LocalDateTime) -> Unit)? = null,
    onNavigateToMonthlyCalendar: ((year: Int, month: Int) -> Unit)? = null,
    onNavigateToNoteDetail: ((String) -> Unit)? = null,
    onNavigateToCreateTrainerTraining: ((LocalDate) -> Unit)? = null,
    onNavigateToCreateTrainerNote: ((LocalDate) -> Unit)? = null,
) {
    if (isClient) {
        CalendarScreenClient(
            onNavigateToTrainingDetail = onNavigateToTrainingDetail,
            onNavigateToCreateTraining = onNavigateToCreateTraining,
            onNavigateToMonthlyCalendar = onNavigateToMonthlyCalendar,
            onNavigateToNoteDetail = onNavigateToNoteDetail
        )
    } else {
        CalendarScreenTrainer(
            onNavigateToTrainingDetail = onNavigateToTrainingDetail,
            onNavigateToCreateTrainerTraining = onNavigateToCreateTrainerTraining,
            onNavigateToCreateTrainerNote = onNavigateToCreateTrainerNote,
            onNavigateToMonthlyCalendar = onNavigateToMonthlyCalendar,
            onNavigateToNoteDetail = onNavigateToNoteDetail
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
    onNavigateToCreateTraining: (() -> Unit)?,
    onNavigateToMonthlyCalendar: ((year: Int, month: Int) -> Unit)? = null,
    onNavigateToNoteDetail: ((String) -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var dragAccumulated by remember { mutableStateOf(0f) }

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
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragAccumulated < -80f) {
                                viewModel.onEvent(
                                    CalendarEvent.SelectDate(state.selectedDate.plus(1, DateTimeUnit.DAY))
                                )
                            } else if (dragAccumulated > 80f) {
                                viewModel.onEvent(
                                    CalendarEvent.SelectDate(state.selectedDate.minus(1, DateTimeUnit.DAY))
                                )
                            }
                            dragAccumulated = 0f
                        },
                        onDragCancel = { dragAccumulated = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragAccumulated += dragAmount }
                    )
                }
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

                // Month picker button — opens full monthly calendar screen
                FilledTonalButton(
                    onClick = {
                        onNavigateToMonthlyCalendar?.invoke(
                            state.selectedDate.year,
                            state.selectedDate.month.number
                        )
                    },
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
                            if (training.isNote) {
                                NoteCard(
                                    training = training,
                                    onClick = {
                                        onNavigateToNoteDetail?.invoke(training.id)
                                    }
                                )
                            } else {
                                TrainingCard(
                                    training = training,
                                    onClick = {
                                        viewModel.onEvent(CalendarEvent.NavigateToTrainingDetail(training.id))
                                        onNavigateToTrainingDetail?.invoke(training.id, false)
                                    }
                                )
                            }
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

}
// Note: DatePickerModal removed – month selection is now handled via MonthlyCalendarScreen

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
    onNavigateToCreateTrainerTraining: ((LocalDate) -> Unit)? = null,
    onNavigateToCreateTrainerNote: ((LocalDate) -> Unit)? = null,
    onNavigateToMonthlyCalendar: ((year: Int, month: Int) -> Unit)? = null,
    onNavigateToNoteDetail: ((String) -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var dragAccumulated by remember { mutableStateOf(0f) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            // FAB principal (esquina inferior derecha): añadir entrenamiento
            FloatingActionButton(
                onClick = {
                    onNavigateToCreateTrainerTraining?.invoke(state.selectedDate)
                },
                containerColor = MaterialTheme.colorScheme.primary,
                shape = ButtonShape
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Añadir entrenamiento"
                )
            }
        },
        floatingActionButtonPosition = FabPosition.End
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragAccumulated < -80f) {
                                    viewModel.onEvent(
                                        TrainerCalendarEvent.SelectDate(state.selectedDate.plus(1, DateTimeUnit.DAY))
                                    )
                                } else if (dragAccumulated > 80f) {
                                    viewModel.onEvent(
                                        TrainerCalendarEvent.SelectDate(state.selectedDate.minus(1, DateTimeUnit.DAY))
                                    )
                                }
                                dragAccumulated = 0f
                            },
                            onDragCancel = { dragAccumulated = 0f },
                            onHorizontalDrag = { _, dragAmount -> dragAccumulated += dragAmount }
                        )
                    }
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

                    // Month picker button — opens full monthly calendar screen
                    FilledTonalButton(
                        onClick = {
                            onNavigateToMonthlyCalendar?.invoke(
                                state.selectedDate.year,
                                state.selectedDate.month.number
                            )
                        },
                        shape = ButtonShape
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "Ver mes completo",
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

                        // All notes (trainer's own + client notes) — always at top
                        state.allNotes.forEach { note ->
                            item(key = "note_${note.id}") {
                                NoteCard(
                                    training = note,
                                    onClick = {
                                        onNavigateToNoteDetail?.invoke(note.id)
                                    }
                                )
                            }
                        }

                        // Non-note trainings grouped by client
                        state.trainingsGroupedByClient.entries.forEach { (client, trainings) ->
                            trainings.forEach { training ->
                                item(key = "training_${training.id}") {
                                    TrainingCard(
                                        training = training,
                                        isTrainerView = true,
                                        groupName = training.groupId?.let { state.groupIdToNameMap[it] },
                                        clientName = if (training.groupId == null) client.name else null,
                                        clientOpposition = if (training.groupId == null) client.oppositionName else null,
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

            // FAB secundario: nota del entrenador (esquina inferior izquierda)
            FloatingActionButton(
                onClick = { onNavigateToCreateTrainerNote?.invoke(state.selectedDate) },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(
                        start = 16.dp,
                        bottom = paddingValues.calculateBottomPadding() + 16.dp
                    ),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = ButtonShape
            ) {
                Icon(
                    imageVector = Icons.Default.EditNote,
                    contentDescription = "Añadir nota"
                )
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
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, true),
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
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, true),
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
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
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
