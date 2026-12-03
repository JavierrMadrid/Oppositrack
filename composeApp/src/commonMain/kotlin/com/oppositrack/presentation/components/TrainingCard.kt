package com.oppositrack.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.presentation.theme.*
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

private data class TrainingTypeVisual(val color: Color, val label: String)

private fun TrainingType.visual(): TrainingTypeVisual = when (this) {
    TrainingType.FREE -> TrainingTypeVisual(TrainingTypeFree, "Entrenamiento libre")
    TrainingType.TEST_SIMULATION -> TrainingTypeVisual(TrainingTypeTest, "Simulación de prueba")
    TrainingType.TRAINER_ASSIGNED -> TrainingTypeVisual(TrainingTypeAssigned, "Asignado por entrenador")
    TrainingType.NOTE -> TrainingTypeVisual(TrainingTypeNote, "Nota")
}

/**
 * Training card for lists
 * Compact card showing training information
 *
 * @param training Training to display
 * @param onClick Callback when card is clicked
 * @param modifier Modifier for the card
 * @param isTrainerView Trainer view: shows the client/group badges
 * @param showCheckIn P-04: show the compact sleep/pain/energy check-in line
 *   (only in trainer views, and only when the client registered some value)
 */
@Composable
fun TrainingCard(
    training: Training,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isTrainerView: Boolean = false,
    groupName: String? = null,
    clientName: String? = null,
    clientOpposition: String? = null,
    trainerName: String? = null,
    showDate: Boolean = false,
    showCheckIn: Boolean = false
) {
    ModernCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        elevation = 1.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val typeVisual = training.trainingType.visual()

            // Left side: Training info
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Type badge: same colour code as the monthly calendar dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(typeVisual.color)
                    )
                    Text(
                        text = typeVisual.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Title
                Text(
                    text = training.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // P-02 · sello del entrenador (solo para el cliente)
                trainerSealText(training, isTrainerView, trainerName)?.let { sealText ->
                    TrainerSeal(
                        text = sealText,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                // Badge for group trainings (visible to trainer)
                if (isTrainerView && groupName != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "Grupo: $groupName",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Badge for individual trainings (visible to trainer)
                if (isTrainerView && groupName == null && clientName != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (!clientOpposition.isNullOrBlank()) "$clientName · $clientOpposition" else clientName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Time and exercises
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Time
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (showDate) formatDateTime(training.scheduledDate) else formatTime(training.scheduledDate),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Exercises count
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.FitnessCenter,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${training.exerciseCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // P-04 · check-in del cliente (solo en la vista del entrenador)
                if (isTrainerView && showCheckIn) {
                    training.checkInSummary()?.let { checkInLine ->
                        val alert = isHighPain(training.painLevel)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SelfImprovement,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = if (alert) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                            Text(
                                text = checkInLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (alert) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Description (if exists and not blank)
                training.description?.let { desc ->
                    if (desc.isNotBlank()) {
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Right side: Status indicator
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val (statusColor, statusIcon, statusText) = when (training.status) {
                    TrainingStatus.SCHEDULED -> Triple(
                        MaterialTheme.colorScheme.secondary,
                        Icons.Default.Schedule,
                        "Pendiente"
                    )
                    TrainingStatus.IN_PROGRESS -> Triple(
                        MaterialTheme.colorScheme.primary,
                        Icons.Default.FitnessCenter,
                        "En curso"
                    )
                    TrainingStatus.COMPLETED -> Triple(
                        MaterialTheme.colorScheme.tertiary,
                        Icons.Default.CheckCircle,
                        "Completado"
                    )
                    TrainingStatus.MISSED -> Triple(
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        Icons.Default.Block,
                        "Perdido"
                    )
                    TrainingStatus.CANCELLED -> Triple(
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        Icons.Default.Block,
                        "Cancelado"
                    )
                }

                Icon(
                    imageVector = statusIcon,
                    contentDescription = statusText,
                    modifier = Modifier.size(24.dp),
                    tint = statusColor
                )

                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

/**
 * Format Instant to "HH:mm" time string
 */
private fun formatTime(instant: Instant): String {
    val localDateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())
    val hour = localDateTime.hour.toString().padStart(2, '0')
    val minute = localDateTime.minute.toString().padStart(2, '0')
    return "$hour:$minute"
}

/**
 * Format Instant to "dd/mm/yyyy HH:mm" date and time string
 */
private fun formatDateTime(instant: Instant): String {
    val localDateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())
    val day = localDateTime.day.toString().padStart(2, '0')
    val month = localDateTime.month.number.toString().padStart(2, '0')
    val year = localDateTime.year
    val hour = localDateTime.hour.toString().padStart(2, '0')
    val minute = localDateTime.minute.toString().padStart(2, '0')
    return "$day/$month/$year $hour:$minute"
}

