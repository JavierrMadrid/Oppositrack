package com.oppositrack.presentation.adjustment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing

/**
 * P-07 · resumen de solicitudes de ajuste en el panel del entrenador.
 *
 * Se coloca junto a la tarjeta de alertas para que el entrenador sepa si tiene
 * algo que responder sin abrir otra pantalla. La tarjeta no bloquea la lista de
 * clientes: si la consulta falla, se ofrece reintentar sin romper la pantalla.
 *
 * @param pendingCount solicitudes pendientes de toda la cola del entrenador.
 * @param isLoading si la consulta del contador sigue en curso.
 * @param error fallo al cargar el contador (null si todo fue bien).
 * @param onOpen abre la pantalla completa de solicitudes.
 * @param onRetry repite la consulta del contador.
 */
@Composable
fun AdjustmentRequestsSummaryCard(
    pendingCount: Int,
    isLoading: Boolean,
    error: String?,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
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
                imageVector = Icons.Default.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(Sizes.iconMedium)
            )

            Text(
                text = "Solicitudes de ajuste",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )

            if (!isLoading && error == null) {
                PendingCountBadge(count = pendingCount)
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
                    text = "Comprobando solicitudes…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            error != null -> Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Text(
                    text = "No se pudieron comprobar las solicitudes",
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

            pendingCount == 0 -> Text(
                text = "Nada pendiente. Tus clientes no han pedido cambios.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            else -> Text(
                text = if (pendingCount == 1) {
                    "1 solicitud pendiente de tu respuesta."
                } else {
                    "${pendingCount} solicitudes pendientes de tu respuesta."
                },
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
            Text("Ver solicitudes")
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                modifier = Modifier
                    .padding(start = Spacing.xs)
                    .size(Sizes.iconMedium)
            )
        }
    }
}

/**
 * Contador con lectura propia para que un lector de pantalla no anuncie un
 * número suelto.
 */
@Composable
private fun PendingCountBadge(count: Int) {
    Surface(
        color = if (count > 0) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        contentColor = if (count > 0) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.semantics {
            contentDescription = when (count) {
                0 -> "Sin solicitudes pendientes"
                1 -> "1 solicitud pendiente"
                else -> "${count} solicitudes pendientes"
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
