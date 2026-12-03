package com.oppositrack.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.FeedbackAnchorType
import com.oppositrack.domain.model.TrainerFeedback
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.util.formatCommentDate

/**
 * P-06 · tarjeta "Feedback de tu entrenador" del Inicio del cliente.
 *
 * Pinta como máximo los comentarios que envía el ViewModel (3). Cada uno lleva
 * autor, fecha, ancla (sesión o marca) y texto. Los anclados a una sesión
 * abren su detalle; los anclados a una marca se quedan solo como lectura,
 * porque no hay una ruta de detalle de marca.
 *
 * Se coloca después del entrenamiento de hoy para no tapar la acción principal
 * ni el aviso de revisión semanal.
 */
@Composable
fun TrainerFeedbackSection(
    feedback: List<TrainerFeedback>,
    onOpenTraining: ((String) -> Unit)?,
    modifier: Modifier = Modifier
) {
    if (feedback.isEmpty()) return

    ModernCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Comment,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconMedium),
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Feedback de tu entrenador",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Comentarios sobre tus sesiones y marcas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider()

            feedback.forEachIndexed { index, item ->
                FeedbackItem(
                    feedback = item,
                    onOpenTraining = onOpenTraining
                )
                if (index < feedback.lastIndex) HorizontalDivider()
            }
        }
    }
}

@Composable
private fun FeedbackItem(
    feedback: TrainerFeedback,
    onOpenTraining: ((String) -> Unit)?
) {
    val openTraining = onOpenTraining

    if (feedback.anchorType == FeedbackAnchorType.TRAINING && openTraining != null) {
        Surface(
            onClick = { openTraining.invoke(feedback.anchorId) },
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {},
            color = Color.Transparent,
            shape = MaterialTheme.shapes.small
        ) {
            FeedbackItemContent(feedback = feedback, showChevron = true)
        }
    } else {
        FeedbackItemContent(feedback = feedback, showChevron = false)
    }
}

@Composable
private fun FeedbackItemContent(
    feedback: TrainerFeedback,
    showChevron: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.sm)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = feedback.authorName,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f, fill = false),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatCommentDate(feedback.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (feedback.anchorType == FeedbackAnchorType.TRAINING) {
                    Icons.Default.FitnessCenter
                } else {
                    Icons.Default.Flag
                },
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconSmall),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = feedback.anchorLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = feedback.content,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )

        if (showChevron) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ver sesión",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(Spacing.xs))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconSmall),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
