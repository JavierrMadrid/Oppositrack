package com.oppositrack.presentation.trainings

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.components.TrainerSeal
import com.oppositrack.presentation.components.trainerSealText
import com.oppositrack.presentation.theme.ButtonShape
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import androidx.compose.material.icons.Icons
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight

/**
 * TrainingsList Screen - Shows all trainings for a client
 * Features:
 * - Tab filters by status (Scheduled, Completed, Missed)
 * - List of training cards
 * - FAB to create new training
 * - Pull to refresh
 */
@Composable
fun TrainingsListScreen(
    onNavigateBack: () -> Unit,
    onNavigateToTrainingDetail: (String, Boolean) -> Unit,
    onNavigateToCreateTraining: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TrainingsListViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Show error snackbar
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.error) {
        state.error?.let { error ->
            snackbarHostState.showSnackbar(
                message = error,
                duration = SnackbarDuration.Short
            )
            viewModel.onEvent(TrainingsListEvent.ClearError)
        }
    }

    Scaffold(
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .height(64.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                    Text(
                        text = "Entrenamientos",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNavigateToCreateTraining,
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
        var dragAccumulated by remember { mutableStateOf(0f) }
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragAccumulated < -80f) {
                                viewModel.onEvent(TrainingsListEvent.NextDay)
                            } else if (dragAccumulated > 80f) {
                                viewModel.onEvent(TrainingsListEvent.PreviousDay)
                            }
                            dragAccumulated = 0f
                        },
                        onDragCancel = { dragAccumulated = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccumulated += dragAmount
                        }
                    )
                }
        ) {
            // Date navigation header
            DateNavigationHeader(
                selectedDate = state.selectedDate,
                onPreviousDay = { viewModel.onEvent(TrainingsListEvent.PreviousDay) },
                onNextDay = { viewModel.onEvent(TrainingsListEvent.NextDay) }
            )

            // Status filter tabs
            StatusFilterTabs(
                selectedStatus = state.selectedFilter,
                onStatusSelected = { status ->
                    viewModel.onEvent(TrainingsListEvent.FilterByStatus(status))
                },
                scheduledCount = state.allTrainings.count { it.status == TrainingStatus.SCHEDULED },
                completedCount = state.allTrainings.count { it.status == TrainingStatus.COMPLETED },
                missedCount = state.allTrainings.count { it.status == TrainingStatus.MISSED }
            )

            // Trainings list
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                when {
                    state.isLoading && state.allTrainings.isEmpty() -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    state.filteredTrainings.isEmpty() -> {
                        EmptyStateContent(
                            status = state.selectedFilter,
                            onCreateTraining = onNavigateToCreateTraining
                        )
                    }
                    else -> {
                        TrainingsListContent(
                            trainings = state.filteredTrainings,
                            onTrainingClick = { trainingId ->
                                onNavigateToTrainingDetail(trainingId, false)
                            },
                            onCompleteTraining = { trainingId ->
                                viewModel.onEvent(TrainingsListEvent.CompleteTraining(trainingId))
                            },
                            selectedStatus = state.selectedFilter
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DateNavigationHeader(
    selectedDate: LocalDate,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit
) {
    val dayName = when (selectedDate.dayOfWeek) {
        kotlinx.datetime.DayOfWeek.MONDAY -> "Lunes"
        kotlinx.datetime.DayOfWeek.TUESDAY -> "Martes"
        kotlinx.datetime.DayOfWeek.WEDNESDAY -> "Miércoles"
        kotlinx.datetime.DayOfWeek.THURSDAY -> "Jueves"
        kotlinx.datetime.DayOfWeek.FRIDAY -> "Viernes"
        kotlinx.datetime.DayOfWeek.SATURDAY -> "Sábado"
        kotlinx.datetime.DayOfWeek.SUNDAY -> "Domingo"
    }
    val monthName = when (selectedDate.month) {
        kotlinx.datetime.Month.JANUARY -> "enero"
        kotlinx.datetime.Month.FEBRUARY -> "febrero"
        kotlinx.datetime.Month.MARCH -> "marzo"
        kotlinx.datetime.Month.APRIL -> "abril"
        kotlinx.datetime.Month.MAY -> "mayo"
        kotlinx.datetime.Month.JUNE -> "junio"
        kotlinx.datetime.Month.JULY -> "julio"
        kotlinx.datetime.Month.AUGUST -> "agosto"
        kotlinx.datetime.Month.SEPTEMBER -> "septiembre"
        kotlinx.datetime.Month.OCTOBER -> "octubre"
        kotlinx.datetime.Month.NOVEMBER -> "noviembre"
        kotlinx.datetime.Month.DECEMBER -> "diciembre"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPreviousDay) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Día anterior"
            )
        }
        Text(
            text = "$dayName, ${selectedDate.day} de $monthName",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        IconButton(onClick = onNextDay) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Día siguiente"
            )
        }
    }
}

@Composable
private fun StatusFilterTabs(
    selectedStatus: TrainingStatus,
    onStatusSelected: (TrainingStatus) -> Unit,
    scheduledCount: Int,
    completedCount: Int,
    missedCount: Int
) {
    PrimaryTabRow(
        selectedTabIndex = when (selectedStatus) {
            TrainingStatus.SCHEDULED -> 0
            TrainingStatus.COMPLETED -> 1
            TrainingStatus.MISSED, TrainingStatus.CANCELLED -> 2
            else -> 0
        },
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.primary
    ) {
        Tab(
            selected = selectedStatus == TrainingStatus.SCHEDULED,
            onClick = { onStatusSelected(TrainingStatus.SCHEDULED) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Próximos")
                    if (scheduledCount > 0) {
                        Badge {
                            Text(scheduledCount.toString())
                        }
                    }
                }
            }
        )
        Tab(
            selected = selectedStatus == TrainingStatus.COMPLETED,
            onClick = { onStatusSelected(TrainingStatus.COMPLETED) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Completados")
                    if (completedCount > 0) {
                        Badge {
                            Text(completedCount.toString())
                        }
                    }
                }
            }
        )
        Tab(
            selected = selectedStatus == TrainingStatus.MISSED || selectedStatus == TrainingStatus.CANCELLED,
            onClick = { onStatusSelected(TrainingStatus.MISSED) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Perdidos")
                    if (missedCount > 0) {
                        Badge {
                            Text(missedCount.toString())
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun TrainingsListContent(
    trainings: List<Training>,
    onTrainingClick: (String) -> Unit,
    onCompleteTraining: (String) -> Unit,
    selectedStatus: TrainingStatus
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(
            items = trainings,
            key = { it.id }
        ) { training ->
            TrainingCard(
                training = training,
                onClick = { onTrainingClick(training.id) },
                onComplete = if (selectedStatus == TrainingStatus.SCHEDULED) {
                    { onCompleteTraining(training.id) }
                } else null
            )
        }

        // Bottom spacer for FAB
        item {
            Spacer(modifier = Modifier.height(80.dp))
        }
    }
}

@Composable
private fun TrainingCard(
    training: Training,
    onClick: () -> Unit,
    onComplete: (() -> Unit)?
) {
    ModernCard(
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header with title and status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = training.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                StatusChip(status = training.status)
            }

            // P-02 · sello del entrenador (esta lista es la vista del cliente)
            trainerSealText(training, isTrainerView = false)?.let { sealText ->
                TrainerSeal(text = sealText)
            }

            // Date and time
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatTrainingDate(training),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Exercise count
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.FitnessCenter,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${training.exerciseCount} ejercicios",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Description if available
            training.description?.let { description ->
                if (description.isNotBlank()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Complete button for scheduled trainings
            if (onComplete != null) {
                OutlinedButton(
                    onClick = onComplete,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Marcar como completado")
                }
            }
        }
    }
}

@Composable
private fun StatusChip(status: TrainingStatus) {
    val (text, containerColor) = when (status) {
        TrainingStatus.SCHEDULED -> "Programado" to MaterialTheme.colorScheme.primaryContainer
        TrainingStatus.IN_PROGRESS -> "En progreso" to MaterialTheme.colorScheme.tertiaryContainer
        TrainingStatus.COMPLETED -> "Completado" to MaterialTheme.colorScheme.secondaryContainer
        TrainingStatus.MISSED -> "Perdido" to MaterialTheme.colorScheme.errorContainer
        TrainingStatus.CANCELLED -> "Cancelado" to MaterialTheme.colorScheme.surfaceVariant
    }

    val textColor = when (status) {
        TrainingStatus.SCHEDULED -> MaterialTheme.colorScheme.onPrimaryContainer
        TrainingStatus.IN_PROGRESS -> MaterialTheme.colorScheme.onTertiaryContainer
        TrainingStatus.COMPLETED -> MaterialTheme.colorScheme.onSecondaryContainer
        TrainingStatus.MISSED -> MaterialTheme.colorScheme.onErrorContainer
        TrainingStatus.CANCELLED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = MaterialTheme.shapes.small,
        color = containerColor
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = textColor
        )
    }
}

@Composable
private fun EmptyStateContent(
    status: TrainingStatus,
    onCreateTraining: () -> Unit
) {
    val message = when (status) {
        TrainingStatus.SCHEDULED -> "No tienes entrenamientos programados"
        TrainingStatus.COMPLETED -> "Aún no has completado ningún entrenamiento"
        TrainingStatus.MISSED, TrainingStatus.CANCELLED -> "No tienes entrenamientos perdidos"
        else -> "No hay entrenamientos"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.FitnessCenter,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = message,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )

        if (status == TrainingStatus.SCHEDULED) {
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Crea tu primer entrenamiento usando el botón +",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            FilledTonalButton(onClick = onCreateTraining) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Crear entrenamiento")
            }
        }
    }
}

private fun formatTrainingDate(training: Training): String {
    val localDateTime = training.scheduledDate.toLocalDateTime(TimeZone.currentSystemDefault())
    val date = localDateTime.date
    val time = localDateTime.time

    val dayOfWeek = when (date.dayOfWeek) {
        kotlinx.datetime.DayOfWeek.MONDAY -> "Lun"
        kotlinx.datetime.DayOfWeek.TUESDAY -> "Mar"
        kotlinx.datetime.DayOfWeek.WEDNESDAY -> "Mié"
        kotlinx.datetime.DayOfWeek.THURSDAY -> "Jue"
        kotlinx.datetime.DayOfWeek.FRIDAY -> "Vie"
        kotlinx.datetime.DayOfWeek.SATURDAY -> "Sáb"
        kotlinx.datetime.DayOfWeek.SUNDAY -> "Dom"
    }

    val month = when (date.month) {
        kotlinx.datetime.Month.JANUARY -> "Ene"
        kotlinx.datetime.Month.FEBRUARY -> "Feb"
        kotlinx.datetime.Month.MARCH -> "Mar"
        kotlinx.datetime.Month.APRIL -> "Abr"
        kotlinx.datetime.Month.MAY -> "May"
        kotlinx.datetime.Month.JUNE -> "Jun"
        kotlinx.datetime.Month.JULY -> "Jul"
        kotlinx.datetime.Month.AUGUST -> "Ago"
        kotlinx.datetime.Month.SEPTEMBER -> "Sep"
        kotlinx.datetime.Month.OCTOBER -> "Oct"
        kotlinx.datetime.Month.NOVEMBER -> "Nov"
        kotlinx.datetime.Month.DECEMBER -> "Dic"
    }

    val hourFormatted = time.hour.toString().padStart(2, '0')
    val minuteFormatted = time.minute.toString().padStart(2, '0')

    return "$dayOfWeek, ${date.day} $month ${date.year} • $hourFormatted:$minuteFormatted"
}
