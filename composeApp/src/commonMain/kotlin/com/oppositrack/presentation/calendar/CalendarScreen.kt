package com.oppositrack.presentation.calendar

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.presentation.components.TrainingCard
import com.oppositrack.presentation.components.WeekStrip
import com.oppositrack.presentation.theme.ButtonShape
import kotlinx.datetime.*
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
 * @param onNavigateToCreateTraining Optional callback to navigate to create training
 */
@Composable
fun CalendarScreen(
    isClient: Boolean,
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)? = null,
    onNavigateToCreateTraining: (() -> Unit)? = null
) {
    if (isClient) {
        CalendarScreenClient(
            onNavigateToTrainingDetail = onNavigateToTrainingDetail,
            onNavigateToCreateTraining = onNavigateToCreateTraining
        )
    } else {
        CalendarScreenTrainer()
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
 * TODO: Implement grouped view by client
 */
@Composable
private fun CalendarScreenTrainer() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Calendario Entrenador\n\n(Próximamente: Vista agrupada por cliente)",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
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
