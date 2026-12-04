package com.oppositrack.presentation.training.full_simulation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.SimulationPriority
import com.oppositrack.domain.model.SimulationReport
import com.oppositrack.domain.model.SimulationReportStatus
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.ChipShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing

/**
 * P-15 · Tarjeta del informe post-simulacro dentro del resumen.
 *
 * Reglas de visibilidad:
 * - entrenador: siempre ve la tarjeta. Sin informe ofrece generarlo; en
 *   borrador muestra las prioridades, el botón de firma y la conversión; si
 *   está firmado mantiene prioridades y conversión y añade el sello.
 * - cliente: solo ve la tarjeta cuando el informe está firmado, en lectura.
 *   Sin informe (o con un borrador que la RLS no debería devolver) no se pinta
 *   nada, ni carga ni error.
 *
 * La carga y los errores del informe son independientes del resumen y de la
 * nota: un fallo aquí solo afecta a esta tarjeta.
 */
@Composable
internal fun SimulationReportSection(
    state: FullSimulationSummaryState,
    onEvent: (FullSimulationSummaryEvent) -> Unit,
    onRequestSign: () -> Unit
) {
    val report = state.visibleReport

    // El cliente no ve nada hasta que el entrenador firma.
    if (!state.isTrainer && report == null) return

    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            ReportHeader(
                report = report,
                isTrainer = state.isTrainer,
                clientName = state.clientName
            )

            HorizontalDivider()

            if (report != null) {
                ReportBody(
                    report = report,
                    isTrainer = state.isTrainer,
                    unitsByTestId = unitsByTestId(state),
                    isSigning = state.isSigning,
                    convertingPriorityId = state.convertingPriorityId,
                    actionError = state.actionError,
                    onEvent = onEvent,
                    onRequestSign = onRequestSign
                )
            } else if (state.isReportLoading) {
                ReportLoadingRow()
            } else if (state.reportError != null) {
                ReportLoadError(
                    message = state.reportError,
                    onRetry = { onEvent(FullSimulationSummaryEvent.RetryReport) }
                )
            } else {
                GenerateReportBody(
                    isGenerating = state.isGenerating,
                    generateError = state.generateError,
                    onGenerate = { onEvent(FullSimulationSummaryEvent.GenerateReport) }
                )
            }
        }
    }
}

@Composable
private fun ReportHeader(
    report: SimulationReport?,
    isTrainer: Boolean,
    clientName: String?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(Sizes.touchTarget),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Assignment,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconMedium),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            Text(
                text = "Informe post-simulacro",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = reportSubtitle(
                    report = report,
                    isTrainer = isTrainer,
                    clientName = clientName
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (report != null) {
            ReportStatusChip(status = report.status)
        }
    }
}

private fun reportSubtitle(
    report: SimulationReport?,
    isTrainer: Boolean,
    clientName: String?
): String = when {
    report == null -> "Prioridades para las dos próximas semanas"
    isTrainer && !clientName.isNullOrBlank() -> "Prioridades para " + clientName
    isTrainer -> "Prioridades para las dos próximas semanas"
    else -> "Las prioridades que ha marcado tu entrenador"
}

@Composable
private fun ReportStatusChip(status: SimulationReportStatus) {
    val isSigned = status == SimulationReportStatus.SIGNED
    val container = if (isSigned) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val content = if (isSigned) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(color = container, shape = ChipShape) {
        Row(
            modifier = Modifier.padding(
                horizontal = Spacing.sm,
                vertical = Spacing.xs
            ),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSigned) {
                Icon(
                    imageVector = Icons.Default.Verified,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconSmall),
                    tint = content
                )
            }
            Text(
                text = simulationReportStatusLabel(status),
                style = MaterialTheme.typography.labelMedium,
                color = content,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ReportLoadingRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(Sizes.iconMedium),
            strokeWidth = 2.dp
        )
        Text(
            text = "Cargando el informe…",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ReportLoadError(message: String, onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Error,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconMedium),
                tint = MaterialTheme.colorScheme.error
            )
            Text(
                text = "No pudimos cargar el informe",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = onRetry) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconSmall)
            )
            Spacer(Modifier.width(Spacing.xs))
            Text("Reintentar")
        }
    }
}

@Composable
private fun GenerateReportBody(
    isGenerating: Boolean,
    generateError: String?,
    onGenerate: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text(
            text = "Genera un informe con las dos prioridades clave para las " +
                "próximas dos semanas a partir de la nota del simulacro. " +
                "Tú lo revisas y lo firmas antes de que lo vea tu cliente.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (generateError != null) {
            ActionErrorNote(message = generateError)
        }

        Button(
            onClick = onGenerate,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Sizes.buttonMinHeight),
            enabled = !isGenerating,
            shape = ButtonShape
        ) {
            if (isGenerating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(Sizes.iconMedium),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.width(Spacing.sm))
                Text("Generando informe…")
            } else {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconMedium)
                )
                Spacer(Modifier.width(Spacing.sm))
                Text("Generar informe post-simulacro")
            }
        }
    }
}

@Composable
private fun ReportBody(
    report: SimulationReport,
    isTrainer: Boolean,
    unitsByTestId: Map<String, TestUnit?>,
    isSigning: Boolean,
    convertingPriorityId: String?,
    actionError: String?,
    onEvent: (FullSimulationSummaryEvent) -> Unit,
    onRequestSign: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        if (report.isSigned) {
            report.signedAt?.let { signedAt ->
                Text(
                    text = "Firmado el " + simulationDateLabel(signedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (report.priorities.isEmpty()) {
            Text(
                text = "Este informe no tiene prioridades registradas.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            report.priorities.forEachIndexed { index, priority ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                PriorityItem(
                    index = index,
                    priority = priority,
                    unit = unitsByTestId[priority.physicalTestId],
                    isTrainer = isTrainer,
                    isConverting = convertingPriorityId == priority.id,
                    isBusy = convertingPriorityId != null,
                    onConvert = {
                        onEvent(FullSimulationSummaryEvent.ConvertPriority(priority.id))
                    }
                )
            }
        }

        if (actionError != null) {
            ActionErrorNote(message = actionError)
        }

        if (isTrainer && !report.isSigned) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    text = "Al firmar, tu cliente podrá ver estas prioridades y " +
                        "dejará de ser un borrador.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onRequestSign,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.buttonMinHeight),
                    enabled = !isSigning,
                    shape = ButtonShape
                ) {
                    if (isSigning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Sizes.iconMedium),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(Spacing.sm))
                        Text("Firmando…")
                    } else {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.iconMedium)
                        )
                        Spacer(Modifier.width(Spacing.sm))
                        Text("Firmar informe")
                    }
                }
            }
        }
    }
}

@Composable
private fun PriorityItem(
    index: Int,
    priority: SimulationPriority,
    unit: TestUnit?,
    isTrainer: Boolean,
    isConverting: Boolean,
    isBusy: Boolean,
    onConvert: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Text(
            text = simulationPriorityPositionLabel(index),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = priority.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = priority.reason,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = priority.suggestedAction,
            style = MaterialTheme.typography.bodyMedium
        )
        priority.targetValue?.let { target ->
            Text(
                text = "Objetivo: " + simulationPriorityTargetLabel(target, unit),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (isTrainer) {
            if (priority.isConverted) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(Sizes.iconSmall),
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = "Ya es un entrenamiento",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onConvert,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.touchTarget)
                        .semantics {
                            contentDescription =
                                "Convertir «" + priority.title + "» en entrenamiento"
                        },
                    enabled = !isBusy,
                    shape = ButtonShape,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    if (isConverting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Sizes.iconSmall),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(Spacing.sm))
                        Text("Convirtiendo…")
                    } else {
                        Icon(
                            imageVector = Icons.Default.EventAvailable,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.iconMedium)
                        )
                        Spacer(Modifier.width(Spacing.sm))
                        Text("Convertir en entrenamiento")
                    }
                }
                if (!isConverting) {
                    Text(
                        text = "Se programa el próximo lunes a las 18:00.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionErrorNote(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.small
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.Error,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconSmall),
                tint = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

/** Unidad de cada prueba a partir del desglose de la nota P-14, si se cargó. */
private fun unitsByTestId(state: FullSimulationSummaryState): Map<String, TestUnit?> =
    state.score?.tests.orEmpty().associate { it.physicalTestId to it.unit }
