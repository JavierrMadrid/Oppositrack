package com.oppositrack.presentation.template.assign

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.oppositrack.presentation.theme.OpposiTrackTheme
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber

/**
 * P-12 · previews de la repetición semanal y del resumen de asignación.
 *
 * Solo Android: ui-tooling-preview vive en androidMain. Permiten revisar
 * claro/oscuro, la validación inline y el resumen antes de arrancar la app.
 */
private val previewDays = setOf(
    DayOfWeek.MONDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.FRIDAY
)

private fun previewDates(): List<LocalDate> = buildList {
    for (week in 0 until 4) {
        previewDays.forEach { day ->
            val offset = (day.isoDayNumber - 1).toLong() + week * 7L
            add(LocalDate.fromEpochDays(LocalDate(2026, 11, 30).toEpochDays() + offset))
        }
    }
}

@Composable
private fun PreviewFrame(darkTheme: Boolean, content: @Composable () -> Unit) {
    OpposiTrackTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                content()
            }
        }
    }
}

@Preview(name = "Repetición semanal · claro", showBackground = true, heightDp = 620)
@Composable
private fun WeekScheduleLightPreview() {
    PreviewFrame(darkTheme = false) {
        WeekScheduleCard(
            startDate = LocalDate(2026, 11, 30),
            weekHour = 18,
            weekMinute = 0,
            weeks = 4,
            selectedDays = previewDays,
            weeksError = null,
            daysError = null,
            enabled = true,
            onStartDateClick = {},
            onTimeClick = {},
            onWeeksChange = {},
            onToggleDay = {}
        )
        WeekSummaryCard(dates = previewDates(), weeks = 4)
    }
}

@Preview(name = "Repetición semanal · oscuro", showBackground = true, heightDp = 620)
@Composable
private fun WeekScheduleDarkPreview() {
    PreviewFrame(darkTheme = true) {
        WeekScheduleCard(
            startDate = LocalDate(2026, 11, 30),
            weekHour = 18,
            weekMinute = 0,
            weeks = 4,
            selectedDays = previewDays,
            weeksError = null,
            daysError = null,
            enabled = true,
            onStartDateClick = {},
            onTimeClick = {},
            onWeeksChange = {},
            onToggleDay = {}
        )
        WeekSummaryCard(dates = previewDates(), weeks = 4)
    }
}

@Preview(name = "Validación inline · días vacíos", showBackground = true, heightDp = 620)
@Composable
private fun WeekScheduleErrorPreview() {
    PreviewFrame(darkTheme = false) {
        WeekScheduleCard(
            startDate = LocalDate(2026, 12, 2),
            weekHour = 18,
            weekMinute = 0,
            weeks = 13,
            selectedDays = emptySet(),
            weeksError = "Elige entre 1 y 12 semanas",
            daysError = "Selecciona al menos un día de la semana",
            enabled = true,
            onStartDateClick = {},
            onTimeClick = {},
            onWeeksChange = {},
            onToggleDay = {}
        )
        WeekSummaryCard(dates = emptyList(), weeks = 13)
    }
}

@Preview(name = "Resumen con incidencias", showBackground = true)
@Composable
private fun WeekSummaryDialogPreview() {
    OpposiTrackTheme(darkTheme = false) {
        WeekSummaryDialog(
            summary = WeekAssignSummary(
                createdCount = 8,
                dates = previewDates(),
                failedDates = listOf(LocalDate(2026, 12, 4), LocalDate(2026, 12, 11))
            ),
            onDismiss = {}
        )
    }
}
