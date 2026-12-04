package com.oppositrack.presentation.home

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
import com.oppositrack.domain.model.PlanStatus
import com.oppositrack.domain.model.PlanWeek
import com.oppositrack.domain.model.PlanWeekTemplate
import com.oppositrack.domain.model.TrainingBlock
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.presentation.theme.OpposiTrackTheme
import kotlinx.datetime.LocalDate

/**
 * P-10 · previews de la tarjeta del plan publicado en Inicio. Solo Android:
 * ui-tooling-preview vive en androidMain. Permiten revisar claro/oscuro y las
 * fases activa / antes de empezar / finalizado sin arrancar la app.
 */
private fun previewPlan(): TrainingPlan = TrainingPlan(
    id = "plan-1",
    clientId = "client-1",
    trainerId = "trainer-1",
    name = "Plan hacia 31/12/2026",
    examDate = LocalDate(2027, 1, 31),
    startDate = LocalDate(2026, 12, 7),
    totalWeeks = 8,
    status = PlanStatus.PUBLISHED,
    trainerName = "Marta Ruiz",
    weeks = (1..8).map { number ->
        val weekStart = LocalDate.fromEpochDays(
            LocalDate(2026, 12, 7).toEpochDays() + 7L * (number - 1)
        )
        PlanWeek(
            id = "week-$number",
            planId = "plan-1",
            weekNumber = number,
            weekStart = weekStart,
            block = if (number == 1) TrainingBlock.BASE else TrainingBlock.BUILD,
            focus = if (number == 1) "Base aeróbica y técnica de carrera" else null,
            templates = (0 until 3).map { index ->
                PlanWeekTemplate(
                    id = "week-$number-template-$index",
                    planWeekId = "week-$number",
                    templateId = "template-$index",
                    sortOrder = index
                )
            }
        )
    }
)

@Composable
private fun PreviewFrame(darkTheme: Boolean, progress: ClientPlanProgress) {
    OpposiTrackTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ClientPlanCard(progress = progress)
            }
        }
    }
}

@Preview(name = "Plan publicado · claro", showBackground = true)
@Composable
private fun ClientPlanLightPreview() {
    PreviewFrame(
        darkTheme = false,
        progress = resolveClientPlanProgress(previewPlan(), LocalDate(2026, 12, 9))
    )
}

@Preview(name = "Plan publicado · oscuro", showBackground = true)
@Composable
private fun ClientPlanDarkPreview() {
    PreviewFrame(
        darkTheme = true,
        progress = resolveClientPlanProgress(previewPlan(), LocalDate(2026, 12, 9))
    )
}

@Preview(name = "Plan antes de empezar", showBackground = true)
@Composable
private fun ClientPlanNotStartedPreview() {
    PreviewFrame(
        darkTheme = false,
        progress = resolveClientPlanProgress(previewPlan(), LocalDate(2026, 12, 1))
    )
}

@Preview(name = "Plan finalizado", showBackground = true)
@Composable
private fun ClientPlanFinishedPreview() {
    PreviewFrame(
        darkTheme = false,
        progress = resolveClientPlanProgress(previewPlan(), LocalDate(2027, 2, 2))
    )
}
