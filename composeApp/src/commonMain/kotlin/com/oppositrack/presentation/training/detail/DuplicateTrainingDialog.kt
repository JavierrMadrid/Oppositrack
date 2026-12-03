package com.oppositrack.presentation.training.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oppositrack.presentation.theme.Spacing
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * F-14 · Material 3 date picker used to pick the date of the duplicated training.
 *
 * The DatePicker works with UTC midnight millis, so the conversion uses
 * [TimeZone.UTC] both ways to avoid shifting one day in negative offsets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicateTrainingDatePickerDialog(
    initialDate: LocalDate,
    isDuplicating: Boolean,
    error: String?,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDate
            .atStartOfDayIn(TimeZone.UTC)
            .toEpochMilliseconds()
    )

    DatePickerDialog(
        onDismissRequest = { if (!isDuplicating) onDismiss() },
        confirmButton = {
            TextButton(
                onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        onConfirm(
                            Instant.fromEpochMilliseconds(millis)
                                .toLocalDateTime(TimeZone.UTC)
                                .date
                        )
                    }
                },
                enabled = datePickerState.selectedDateMillis != null && !isDuplicating
            ) {
                if (isDuplicating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Duplicar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDuplicating) {
                Text("Cancelar")
            }
        }
    ) {
        DatePicker(
            state = datePickerState,
            title = {
                Column(
                    modifier = Modifier.padding(
                        start = Spacing.xxl,
                        top = Spacing.lg,
                        end = Spacing.xxl
                    )
                ) {
                    Text(
                        text = "Duplicar entrenamiento",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Elige la fecha del nuevo entrenamiento. Se mantendrán la hora, los ejercicios y el título.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (error != null) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = Spacing.sm)
                        )
                    }
                }
            }
        )
    }
}
