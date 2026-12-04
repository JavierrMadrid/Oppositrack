package com.oppositrack.presentation.training.full_simulation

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
import com.oppositrack.domain.model.SimulationPriority
import com.oppositrack.domain.model.SimulationReport
import com.oppositrack.domain.model.SimulationReportStatus
import com.oppositrack.presentation.theme.OpposiTrackTheme
import kotlin.time.Instant

/**
 * P-15 · previews de la tarjeta del informe post-simulacro en claro y oscuro.
 *
 * Solo Android: ui-tooling-preview vive en androidMain. Permiten revisar la
 * tarjeta del entrenador (sin informe, borrador, firmado) y la lectura del
 * cliente sin arrancar la app ni el emulador.
 */
private val previewNow = Instant.parse("2026-12-04T10:00:00Z")

private fun previewPriority(
    id: String,
    title: String,
    reason: String,
    action: String,
    target: Double?,
    order: Int,
    convertedTrainingId: String? = null
) = SimulationPriority(
    id = id,
    reportId = "report-1",
    physicalTestId = "test-" + order,
    title = title,
    reason = reason,
    suggestedAction = action,
    targetValue = target,
    sortOrder = order,
    convertedTrainingId = convertedTrainingId
)

private fun previewReport(status: SimulationReportStatus) = SimulationReport(
    id = "report-1",
    simulationGroupId = "sim-group-1",
    clientId = "client-1",
    trainerId = "trainer-1",
    status = status,
    priorities = listOf(
        previewPriority(
            id = "priority-1",
            title = "Mejorar 1000 metros",
            reason = "La marca está 10s por debajo del corte y faltan 12 pts.",
            action = "Trabajo específico de 1000 metros: recuperar 12 pts para " +
                "alcanzar el corte.",
            target = 240.0,
            order = 0
        ),
        previewPriority(
            id = "priority-2",
            title = "Mejorar Flexiones",
            reason = "Sin baremo aplicable: no se pueden calcular puntos.",
            action = "Trabajo específico de Flexiones: registrar una marca de referencia.",
            target = null,
            order = 1,
            convertedTrainingId = "training-1"
        )
    ),
    createdAt = previewNow,
    signedAt = if (status == SimulationReportStatus.SIGNED) previewNow else null,
    signedBy = if (status == SimulationReportStatus.SIGNED) "trainer-1" else null
)

private fun previewState(
    isTrainer: Boolean,
    report: SimulationReport?,
    clientName: String? = "Laura Gómez"
) = FullSimulationSummaryState(
    isLoading = false,
    isScoreLoading = false,
    isTrainer = isTrainer,
    clientId = "client-1",
    clientName = if (isTrainer) clientName else null,
    isReportLoading = false,
    report = report
)

@Composable
private fun PreviewSection(state: FullSimulationSummaryState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SimulationReportSection(
            state = state,
            onEvent = {},
            onRequestSign = {}
        )
    }
}

@Preview(name = "Informe · sin generar · claro", showBackground = true)
@Composable
private fun ReportGenerateLightPreview() {
    OpposiTrackTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            PreviewSection(previewState(isTrainer = true, report = null))
        }
    }
}

@Preview(name = "Informe · borrador · claro", showBackground = true)
@Composable
private fun ReportDraftLightPreview() {
    OpposiTrackTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            PreviewSection(previewState(isTrainer = true, report = previewReport(SimulationReportStatus.DRAFT)))
        }
    }
}

@Preview(name = "Informe · borrador · oscuro", showBackground = true)
@Composable
private fun ReportDraftDarkPreview() {
    OpposiTrackTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            PreviewSection(previewState(isTrainer = true, report = previewReport(SimulationReportStatus.DRAFT)))
        }
    }
}

@Preview(name = "Informe · firmado · entrenador", showBackground = true)
@Composable
private fun ReportSignedTrainerPreview() {
    OpposiTrackTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            PreviewSection(previewState(isTrainer = true, report = previewReport(SimulationReportStatus.SIGNED)))
        }
    }
}

@Preview(name = "Informe · firmado · cliente", showBackground = true)
@Composable
private fun ReportSignedClientPreview() {
    OpposiTrackTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            PreviewSection(previewState(isTrainer = false, report = previewReport(SimulationReportStatus.SIGNED)))
        }
    }
}

@Preview(name = "Informe · error de carga · claro", showBackground = true)
@Composable
private fun ReportErrorPreview() {
    OpposiTrackTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            PreviewSection(
                previewState(isTrainer = true, report = null).copy(
                    reportError = "No pudimos cargar el informe. Inténtalo de nuevo."
                )
            )
        }
    }
}
