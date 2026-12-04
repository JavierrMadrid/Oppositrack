package com.oppositrack.presentation.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.Training
import com.oppositrack.presentation.theme.TrainingTypeAssigned
import com.oppositrack.presentation.theme.TrainingTypeFree
import com.oppositrack.presentation.theme.TrainingTypeNote
import com.oppositrack.presentation.theme.TrainingTypeTest
import com.oppositrack.domain.model.TrainingType
import kotlinx.datetime.LocalDate
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val DAY_HEADERS = listOf("L", "M", "X", "J", "V", "S", "D")

/**
 * Full-screen monthly calendar.
 *
 * - Calendar grid fills most of the screen.
 * - Colored dots for non-NOTE trainings.
 * - Note text shown as a small colored chip directly in the day cell.
 * - Tapping a day calls [onDaySelected] and navigates back to the week calendar for that day.
 * - Legend available via info icon button in the top bar (modal dialog).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyCalendarScreen(
    year: Int,
    month: Int,
    onNavigateBack: () -> Unit,
    onDaySelected: ((LocalDate) -> Unit)? = null,
    viewModel: com.oppositrack.core.presentation.BaseViewModel<MonthlyCalendarState, MonthlyCalendarEvent>? = null
) {
    val defaultViewModel = if (viewModel == null) {
        koinViewModel<MonthlyCalendarViewModel> { parametersOf(year, month) }
    } else null
    val activeViewModel = viewModel ?: defaultViewModel!!
    val state by activeViewModel.state.collectAsStateWithLifecycle()

    var showLegendDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "${state.monthName} ${state.year}",
                        modifier = Modifier.semantics { heading() }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = { showLegendDialog = true }) {
                        Icon(Icons.Default.Info, contentDescription = "Leyenda")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Month / year navigation row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { activeViewModel.onEvent(MonthlyCalendarEvent.PrevMonth) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mes anterior")
                }
                Text(
                    text = "${state.monthName} ${state.year}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { activeViewModel.onEvent(MonthlyCalendarEvent.NextMonth) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Mes siguiente")
                }
            }

            // Calendar grid — takes all remaining space
            if (state.isLoading) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (state.error != null) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.error!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                CalendarGrid(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    state = state,
                    onDayClick = { day ->
                        onDaySelected?.invoke(LocalDate(state.year, state.month, day))
                    }
                )
            }
        }
    }

    // Legend dialog
    if (showLegendDialog) {
        AlertDialog(
            onDismissRequest = { showLegendDialog = false },
            title = { Text("Leyenda") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendItem(color = TrainingTypeTest, label = "Simulación de prueba")
                    LegendItem(color = TrainingTypeFree, label = "Entrenamiento libre")
                    LegendItem(color = TrainingTypeAssigned, label = "Asignado por entrenador")
                }
            },
            confirmButton = {
                TextButton(onClick = { showLegendDialog = false }) {
                    Text("Cerrar")
                }
            }
        )
    }
}

@Composable
private fun CalendarGrid(
    modifier: Modifier = Modifier,
    state: MonthlyCalendarState,
    onDayClick: (Int) -> Unit
) {
    val offset = state.firstDayWeekOffset
    val totalCells = offset + state.daysInMonth
    val rows = (totalCells + 6) / 7  // ceil division

    Column(modifier = modifier) {
        // Day-of-week header row
        Row(modifier = Modifier.fillMaxWidth()) {
            DAY_HEADERS.forEach { header ->
                Box(
                    modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = header,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Calendar rows — each has equal weight so they fill available height
        for (row in 0 until rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                for (col in 0 until 7) {
                    val cellIndex = row * 7 + col
                    val day = cellIndex - offset + 1
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        if (day in 1..state.daysInMonth) {
                            DayCell(
                                day = day,
                                monthName = state.monthName,
                                trainings = state.trainingsByDay[day] ?: emptyList(),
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
    monthName: String,
    trainings: List<Training>,
    onClick: () -> Unit
) {
    val notes = trainings.filter { it.isNote }
    val nonNotes = trainings.filter { !it.isNote }
    val dotColors = nonNotes.map { it.trainingDotColor() }.distinct().take(3)

    // Etiqueta accesible: sin esto TalkBack solo lee "5" sin contexto.
    val dayDescription = when (trainings.size) {
        0 -> "$day de $monthName"
        1 -> "$day de $monthName, 1 entrenamiento"
        else -> "$day de $monthName, ${trainings.size} entrenamientos"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(1.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .semantics { contentDescription = dayDescription }
            .padding(horizontal = 2.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        // Day number
        Text(
            text = day.toString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        // Dots for non-NOTE trainings
        if (dotColors.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                dotColors.forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(color)
                    )
                }
            }
        }

        // Note text chips (up to 3)
        notes.take(3).forEach { note ->
            val noteColor = note.color?.parseHexColor() ?: TrainingTypeNote
            val noteContentColor = if (noteColor.luminance() > 0.5f) Color.Black else Color.White
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(noteColor),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 8.sp,
                    color = noteContentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** Returns the dot color for a non-NOTE training based on its type. */
private fun Training.trainingDotColor(): Color = when (trainingType) {
    TrainingType.TEST_SIMULATION -> TrainingTypeTest
    TrainingType.FREE -> TrainingTypeFree
    TrainingType.TRAINER_ASSIGNED -> TrainingTypeAssigned
    TrainingType.NOTE -> TrainingTypeNote
}

/** Parses a hex color string (e.g. "#E53935") to a Compose Color. */
private fun String.parseHexColor(): Color? = try {
    val clean = removePrefix("#")
    if (clean.length == 6) {
        val r = clean.take(2).toInt(16)
        val g = clean.substring(2, 4).toInt(16)
        val b = clean.substring(4, 6).toInt(16)
        Color(r / 255f, g / 255f, b / 255f)
    } else null
} catch (_: Exception) {
    null
}
