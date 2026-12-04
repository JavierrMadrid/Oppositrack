package com.oppositrack.presentation.note

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.number
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Preset colors for notes — all work well with white text. */
private val NOTE_COLORS = listOf(
    "#E53935",  // Red
    "#FF9800",  // Orange
    "#00897B",  // Teal
    "#43A047",  // Green
    "#1E88E5",  // Blue
    "#8E24AA",  // Purple
    "#546E7A",  // Blue-grey
    "#795548"   // Brown
)

private val DAY_OF_WEEK_NAMES = mapOf(
    DayOfWeek.MONDAY to "lun",
    DayOfWeek.TUESDAY to "mar",
    DayOfWeek.WEDNESDAY to "mié",
    DayOfWeek.THURSDAY to "jue",
    DayOfWeek.FRIDAY to "vie",
    DayOfWeek.SATURDAY to "sáb",
    DayOfWeek.SUNDAY to "dom"
)

private val MONTH_NAMES = mapOf(
    1 to "enero", 2 to "febrero", 3 to "marzo", 4 to "abril",
    5 to "mayo", 6 to "junio", 7 to "julio", 8 to "agosto",
    9 to "septiembre", 10 to "octubre", 11 to "noviembre", 12 to "diciembre"
)

/**
 * Screen to create a NOTE-type training entry.
 *
 * Allows the user to:
 * - Pick the date for the note (defaults to the date from navigation argument)
 * - Type a short note text
 * - Pick one of 8 preset colors
 * - Save the note (creates a NOTE Training on the given date)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateNoteScreen(
    selectedDate: String?,
    onNavigateBack: () -> Unit,
    onNoteSaved: () -> Unit
) {
    val viewModel = koinViewModel<CreateNoteViewModel> { parametersOf(selectedDate) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    var showDatePicker by remember { mutableStateOf(false) }

    // Navigate back once note is saved
    LaunchedEffect(state.noteSaved) {
        if (state.noteSaved) onNoteSaved()
    }

    if (showDatePicker) {
        NoteDatePickerDialog(
            currentInstant = state.scheduledDate,
            onDateSelected = { newInstant ->
                viewModel.onEvent(CreateNoteEvent.SetDate(newInstant))
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nueva Nota") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Date selector
            val localDate = state.scheduledDate.toLocalDateTime(TimeZone.currentSystemDefault()).date
            val dayName = DAY_OF_WEEK_NAMES[localDate.dayOfWeek] ?: ""
            val monthName = MONTH_NAMES[localDate.month.number] ?: ""
            val dateLabel = "$dayName, ${localDate.day} de $monthName de ${localDate.year}"

            OutlinedCard(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Fecha de la nota",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Note text field — rectangular (4dp corners)
            OutlinedTextField(
                value = state.text,
                onValueChange = { viewModel.onEvent(CreateNoteEvent.SetText(it)) },
                label = { Text("Texto de la nota") },
                placeholder = { Text("Escribe tu nota aquí...") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                maxLines = 6,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp)
            )

            // Color picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Color de la nota",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    NOTE_COLORS.forEachIndexed { index, hex ->
                        ColorCircle(
                            hex = hex,
                            index = index,
                            count = NOTE_COLORS.size,
                            isSelected = state.selectedColor == hex,
                            onClick = { viewModel.onEvent(CreateNoteEvent.SelectColor(hex)) }
                        )
                    }
                }
            }

            // Error message
            if (state.error != null) {
                Text(
                    text = state.error!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Save button
            Button(
                onClick = { viewModel.onEvent(CreateNoteEvent.Save) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading && state.text.isNotBlank(),
                shape = ButtonShape
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Guardar nota")
                }
            }
        }

        // Full-screen overlay while saving
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        } // end outer Box
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteDatePickerDialog(
    currentInstant: Instant,
    onDateSelected: (Instant) -> Unit,
    onDismiss: () -> Unit
) {
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = currentInstant.toEpochMilliseconds()
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                datePickerState.selectedDateMillis?.let { millis ->
                    val pickedInstant = Instant.fromEpochMilliseconds(millis)
                    val pickedDate = pickedInstant.toLocalDateTime(TimeZone.currentSystemDefault()).date
                    // Use noon to avoid timezone edge cases
                    val resultInstant = pickedDate.atTime(12, 0).toInstant(TimeZone.currentSystemDefault())
                    onDateSelected(resultInstant)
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

@Composable
private fun ColorCircle(
    hex: String,
    index: Int,
    count: Int,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val color = hex.parseHexColor() ?: Color.Gray

    // V-06 · 48 dp de objetivo táctil; el círculo visual se mantiene en 36 dp.
    Box(
        modifier = Modifier
            .size(Sizes.touchTarget)
            .clip(CircleShape)
            .selectable(
                selected = isSelected,
                role = Role.RadioButton,
                onClick = onClick
            )
            .semantics {
                contentDescription = "Color ${index + 1} de $count"
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                    width = if (isSelected) 3.dp else 0.dp,
                    color = MaterialTheme.colorScheme.onSurface,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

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
