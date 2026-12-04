package com.oppositrack.presentation.adjustment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.AdjustmentRequestContext
import com.oppositrack.presentation.theme.ChipShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing

/**
 * P-11 · contexto de progreso que acompaña a una solicitud de ajuste.
 *
 * [AdjustmentContextSection] es la caja completa de la tarjeta de la cola;
 * [AdjustmentContextSummary] la versión compacta del diálogo de respuesta.
 *
 * Cada dato se pinta solo si existe: los campos null no dejan huecos. Los
 * iconos son decorativos (el texto explica todo) y la barra de adherencia se
 * silencia para el lector de pantalla, que ya recibe el porcentaje y la
 * fracción en el texto.
 */
@Composable
internal fun AdjustmentContextSection(
    context: AdjustmentRequestContext,
    modifier: Modifier = Modifier
) {
    if (!context.hasVisibleContext()) return

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Text(
                text = "Contexto del cliente",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ContextMetrics(context, showAnchor = true)
        }
    }
}

/**
 * Resumen del diálogo: mismos datos que la tarjeta, sin título ni sesión
 * ancla, para que la nota y el contexto quepan juntos en pantallas pequeñas.
 */
@Composable
internal fun AdjustmentContextSummary(
    context: AdjustmentRequestContext,
    modifier: Modifier = Modifier
) {
    if (!context.hasCompactContext()) return

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            ContextMetrics(context, showAnchor = false)
        }
    }
}

@Composable
private fun ContextMetrics(
    context: AdjustmentRequestContext,
    showAnchor: Boolean
) {
    val adherence = context.adherencePercent
    if (adherence != null) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            ContextMetric(
                icon = Icons.Default.Insights,
                text = formatAdjustmentAdherence(
                    percent = adherence,
                    completed = context.completedTrainings14d,
                    scheduled = context.scheduledTrainings14d
                )
            )
            LinearProgressIndicator(
                progress = { adherence / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = Sizes.iconMedium + Spacing.sm)
                    .height(6.dp)
                    .clip(ChipShape)
                    // El texto ya anuncia "Adherencia N% (x/y)".
                    .clearAndSetSemantics { },
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }

    context.averageRpe?.let { rpe ->
        ContextMetric(
            icon = Icons.Default.Speed,
            text = formatAdjustmentAverageRpe(rpe)
        )
    }

    context.lastResult?.let { result ->
        ContextMetric(
            icon = Icons.Default.FitnessCenter,
            text = "Última marca · " + result.physicalTestName,
            detail = formatAdjustmentResultValue(result) +
                " · " +
                formatAdjustmentResultDate(result)
        )
    }

    context.daysToExam?.let { days ->
        ContextMetric(
            icon = Icons.Default.Event,
            text = formatAdjustmentExamCountdown(days),
            tint = if (days < 0) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.primary
            }
        )
    }

    if (showAnchor) {
        context.trainingTitle?.let { title ->
            ContextMetric(
                icon = Icons.Default.EventNote,
                text = "Sesión ancla · " + title,
                detail = context.trainingDate?.let { formatAdjustmentDateTime(it) }
            )
        }
    }
}

/**
 * Icono + texto principal + detalle opcional. El bloque se anuncia como una
 * sola unidad para que el lector de pantalla no separe icono y texto.
 */
@Composable
private fun ContextMetric(
    icon: ImageVector,
    text: String,
    detail: String? = null,
    tint: Color? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint ?: MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(Sizes.iconMedium)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            detail?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
