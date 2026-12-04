package com.oppositrack.presentation.trainer.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import com.oppositrack.domain.model.PlanStatus
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.model.displayName
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing

/**
 * P-09 · tarjeta "Plan de entrenamiento" en la pestaña Información de la ficha
 * del cliente.
 *
 * Cubre los cuatro estados sin solaparlos: comprobando, error con reintento,
 * sin plan (botón "Generar plan") y con plan (nombre, fechas, semanas, estado
 * y "Abrir plan"). Los borradores se marcan con una insignia visible.
 *
 * P-10 publicará el plan y añadirá la vista del cliente; esta tarjeta ya
 * distingue PUBLISHED para cuando llegue.
 */
@Composable
fun TrainingPlanSummaryCard(
    plan: TrainingPlan?,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onOpen: () -> Unit,
    onGenerate: () -> Unit,
    modifier: Modifier = Modifier
) {
    ModernCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.EventNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(Sizes.iconMedium)
            )
            Text(
                text = "Plan de entrenamiento",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            if (!isLoading && error == null && plan != null) {
                PlanStatusBadge(status = plan.status)
            }
        }

        Spacer(modifier = Modifier.height(Spacing.sm))

        when {
            isLoading -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(Sizes.iconSmall),
                    strokeWidth = 2.dp
                )
                Text(
                    text = "Comprobando el plan…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            error != null && plan == null -> Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Text(
                    text = "No se pudo comprobar el plan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.heightIn(min = Sizes.touchTarget)
                ) {
                    Text("Reintentar")
                }
            }

            plan == null -> {
                Text(
                    text = "Este cliente todavía no tiene plan. Genera un borrador " +
                        "desde su fecha de examen y ajústalo semana a semana.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(Spacing.md))
                Button(
                    onClick = onGenerate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.buttonMinHeight),
                    shape = ButtonShape
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(Sizes.iconSmall)
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text("Generar plan")
                }
            }

            else -> {
                Text(
                    text = plan.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(Spacing.xs))
                Text(
                    text = when {
                        plan.isPublished -> "El cliente ya puede verlo."
                        plan.isDraft -> "Borrador: solo tú puedes verlo."
                        else -> "Plan archivado."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(Spacing.xs))
                Text(
                    text = "Del ${formatPlanDate(plan.startDate)} al " +
                        "${formatPlanDate(planEndDate(plan.startDate, plan.totalWeeks))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    Icon(
                        imageVector = Icons.Default.Flag,
                        contentDescription = null,
                        modifier = Modifier.size(Sizes.iconSmall),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${plan.totalWeeks} semanas · examen " +
                            formatPlanDate(plan.examDate),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(Spacing.md))
                OutlinedButton(
                    onClick = onOpen,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.buttonMinHeight),
                    shape = ButtonShape
                ) {
                    Text("Abrir plan")
                }
            }
        }
    }
}

/**
 * Insignia del estado del plan. El color sale de los tokens del tema y el
 * texto accesible evita que un lector anuncie solo "Borrador" sin contexto.
 */
@Composable
fun PlanStatusBadge(status: PlanStatus) {
    val container = when (status) {
        PlanStatus.DRAFT -> MaterialTheme.colorScheme.secondaryContainer
        PlanStatus.PUBLISHED -> MaterialTheme.colorScheme.primaryContainer
        PlanStatus.ARCHIVED -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val content = when (status) {
        PlanStatus.DRAFT -> MaterialTheme.colorScheme.onSecondaryContainer
        PlanStatus.PUBLISHED -> MaterialTheme.colorScheme.onPrimaryContainer
        PlanStatus.ARCHIVED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        color = container,
        contentColor = content,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.semantics {
            contentDescription = "Estado del plan: ${status.displayName()}"
        }
    ) {
        Text(
            text = status.displayName(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs)
        )
    }
}
