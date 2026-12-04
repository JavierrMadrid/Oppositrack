package com.oppositrack.presentation.calendar

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.User
import com.oppositrack.presentation.components.NoteCard
import com.oppositrack.presentation.components.SkeletonBox
import com.oppositrack.presentation.components.SkeletonCard
import com.oppositrack.presentation.components.SkeletonText
import com.oppositrack.presentation.components.TrainingCard
import com.oppositrack.presentation.components.TwoPaneLayout
import com.oppositrack.presentation.components.WeekStrip
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.theme.tabular
import com.oppositrack.presentation.trainer.calendar.TrainerCalendarEvent
import com.oppositrack.presentation.trainer.calendar.TrainerCalendarState
import com.oppositrack.presentation.trainer.calendar.TrainerCalendarViewModel
import com.oppositrack.presentation.trainer.calendar.TrainingFilterType
import kotlinx.datetime.*
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import kotlin.time.Instant
import org.koin.compose.viewmodel.koinViewModel

/** Alto de los huecos de día simulados en el esqueleto de carga. */
private val DaySkeletonHeight = 64.dp

/** Alto del título de fecha simulado. */
private val DateSkeletonHeight = 20.dp

/** Número de días simulados que caben en una fila estrecha. */
private const val DaySkeletonCount = 6

/** Hueco inferior de las listas para que el FAB no tape la última tarjeta. */
private val FabClearance = 80.dp

/** Esqueleto de la agenda con la tira de semana y tres tarjetas. */
private const val AgendaSkeletonCards = 3

/**
 * Calendar screen - different content based on user role
 *
 * CLIENT: WeekStrip + Trainings for selected day + FAB to create
 * TRAINER: WeekStrip + Trainings grouped by client + FAB to assign
 *
 * @param isClient True if user is CLIENT, false if TRAINER
 * @param onNavigateToTrainingDetail Optional callback to navigate to training detail
 * @param onNavigateToCreateTraining Optional callback to navigate to create training on the
 *   selected day (CLIENT only). Recibe el día elegido para que el formulario arranque en esa fecha.
 * @param onNavigateToCreateTrainingForClient Optional callback to navigate to create training for a specific client (TRAINER only)
 * @param onNavigateToSelectTemplate Optional callback to navigate to template selection for client (TRAINER only)
 * @param useTwoPane V-05 · decisión de maestro-detalle ya calculada por el
 *   contenedor (MainScreen, que conoce el ancho de la ventana). Si es null cada
 *   rol la calcula con el ancho que tiene disponible.
 */
@Composable
fun CalendarScreen(
    isClient: Boolean,
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)? = null,
    onNavigateToCreateTraining: ((LocalDate) -> Unit)? = null,
    onNavigateToCreateTrainingForClient: ((String, String, LocalDateTime) -> Unit)? = null,
    onNavigateToSelectTemplate: ((String?, String?, LocalDateTime) -> Unit)? = null,
    onNavigateToMonthlyCalendar: ((year: Int, month: Int) -> Unit)? = null,
    onNavigateToNoteDetail: ((String) -> Unit)? = null,
    onNavigateToCreateTrainerTraining: ((LocalDate) -> Unit)? = null,
    onNavigateToCreateTrainerNote: ((LocalDate) -> Unit)? = null,
    useTwoPane: Boolean? = null,
) {
    if (isClient) {
        CalendarScreenClient(
            onNavigateToTrainingDetail = onNavigateToTrainingDetail,
            onNavigateToCreateTraining = onNavigateToCreateTraining,
            onNavigateToMonthlyCalendar = onNavigateToMonthlyCalendar,
            onNavigateToNoteDetail = onNavigateToNoteDetail,
            useTwoPane = useTwoPane
        )
    } else {
        CalendarScreenTrainer(
            onNavigateToTrainingDetail = onNavigateToTrainingDetail,
            onNavigateToCreateTrainerTraining = onNavigateToCreateTrainerTraining,
            onNavigateToCreateTrainerNote = onNavigateToCreateTrainerNote,
            onNavigateToMonthlyCalendar = onNavigateToMonthlyCalendar,
            onNavigateToNoteDetail = onNavigateToNoteDetail,
            useTwoPane = useTwoPane
        )
    }
}

/**
 * Calendar screen for CLIENT role.
 *
 * V-05 · en ventanas de 840 dp o más la cabecera y la tira de semana viven en el
 * panel maestro, y el día seleccionado en el detalle. En ventana estrecha se
 * mantiene la columna única de siempre. La carga y el ViewModel son los mismos
 * en ambos casos.
 */
@Composable
private fun CalendarScreenClient(
    viewModel: CalendarViewModel = koinViewModel(),
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)?,
    onNavigateToCreateTraining: ((LocalDate) -> Unit)?,
    onNavigateToMonthlyCalendar: ((year: Int, month: Int) -> Unit)? = null,
    onNavigateToNoteDetail: ((String) -> Unit)? = null,
    useTwoPane: Boolean? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val onSelectDate: (LocalDate) -> Unit = { date ->
        viewModel.onEvent(CalendarEvent.SelectDate(date))
    }
    val onOpenMonth: () -> Unit = {
        onNavigateToMonthlyCalendar?.invoke(
            state.selectedDate.year,
            state.selectedDate.month.number
        )
    }
    // Se abre la creación con el día que está viendo el usuario.
    val onCreateTraining: () -> Unit = {
        onNavigateToCreateTraining?.invoke(state.selectedDate)
    }
    val onTrainingClick: (String) -> Unit = { trainingId ->
        viewModel.onEvent(CalendarEvent.NavigateToTrainingDetail(trainingId))
        onNavigateToTrainingDetail?.invoke(trainingId, false)
    }
    val onNoteClick: (String) -> Unit = { noteId ->
        onNavigateToNoteDetail?.invoke(noteId)
    }

    val master: @Composable () -> Unit = {
        ClientCalendarMaster(
            state = state,
            onSelectDate = onSelectDate,
            onOpenMonth = onOpenMonth
        )
    }

    TwoPaneLayout(
        useTwoPane = useTwoPane,
        master = master,
        detail = {
            Box(modifier = Modifier.fillMaxSize()) {
                DaySwipeContainer(
                    selectedDate = state.selectedDate,
                    onSelectDate = onSelectDate,
                    modifier = Modifier.fillMaxSize()
                ) {
                    ClientCalendarDayDetail(
                        state = state,
                        onTrainingClick = onTrainingClick,
                        onNoteClick = onNoteClick,
                        onCreateTraining = onCreateTraining,
                        // El maestro ya tiene su propia cabecera: el detalle no
                        // duplica el hueco de la tira de días.
                        includeWeekStripSkeleton = false
                    )
                }
                CreateTrainingFab(
                    onClick = onCreateTraining,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(Spacing.lg)
                )
            }
        },
        narrow = {
            Scaffold(
                contentWindowInsets = WindowInsets(0),
                floatingActionButton = {
                    CreateTrainingFab(onClick = onCreateTraining)
                }
            ) { paddingValues ->
                DaySwipeContainer(
                    selectedDate = state.selectedDate,
                    onSelectDate = onSelectDate,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        master()
                        ClientCalendarDayDetail(
                            state = state,
                            onTrainingClick = onTrainingClick,
                            onNoteClick = onNoteClick,
                            onCreateTraining = onCreateTraining,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }
        }
    )
}

/**
 * Cabecera, selector de mes y tira de la semana del calendario del cliente.
 */
@Composable
private fun ClientCalendarMaster(
    state: CalendarState,
    onSelectDate: (LocalDate) -> Unit,
    onOpenMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        // Header with title and month picker button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Calendario",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )

            // Month picker button — opens full monthly calendar screen
            FilledTonalButton(onClick = onOpenMonth, shape = ButtonShape) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = "Seleccionar mes",
                    modifier = Modifier.size(Sizes.iconMedium)
                )
                Spacer(modifier = Modifier.width(Spacing.xs))
                Text(
                    text = formatMonthYear(state.selectedDate),
                    style = MaterialTheme.typography.labelLarge.tabular()
                )
            }
        }

        // Mientras carga no se dibuja la tira real: el esqueleto ocupa su
        // sitio para que no haya dos tiras de días a la vez.
        if (!state.isLoading) {
            WeekStrip(
                selectedDate = state.selectedDate,
                onDateSelected = onSelectDate
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.sm))
        }
    }
}

/**
 * Detalle del día elegido para el cliente: entrenamientos y notas.
 * Cubre carga, error, vacío y contenido.
 */
@Composable
private fun ClientCalendarDayDetail(
    state: CalendarState,
    onTrainingClick: (String) -> Unit,
    onNoteClick: (String) -> Unit,
    onCreateTraining: () -> Unit,
    modifier: Modifier = Modifier,
    includeWeekStripSkeleton: Boolean = true
) {
    when {
        state.isLoading -> {
            CalendarLoadingSkeleton(
                modifier = modifier.fillMaxSize(),
                includeWeekStrip = includeWeekStripSkeleton
            )
        }

        state.error != null -> {
            Card(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(Spacing.lg),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Text(
                    text = state.error!!,
                    modifier = Modifier.padding(Spacing.lg),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        state.trainings.isEmpty() -> {
            EmptyDayContent(
                date = state.selectedDate,
                onCreateTraining = onCreateTraining,
                modifier = modifier.fillMaxSize()
            )
        }

        else -> {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                item {
                    Text(
                        text = formatDateLong(state.selectedDate),
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = Spacing.sm)
                    )
                }

                items(state.trainings) { training ->
                    if (training.isNote) {
                        NoteCard(
                            training = training,
                            onClick = { onNoteClick(training.id) }
                        )
                    } else {
                        TrainingCard(
                            training = training,
                            onClick = { onTrainingClick(training.id) }
                        )
                    }
                }

                // Bottom spacer for FAB
                item {
                    Spacer(modifier = Modifier.height(FabClearance))
                }
            }
        }
    }
}

/**
 * Estado vacío de un día sin entrenamientos. El botón de creación es opcional
 * porque en el calendario del entrenador la acción principal es otra.
 */
@Composable
private fun EmptyDayContent(
    date: LocalDate,
    onCreateTraining: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconExtraLarge),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            Text(
                text = "No hay entrenamientos",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatDateLong(date),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (onCreateTraining != null) {
                Spacer(modifier = Modifier.height(Spacing.sm))
                FilledTonalButton(onClick = onCreateTraining, shape = ButtonShape) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(Sizes.iconMedium)
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text("Crear entrenamiento")
                }
            }
        }
    }
}

/** FAB de creación de entrenamiento del calendario del cliente. */
@Composable
private fun CreateTrainingFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.primary,
        shape = ButtonShape
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = "Crear entrenamiento"
        )
    }
}

/**
 * Envoltorio que traduce un deslizamiento horizontal en el cambio de día
 * anterior/siguiente. Se usa tanto en la columna única como en el detalle del
 * maestro-detalle para conservar el gesto de siempre.
 */
@Composable
private fun DaySwipeContainer(
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var dragAccumulated by remember { mutableStateOf(0f) }
    // El bloque de puntero se crea una vez: se leen siempre los valores
    // actuales para no navegar con una fecha vieja.
    val currentDate by rememberUpdatedState(selectedDate)
    val currentOnSelectDate by rememberUpdatedState(onSelectDate)

    Box(
        modifier = modifier.pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    if (dragAccumulated < -80f) {
                        currentOnSelectDate(currentDate.plus(1, DateTimeUnit.DAY))
                    } else if (dragAccumulated > 80f) {
                        currentOnSelectDate(currentDate.minus(1, DateTimeUnit.DAY))
                    }
                    dragAccumulated = 0f
                },
                onDragCancel = { dragAccumulated = 0f },
                onHorizontalDrag = { _, dragAmount -> dragAccumulated += dragAmount }
            )
        }
    ) {
        content()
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
 * Calendar screen for TRAINER role.
 * Shows trainings for all trainer's clients, grouped by client.
 *
 * V-05 · en tablet la cabecera, la tira de semana y los filtros forman el panel
 * maestro, y la agenda del día se muestra en el detalle. En móvil se conserva la
 * columna única con el mismo ViewModel y las mismas acciones.
 */
@Composable
private fun CalendarScreenTrainer(
    viewModel: TrainerCalendarViewModel = koinViewModel(),
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)? = null,
    onNavigateToCreateTrainerTraining: ((LocalDate) -> Unit)? = null,
    onNavigateToCreateTrainerNote: ((LocalDate) -> Unit)? = null,
    onNavigateToMonthlyCalendar: ((year: Int, month: Int) -> Unit)? = null,
    onNavigateToNoteDetail: ((String) -> Unit)? = null,
    useTwoPane: Boolean? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val onSelectDate: (LocalDate) -> Unit = { date ->
        viewModel.onEvent(TrainerCalendarEvent.SelectDate(date))
    }
    val onOpenMonth: () -> Unit = {
        onNavigateToMonthlyCalendar?.invoke(
            state.selectedDate.year,
            state.selectedDate.month.number
        )
    }
    val onCreateTraining: () -> Unit = {
        onNavigateToCreateTrainerTraining?.invoke(state.selectedDate)
    }
    val onCreateNote: () -> Unit = {
        onNavigateToCreateTrainerNote?.invoke(state.selectedDate)
    }
    val onTrainingClick: (String) -> Unit = { trainingId ->
        viewModel.onEvent(TrainerCalendarEvent.NavigateToTrainingDetail(trainingId))
        onNavigateToTrainingDetail?.invoke(trainingId, false)
    }
    val onNoteClick: (String) -> Unit = { noteId ->
        onNavigateToNoteDetail?.invoke(noteId)
    }

    val master: @Composable () -> Unit = {
        TrainerCalendarMaster(
            state = state,
            onSelectDate = onSelectDate,
            onOpenMonth = onOpenMonth,
            onOpenFilters = { viewModel.onEvent(TrainerCalendarEvent.OpenFilterDialog) },
            onFilterByType = { viewModel.onEvent(TrainerCalendarEvent.FilterByType(it)) },
            onClearGroup = { viewModel.onEvent(TrainerCalendarEvent.FilterByGroup(null)) },
            onClearClient = { viewModel.onEvent(TrainerCalendarEvent.FilterByClient(null)) },
            onClearOpposition = { viewModel.onEvent(TrainerCalendarEvent.FilterByOpposition(null)) }
        )
    }

    TwoPaneLayout(
        useTwoPane = useTwoPane,
        master = master,
        detail = {
            Box(modifier = Modifier.fillMaxSize()) {
                DaySwipeContainer(
                    selectedDate = state.selectedDate,
                    onSelectDate = onSelectDate,
                    modifier = Modifier.fillMaxSize()
                ) {
                    TrainerCalendarDayDetail(
                        state = state,
                        onTrainingClick = onTrainingClick,
                        onNoteClick = onNoteClick
                    )
                }

                // FAB principal: añadir entrenamiento
                TrainerCreateTrainingFab(
                    onClick = onCreateTraining,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(Spacing.lg)
                )
                // FAB secundario: nota del entrenador
                TrainerCreateNoteFab(
                    onClick = onCreateNote,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(Spacing.lg)
                )
            }
        },
        narrow = {
            Scaffold(
                contentWindowInsets = WindowInsets(0),
                floatingActionButton = {
                    TrainerCreateTrainingFab(onClick = onCreateTraining)
                },
                floatingActionButtonPosition = FabPosition.End
            ) { paddingValues ->
                Box(modifier = Modifier.fillMaxSize()) {
                    DaySwipeContainer(
                        selectedDate = state.selectedDate,
                        onSelectDate = onSelectDate,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            master()
                            TrainerCalendarDayDetail(
                                state = state,
                                onTrainingClick = onTrainingClick,
                                onNoteClick = onNoteClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }
                    }

                    // FAB secundario: nota del entrenador (esquina inferior izquierda)
                    TrainerCreateNoteFab(
                        onClick = onCreateNote,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(
                                start = Spacing.lg,
                                bottom = paddingValues.calculateBottomPadding() + Spacing.lg
                            )
                    )
                }
            }
        }
    )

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
 * Cabecera, filtros, selector de mes y tira de la semana del calendario del
 * entrenador. Es el panel maestro en tablet.
 */
@Composable
private fun TrainerCalendarMaster(
    state: TrainerCalendarState,
    onSelectDate: (LocalDate) -> Unit,
    onOpenMonth: () -> Unit,
    onOpenFilters: () -> Unit,
    onFilterByType: (TrainingFilterType) -> Unit,
    onClearGroup: () -> Unit,
    onClearClient: () -> Unit,
    onClearOpposition: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            // El maestro no comparte scroll con la agenda, pero puede quedarse
            // corto con fuente grande: se permite desplazarlo por separado.
            .verticalScroll(rememberScrollState())
    ) {
        // Header with title and action buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Calendario",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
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
                    IconButton(onClick = onOpenFilters) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = "Filtros"
                        )
                    }
                }

                // Month picker button — opens full monthly calendar screen
                FilledTonalButton(onClick = onOpenMonth, shape = ButtonShape) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "Ver mes completo",
                        modifier = Modifier.size(Sizes.iconMedium)
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text(
                        text = formatMonthYear(state.selectedDate),
                        style = MaterialTheme.typography.labelLarge.tabular()
                    )
                }
            }
        }

        // Week strip
        WeekStrip(
            selectedDate = state.selectedDate,
            onDateSelected = onSelectDate
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.sm))

        // Segmented button para filtrar por tipo
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg, vertical = Spacing.sm)
        ) {
            // Opción: Todos
            SegmentedButton(
                selected = state.trainingFilterType == TrainingFilterType.ALL,
                onClick = { onFilterByType(TrainingFilterType.ALL) },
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
                onClick = { onFilterByType(TrainingFilterType.INDIVIDUAL) },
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
                onClick = { onFilterByType(TrainingFilterType.GROUP) },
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
                    .padding(horizontal = Spacing.lg, vertical = Spacing.sm)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                // Solo mostrar chip de grupo si tipo != INDIVIDUAL
                if (state.trainingFilterType != TrainingFilterType.INDIVIDUAL) {
                    state.selectedGroup?.let { group ->
                        FilterChip(
                            selected = true,
                            onClick = onClearGroup,
                            label = { Text("Grupo: ${group.name}") }
                        )
                    }
                }

                // Solo mostrar chip de cliente si tipo != GROUP
                if (state.trainingFilterType != TrainingFilterType.GROUP) {
                    state.selectedClient?.let { client ->
                        FilterChip(
                            selected = true,
                            onClick = onClearClient,
                            label = { Text("Cliente: ${client.name}") }
                        )
                    }
                }

                // Opposition filter applies to all types
                state.selectedOpposition?.let { opposition ->
                    FilterChip(
                        selected = true,
                        onClick = onClearOpposition,
                        label = { Text("Oposición: ${opposition.name}") }
                    )
                }
            }
        }
    }
}

/**
 * Agenda del día del entrenador: notas y entrenamientos agrupados por cliente.
 */
@Composable
private fun TrainerCalendarDayDetail(
    state: TrainerCalendarState,
    onTrainingClick: (String) -> Unit,
    onNoteClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    when {
        state.isLoading -> {
            // La tira de la semana y los filtros ya están en el maestro:
            // el esqueleto cubre solo la agenda.
            CalendarLoadingSkeleton(
                modifier = modifier.fillMaxSize(),
                includeWeekStrip = false
            )
        }

        state.error != null -> {
            Card(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(Spacing.lg),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Text(
                    text = state.error!!,
                    modifier = Modifier.padding(Spacing.lg),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        state.filteredTrainings.isEmpty() -> {
            EmptyDayContent(
                date = state.selectedDate,
                onCreateTraining = null,
                modifier = modifier.fillMaxSize()
            )
        }

        else -> {
            // Trainings list grouped by client
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                item {
                    Text(
                        text = formatDateLong(state.selectedDate),
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = Spacing.sm)
                    )
                }

                // All notes (trainer's own + client notes) — always at top
                state.allNotes.forEach { note ->
                    item(key = "note_${note.id}") {
                        NoteCard(
                            training = note,
                            onClick = { onNoteClick(note.id) }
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
                                onClick = { onTrainingClick(training.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** FAB principal del calendario del entrenador: añadir entrenamiento. */
@Composable
private fun TrainerCreateTrainingFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.primary,
        shape = ButtonShape
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = "Añadir entrenamiento"
        )
    }
}

/** FAB secundario del calendario del entrenador: añadir nota. */
@Composable
private fun TrainerCreateNoteFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier,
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

/**
 * Esqueleto de la agenda. La tira de la semana es opcional porque en el
 * calendario del entrenador la tira real sigue visible junto a los filtros.
 */
@Composable
private fun CalendarLoadingSkeleton(
    modifier: Modifier = Modifier,
    includeWeekStrip: Boolean = true
) {
    Column(
        modifier = modifier.semantics { contentDescription = "Cargando" },
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        if (includeWeekStrip) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                repeat(DaySkeletonCount) {
                    SkeletonBox(
                        modifier = Modifier
                            .weight(1f)
                            .height(DaySkeletonHeight),
                        shape = MaterialTheme.shapes.medium
                    )
                }
            }

            HorizontalDivider()
        }

        Column(
            modifier = Modifier.padding(horizontal = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            SkeletonText(widthFraction = 0.4f, height = DateSkeletonHeight)
            repeat(AgendaSkeletonCards) {
                SkeletonCard(lines = 2)
            }
        }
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
                verticalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                // Info sobre filtro de tipo activo
                if (state.trainingFilterType != TrainingFilterType.ALL) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(Spacing.md),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                modifier = Modifier.size(Sizes.iconMedium),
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
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true),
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
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true),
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
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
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
