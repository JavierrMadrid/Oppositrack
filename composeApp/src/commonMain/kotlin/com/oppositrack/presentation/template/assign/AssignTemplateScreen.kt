package com.oppositrack.presentation.template.assign

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.TrainingTemplate
import com.oppositrack.domain.model.User
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.util.formatExamDateShort
import com.oppositrack.presentation.util.formatShortDateList
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * Assign Template Screen (TRAINER role)
 *
 * Permite asignar una plantilla en una fecha concreta o repetirla durante
 * varias semanas (P-12) a los clientes y grupos elegidos.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignTemplateScreen(
    viewModel: AssignTemplateViewModel,
    onNavigateBack: () -> Unit,
    onAssignmentSuccess: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    // La asignación de una sola fecha cierra la pantalla al terminar; la de
    // semanas muestra primero el resumen y navega al confirmarlo.
    LaunchedEffect(state.singleAssignmentDone) {
        if (state.singleAssignmentDone) onAssignmentSuccess()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Asignar plantilla") },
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
            // En tablets y plegables el contenido se centra y no se estira
            // hasta los bordes; en móvil ocupa todo el ancho disponible.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(max = 640.dp)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.lg)
                ) {
                    // Template info card
                    state.template?.let { template ->
                        item { TemplateInfoCard(template = template) }
                    }

                    // Mode selector
                    item {
                        AssignModeSelector(
                            mode = state.mode,
                            enabled = !state.isAssigningAny,
                            onModeChange = { viewModel.onEvent(AssignTemplateEvent.SelectMode(it)) }
                        )
                    }

                    when (state.mode) {
                        AssignMode.SINGLE_DATE -> {
                            item {
                                DateTimeSection(
                                    selectedDate = state.selectedDate,
                                    selectedTime = state.selectedTime,
                                    enabled = !state.isAssigning,
                                    onDateClick = {
                                        viewModel.onEvent(AssignTemplateEvent.OpenDatePicker)
                                    },
                                    onTimeClick = {
                                        viewModel.onEvent(AssignTemplateEvent.OpenTimePicker)
                                    }
                                )
                            }
                        }

                        AssignMode.WEEKS -> {
                            item {
                                WeekScheduleCard(
                                    startDate = state.weekStartDate,
                                    weekHour = state.weekHour,
                                    weekMinute = state.weekMinute,
                                    weeks = state.weeks,
                                    selectedDays = state.selectedDays,
                                    weeksError = state.weeksError,
                                    daysError = state.daysError,
                                    enabled = !state.isAssigningWeeks,
                                    onStartDateClick = {
                                        viewModel.onEvent(AssignTemplateEvent.OpenDatePicker)
                                    },
                                    onTimeClick = {
                                        viewModel.onEvent(AssignTemplateEvent.OpenTimePicker)
                                    },
                                    onWeeksChange = {
                                        viewModel.onEvent(AssignTemplateEvent.SetWeeks(it))
                                    },
                                    onToggleDay = {
                                        viewModel.onEvent(AssignTemplateEvent.ToggleWeekDay(it))
                                    }
                                )
                            }

                            item {
                                WeekSummaryCard(
                                    dates = state.weekDates,
                                    weeks = state.weeks
                                )
                            }
                        }
                    }

                    // Recipients
                    if (state.clients.isEmpty() && state.groups.isEmpty()) {
                        item { EmptyRecipientsCard() }
                    } else {
                        item {
                            RecipientsHeader(targetsError = state.targetsError)
                        }
                    }

                    if (state.clients.isNotEmpty()) {
                        item {
                            Text(
                                text = "Clientes",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        items(state.clients, key = { it.id }) { client ->
                            ClientCheckboxItem(
                                client = client,
                                isSelected = state.selectedClientIds.contains(client.id),
                                onToggle = {
                                    viewModel.onEvent(AssignTemplateEvent.ToggleClient(client.id))
                                }
                            )
                        }
                    }

                    if (state.groups.isNotEmpty()) {
                        item {
                            Text(
                                text = "Grupos",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        items(state.groups, key = { it.id }) { group ->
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
                            maxLines = 5,
                            enabled = !state.isAssigningAny
                        )
                    }

                    // Error message (carga, sesión o fallo del caso de uso)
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
                        AssignButton(
                            mode = state.mode,
                            isAssigning = state.isAssigningAny,
                            enabled = state.template != null,
                            sessionCount = state.weekDates.size,
                            onClick = {
                                viewModel.onEvent(
                                    if (state.mode == AssignMode.WEEKS) {
                                        AssignTemplateEvent.AssignWeeks
                                    } else {
                                        AssignTemplateEvent.AssignTemplate
                                    }
                                )
                            }
                        )
                    }

                    // Bottom spacer
                    item {
                        Spacer(modifier = Modifier.height(Spacing.xxxl))
                    }
                }
            }
        }
    }

    // Date picker dialog (fecha única o inicio de la repetición)
    if (state.showDatePicker) {
        val pickerDate = if (state.mode == AssignMode.WEEKS) {
            state.weekStartDate
        } else {
            state.selectedDate
        }
        DatePickerModal(
            selectedDate = pickerDate,
            onDateSelected = {
                viewModel.onEvent(
                    if (state.mode == AssignMode.WEEKS) {
                        AssignTemplateEvent.SelectStartDate(it)
                    } else {
                        AssignTemplateEvent.SelectDate(it)
                    }
                )
            },
            onDismiss = {
                viewModel.onEvent(AssignTemplateEvent.CloseDatePicker)
            }
        )
    }

    // Time picker dialog
    if (state.showTimePicker) {
        val pickerTime = if (state.mode == AssignMode.WEEKS) {
            LocalTime(state.weekHour, state.weekMinute)
        } else {
            state.selectedTime
        }
        TimePickerModal(
            selectedTime = pickerTime,
            onTimeSelected = {
                viewModel.onEvent(
                    if (state.mode == AssignMode.WEEKS) {
                        AssignTemplateEvent.SelectWeekTime(it)
                    } else {
                        AssignTemplateEvent.SelectTime(it)
                    }
                )
            },
            onDismiss = {
                viewModel.onEvent(AssignTemplateEvent.CloseTimePicker)
            }
        )
    }

    // P-12 · resumen de la asignación por semanas
    state.weekSummary?.let { summary ->
        WeekSummaryDialog(
            summary = summary,
            onDismiss = {
                viewModel.onEvent(AssignTemplateEvent.DismissWeekSummary)
                onAssignmentSuccess()
            }
        )
    }
}

@Composable
private fun TemplateInfoCard(template: TrainingTemplate) {
    ModernCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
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

            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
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
internal fun AssignModeSelector(
    mode: AssignMode,
    enabled: Boolean,
    onModeChange: (AssignMode) -> Unit
) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
            selected = mode == AssignMode.SINGLE_DATE,
            onClick = { onModeChange(AssignMode.SINGLE_DATE) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            enabled = enabled
        ) {
            Text("Una fecha", style = MaterialTheme.typography.labelLarge)
        }
        SegmentedButton(
            selected = mode == AssignMode.WEEKS,
            onClick = { onModeChange(AssignMode.WEEKS) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            enabled = enabled
        ) {
            Text("Por semanas", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun DateTimeSection(
    selectedDate: LocalDate?,
    selectedTime: LocalTime?,
    enabled: Boolean,
    onDateClick: () -> Unit,
    onTimeClick: () -> Unit
) {
    ModernCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(
                text = "Fecha y hora",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                OutlinedButton(
                    onClick = onDateClick,
                    modifier = Modifier.weight(1f),
                    enabled = enabled
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(Spacing.sm))
                    Text(text = selectedDate?.let { formatExamDateShort(it) } ?: "Fecha")
                }

                OutlinedButton(
                    onClick = onTimeClick,
                    modifier = Modifier.weight(1f),
                    enabled = enabled
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(Spacing.sm))
                    Text(text = selectedTime?.let { formatTime(it.hour, it.minute) } ?: "Hora")
                }
            }
        }
    }
}

/**
 * Configuración de la repetición semanal: inicio, hora, número de semanas y
 * días. Los errores se muestran junto al campo que falla.
 */
@Composable
internal fun WeekScheduleCard(
    startDate: LocalDate?,
    weekHour: Int,
    weekMinute: Int,
    weeks: Int,
    selectedDays: Set<DayOfWeek>,
    weeksError: String?,
    daysError: String?,
    enabled: Boolean,
    onStartDateClick: () -> Unit,
    onTimeClick: () -> Unit,
    onWeeksChange: (Int) -> Unit,
    onToggleDay: (DayOfWeek) -> Unit
) {
    ModernCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(
                text = "Repetir por semanas",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                OutlinedButton(
                    onClick = onStartDateClick,
                    modifier = Modifier.weight(1f),
                    enabled = enabled
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(Spacing.sm))
                    Text(
                        text = startDate?.let { "Desde ${formatExamDateShort(it)}" } ?: "Inicio",
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onTimeClick,
                    modifier = Modifier.weight(0.7f),
                    enabled = enabled
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(Spacing.sm))
                    Text(text = formatTime(weekHour, weekMinute))
                }
            }

            if (startDate != null && startDate.dayOfWeek != DayOfWeek.MONDAY) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "La semana empieza el lunes: los días anteriores al inicio " +
                            "no se asignan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Semanas (1..12)
            Text(
                text = "Semanas",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                for (option in AssignTemplateState.MIN_WEEKS..AssignTemplateState.MAX_WEEKS) {
                    FilterChip(
                        selected = weeks == option,
                        onClick = { onWeeksChange(option) },
                        enabled = enabled,
                        label = { Text(option.toString()) },
                        modifier = Modifier.semantics {
                            contentDescription = weeksLabel(option)
                        }
                    )
                }
            }
            weeksError?.let {
                InlineFieldError(text = it)
            }

            // Días de la semana
            Text(
                text = "Días de la semana",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                weekDays.forEach { (day, shortLabel, fullLabel) ->
                    FilterChip(
                        selected = selectedDays.contains(day),
                        onClick = { onToggleDay(day) },
                        enabled = enabled,
                        label = { Text(shortLabel) },
                        modifier = Modifier.semantics {
                            contentDescription = fullLabel
                        }
                    )
                }
            }
            daysError?.let {
                InlineFieldError(text = it)
            }
        }
    }
}

@Composable
private fun InlineFieldError(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall
    )
}

/**
 * Resumen en vivo: "12 sesiones en 4 semanas: 30 nov, 2 dic, 4 dic…".
 */
@Composable
internal fun WeekSummaryCard(
    dates: List<LocalDate>,
    weeks: Int
) {
    ModernCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = "Resumen de la programación",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (dates.isEmpty()) {
                Text(
                    text = "Elige los días de la semana para ver las sesiones que se crearán.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "${sessionsLabel(dates.size)} en ${weeksLabel(weeks)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = formatShortDateList(dates),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RecipientsHeader(targetsError: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = "Destinatarios",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Puedes combinar clientes sueltos y grupos.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        targetsError?.let { InlineFieldError(text = it) }
    }
}

@Composable
private fun EmptyRecipientsCard() {
    ModernCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(
                text = "Sin destinatarios todavía",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Aún no tienes clientes ni grupos. Invita a un cliente o crea un " +
                    "grupo para poder asignar plantillas.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AssignButton(
    mode: AssignMode,
    isAssigning: Boolean,
    enabled: Boolean,
    sessionCount: Int,
    onClick: () -> Unit
) {
    val label = when {
        isAssigning && mode == AssignMode.WEEKS -> "Creando sesiones..."
        isAssigning -> "Asignando..."
        mode == AssignMode.WEEKS && sessionCount > 0 -> "Crear ${sessionsLabel(sessionCount)}"
        mode == AssignMode.WEEKS -> "Crear sesiones"
        else -> "Asignar entrenamiento"
    }

    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled && !isAssigning
    ) {
        if (isAssigning) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(modifier = Modifier.width(Spacing.sm))
        }
        Text(text = label)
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

/**
 * Diálogo de cierre de la asignación por semanas: entrenamientos creados y
 * fechas que fallaron, para poder reintentar solo esas.
 */
@Composable
internal fun WeekSummaryDialog(
    summary: WeekAssignSummary,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (summary.hasFailures) {
                    Icons.Default.Warning
                } else {
                    Icons.Default.CheckCircle
                },
                contentDescription = null
            )
        },
        title = {
            Text(
                if (summary.hasFailures) {
                    "Asignación con incidencias"
                } else {
                    "Asignación completada"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    text = if (summary.createdCount == 1) {
                        "Se ha creado 1 entrenamiento."
                    } else {
                        "Se han creado ${summary.createdCount} entrenamientos."
                    }
                )

                if (summary.hasFailures) {
                    Text(
                        text = "No se pudieron asignar: " +
                            formatShortDateList(summary.failedDates, max = 6),
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = "El resto de fechas sí quedaron programadas. " +
                            "Puedes volver a intentarlo solo con esas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Todas las fechas se programaron correctamente.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (summary.succeededDates.isNotEmpty()) {
                    Text(
                        text = "Fechas: ${formatShortDateList(summary.succeededDates, max = 6)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Hecho")
            }
        }
    )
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

private fun formatTime(hour: Int, minute: Int): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

private fun sessionsLabel(count: Int): String =
    if (count == 1) "1 sesión" else "$count sesiones"

private fun weeksLabel(count: Int): String =
    if (count == 1) "1 semana" else "$count semanas"

/**
 * Días de la semana en orden ISO con su inicial y su nombre completo (para el
 * lector de pantalla).
 */
private val weekDays = listOf(
    Triple(DayOfWeek.MONDAY, "L", "Lunes"),
    Triple(DayOfWeek.TUESDAY, "M", "Martes"),
    Triple(DayOfWeek.WEDNESDAY, "X", "Miércoles"),
    Triple(DayOfWeek.THURSDAY, "J", "Jueves"),
    Triple(DayOfWeek.FRIDAY, "V", "Viernes"),
    Triple(DayOfWeek.SATURDAY, "S", "Sábado"),
    Triple(DayOfWeek.SUNDAY, "D", "Domingo")
)
