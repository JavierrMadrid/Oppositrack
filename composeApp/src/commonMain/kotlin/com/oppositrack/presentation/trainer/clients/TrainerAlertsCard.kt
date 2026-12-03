package com.oppositrack.presentation.trainer.clients

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.components.SkeletonCircle
import com.oppositrack.presentation.components.SkeletonText
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing

/**
 * Tarjeta "Necesitan atención" del panel de clientes del entrenador (F-15).
 *
 * Se coloca entre la búsqueda y la lista para que el entrenador vea de un
 * vistazo a quién conviene revisar. Mientras se calculan las alertas muestra
 * un skeleton compacto; si el cálculo falla, la tarjeta simplemente no
 * aparece y la lista de clientes sigue funcionando.
 *
 * @param alerts alertas ya ordenadas y filtradas por la pantalla.
 * @param isLoading si el cálculo de alertas sigue en curso.
 * @param onAlertClick se invoca al tocar una alerta (abre la ficha).
 */
@Composable
fun TrainerAlertsCard(
    alerts: List<TrainerAlert>,
    isLoading: Boolean,
    onAlertClick: (TrainerAlert) -> Unit,
    modifier: Modifier = Modifier
) {
    ModernCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(
                imageVector = Icons.Default.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(Sizes.iconMedium)
            )

            Text(
                text = "Necesitan atención",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )

            if (!isLoading) {
                AlertCountBadge(count = alerts.size)
            }
        }

        Spacer(modifier = Modifier.height(Spacing.sm))

        if (isLoading) {
            TrainerAlertsSkeleton()
        } else {
            val shown = alerts.take(TrainerAlertRules.MAX_ALERTS_IN_CARD)
            shown.forEachIndexed { index, alert ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = Spacing.xs),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
                TrainerAlertRow(
                    alert = alert,
                    onClick = { onAlertClick(alert) }
                )
            }

            val remaining = alerts.size - shown.size
            if (remaining > 0) {
                Text(
                    text = "Y $remaining cliente${if (remaining == 1) "" else "s"} más con avisos",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.sm)
                )
            }
        }
    }
}

/**
 * Fila accionable de una alerta: nombre, mensaje y chip de severidad.
 * Toda la fila es el objetivo táctil (mínimo 48 dp).
 */
@Composable
private fun TrainerAlertRow(
    alert: TrainerAlert,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(
                onClickLabel = "Ver ficha de ${alert.clientName}",
                role = Role.Button,
                onClick = onClick
            )
            .semantics(mergeDescendants = true) {}
            .heightIn(min = Sizes.touchTarget)
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Icon(
            imageVector = alert.type.icon(),
            contentDescription = null,
            tint = alert.severity.tint(),
            modifier = Modifier.size(Sizes.iconMedium)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            Text(
                text = alert.clientName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = alert.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        TrainerAlertSeverityChip(severity = alert.severity)

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(Sizes.iconSmall)
        )
    }
}

/**
 * Contador de alertas visibles. Se anuncia con su propio texto para que un
 * lector de pantalla no lea un "3" suelto.
 */
@Composable
private fun AlertCountBadge(count: Int) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.semantics {
            contentDescription = if (count == 1) {
                "1 cliente necesita atención"
            } else {
                "$count clientes necesitan atención"
            }
        }
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            // El número se anuncia a través del contentDescription del badge.
            modifier = Modifier
                .clearAndSetSemantics { }
                .padding(horizontal = Spacing.sm, vertical = Spacing.xs)
        )
    }
}

/**
 * Chip de severidad con roles del tema. No es interactivo: la acción de la
 * fila ya es la navegación a la ficha.
 */
@Composable
private fun TrainerAlertSeverityChip(severity: TrainerAlertSeverity) {
    val container: Color
    val content: Color
    val label: String
    when (severity) {
        TrainerAlertSeverity.WARNING -> {
            container = MaterialTheme.colorScheme.errorContainer
            content = MaterialTheme.colorScheme.onErrorContainer
            label = "Atención"
        }
        TrainerAlertSeverity.INFO -> {
            container = MaterialTheme.colorScheme.secondaryContainer
            content = MaterialTheme.colorScheme.onSecondaryContainer
            label = "Seguimiento"
        }
    }

    Surface(
        color = container,
        contentColor = content,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs)
        )
    }
}

/** Silueta compacta equivalente a tres alertas mientras se calculan. */
@Composable
private fun TrainerAlertsSkeleton() {
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = "Cargando alertas de clientes"
        },
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        repeat(3) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                SkeletonCircle(size = Sizes.iconLarge)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    SkeletonText(widthFraction = 0.55f)
                    SkeletonText(widthFraction = 0.85f)
                }
            }
        }
    }
}

/** Icono que resume el motivo de la alerta. */
private fun TrainerAlertType.icon(): ImageVector = when (this) {
    TrainerAlertType.INACTIVE -> Icons.Default.EventBusy
    TrainerAlertType.STREAK_BROKEN -> Icons.Default.CalendarMonth
    TrainerAlertType.TWO_FAILS -> Icons.Default.Error
    TrainerAlertType.STAGNANT -> Icons.AutoMirrored.Filled.TrendingFlat
}

/** WARNING usa el color de error; INFO, el primario del tema. */
@Composable
private fun TrainerAlertSeverity.tint() = when (this) {
    TrainerAlertSeverity.WARNING -> MaterialTheme.colorScheme.error
    TrainerAlertSeverity.INFO -> MaterialTheme.colorScheme.primary
}
