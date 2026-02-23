package com.oppositrack.presentation.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.presentation.components.TrainingCard
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val DOT_COLOR_TEST = Color(0xFFE53935)        // Red — TEST_SIMULATION
private val DOT_COLOR_FREE = Color(0xFF43A047)         // Green — FREE
private val DOT_COLOR_ASSIGNED = Color(0xFF1E88E5)     // Blue — TRAINER_ASSIGNED
private val DOT_COLOR_NOTE_DEFAULT = Color(0xFFFF9800) // Orange — NOTE fallback

private val DAY_HEADERS = listOf("L", "M", "X", "J", "V", "S", "D")

/**
 * Full-screen monthly calendar.
 *
 * Shows a month grid with:
 * - Colored dots under days that have trainings
 * - Note color dots for NOTE-type trainings
 * - Tapping a day reveals the training list for that day
 * - Prev / Next month navigation
 * - Legend at the bottom
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyCalendarScreen(
    year: Int,
    month: Int,
    onNavigateBack: () -> Unit,
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)? = null
) {
    val viewModel = koinViewModel<MonthlyCalendarViewModel> { parametersOf(year, month) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Calendario") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Month/year header with navigation
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.onEvent(MonthlyCalendarEvent.PrevMonth) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mes anterior")
                    }
                    Text(
                        text = "${state.monthName} ${state.year}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { viewModel.onEvent(MonthlyCalendarEvent.NextMonth) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Mes siguiente")
                    }
                }
            }

            // Calendar grid
            item {
                if (state.isLoading) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(240.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    CalendarGrid(
                        state = state,
                        onDayClick = { day -> viewModel.onEvent(MonthlyCalendarEvent.SelectDay(day)) }
                    )
                }
            }

            // Selected day trainings
            if (state.selectedDay != null) {
                item {
                    Text(
                        text = "${state.selectedDay} de ${state.monthName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (state.trainingsForSelectedDay.isEmpty()) {
                    item {
                        Text(
                            text = "Sin entrenamientos este día",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(state.trainingsForSelectedDay) { training ->
                        TrainingCard(
                            training = training,
                            onClick = { onNavigateToTrainingDetail?.invoke(training.id, false) }
                        )
                    }
                }
            }

            // Legend
            item {
                CalendarLegend()
            }
        }
    }
}

@Composable
private fun CalendarGrid(
    state: MonthlyCalendarState,
    onDayClick: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Day headers row
        Row(modifier = Modifier.fillMaxWidth()) {
            DAY_HEADERS.forEach { header ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = header,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Calendar rows
        val offset = state.firstDayWeekOffset
        val totalCells = offset + state.daysInMonth
        val rows = (totalCells + 6) / 7  // ceil division

        for (row in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val cellIndex = row * 7 + col
                    val day = cellIndex - offset + 1
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (day in 1..state.daysInMonth) {
                            DayCell(
                                day = day,
                                trainings = state.trainingsByDay[day] ?: emptyList(),
                                isSelected = state.selectedDay == day,
                                onClick = { onDayClick(day) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: Int,
    trainings: List<Training>,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .padding(2.dp)
            .clip(MaterialTheme.shapes.small)
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = day.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        // Dots row (max 3)
        if (trainings.isNotEmpty()) {
            val dotColors = trainings
                .map { it.dotColor() }
                .distinct()
                .take(3)

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                dotColors.forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(color)
                    )
                }
            }
        } else {
            // Placeholder to keep row height consistent
            Spacer(modifier = Modifier.height(5.dp))
        }
    }
}

@Composable
private fun CalendarLegend() {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Leyenda",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LegendItem(color = DOT_COLOR_TEST, label = "Simulación de prueba")
            LegendItem(color = DOT_COLOR_FREE, label = "Entrenamiento libre")
            LegendItem(color = DOT_COLOR_ASSIGNED, label = "Asignado por entrenador")
            LegendItem(color = DOT_COLOR_NOTE_DEFAULT, label = "Nota (color personalizado)")
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Returns the display dot color for a training based on its type and optional color field. */
private fun Training.dotColor(): Color = when (trainingType) {
    TrainingType.TEST_SIMULATION -> DOT_COLOR_TEST
    TrainingType.FREE -> DOT_COLOR_FREE
    TrainingType.TRAINER_ASSIGNED -> DOT_COLOR_ASSIGNED
    TrainingType.NOTE -> color?.parseHexColor() ?: DOT_COLOR_NOTE_DEFAULT
}

/** Parses a hex color string (e.g. "#E53935") to a Compose Color. */
private fun String.parseHexColor(): Color? = try {
    val clean = removePrefix("#")
    if (clean.length == 6) {
        val r = clean.substring(0, 2).toInt(16)
        val g = clean.substring(2, 4).toInt(16)
        val b = clean.substring(4, 6).toInt(16)
        Color(r / 255f, g / 255f, b / 255f)
    } else null
} catch (_: Exception) {
    null
}
