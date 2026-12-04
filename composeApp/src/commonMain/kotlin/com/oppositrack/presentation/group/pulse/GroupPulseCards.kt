package com.oppositrack.presentation.group.pulse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.GroupChallengeProgress
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.domain.model.GroupPulse
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.ChipShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.util.formatDayMonthShort

/**
 * P-18 · tarjeta principal del pulso para el cliente ("Mi grupo").
 *
 * Responde de un vistazo a "hoy entrenan X de N" y "Z ya han completado su
 * sesión". No muestra marcas ni nombres: solo participación agregada.
 */
@Composable
fun ClientGroupPulseCard(pulse: GroupPulse) {
    ModernCard(
        modifier = Modifier.semantics(mergeDescendants = true) {}
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Groups,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconLarge),
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Mi grupo",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = pulse.groupName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            pulse.trainerName?.let { trainerName ->
                Text(
                    text = "Entrena con $trainerName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.lg)
            ) {
                PulseStat(
                    icon = Icons.Default.LocalFireDepartment,
                    value = "${pulse.trainingTodayCount} de ${pulse.memberCount}",
                    label = "entrenan hoy",
                    modifier = Modifier.weight(1f)
                )
                PulseStat(
                    icon = Icons.Default.TaskAlt,
                    value = pulse.completedTodayCount.toString(),
                    label = if (pulse.completedTodayCount == 1) {
                        "completado hoy"
                    } else {
                        "completados hoy"
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = pulse.supportingLine(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * P-18 · reto activo o invitación a crear uno (vista del entrenador).
 *
 * La tarjeta cubre carga, error con reintento, sin reto y con reto; los
 * botones solo aparecen en la vista del entrenador. Nunca hay dos estados
 * visibles a la vez.
 */
@Composable
fun TrainerGroupPulseCard(
    pulse: GroupPulse?,
    isLoading: Boolean,
    error: String?,
    actionError: String?,
    isDeleting: Boolean,
    onRetry: () -> Unit,
    onCreateChallenge: () -> Unit,
    onDeleteChallenge: () -> Unit
) {
    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Groups,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconMedium),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Pulso del grupo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            when {
                isLoading -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(Sizes.iconLarge))
                    }
                }

                error != null -> {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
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

                pulse != null -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.lg)
                    ) {
                        PulseStat(
                            icon = Icons.Default.LocalFireDepartment,
                            value = "${pulse.trainingTodayCount} de ${pulse.memberCount}",
                            label = "entrenan hoy",
                            modifier = Modifier.weight(1f)
                        )
                        PulseStat(
                            icon = Icons.Default.TaskAlt,
                            value = pulse.completedTodayCount.toString(),
                            label = if (pulse.completedTodayCount == 1) {
                                "completado hoy"
                            } else {
                                "completados hoy"
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = pulse.supportingLine(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider()

                    val challenge = pulse.activeChallenge
                    if (challenge == null) {
                        Text(
                            text = "Sin reto activo. Propón un objetivo colectivo para " +
                                "animar al grupo: cuenta entrenamientos completados, no marcas.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onCreateChallenge,
                            shape = ButtonShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = null,
                                modifier = Modifier.size(Sizes.iconMedium)
                            )
                            Spacer(Modifier.width(Spacing.sm))
                            Text("Crear reto")
                        }
                    } else {
                        ChallengeProgressContent(
                            progress = challenge,
                            title = challenge.challenge.title,
                            description = challenge.challenge.description
                        )
                        OutlinedButton(
                            onClick = onDeleteChallenge,
                            enabled = !isDeleting,
                            shape = ButtonShape,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            if (isDeleting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(Sizes.iconMedium),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(Spacing.sm))
                            }
                            Text("Eliminar reto")
                        }
                    }

                    actionError?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

/**
 * P-18 · mensaje fijado del grupo visto por el cliente dentro del pulso.
 *
 * Solo lectura y con el autor visible; la gestión vive en el detalle del
 * entrenador. Se distingue del fijado directo para que el cliente sepa que es
 * un mensaje colectivo de su grupo.
 */
@Composable
fun GroupPulsePinnedCard(message: PinnedMessage) {
    ModernCard(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        containerColor = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.PushPin,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconLarge),
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    text = message.trainerName?.let { "Mensaje de $it" }
                        ?: "Mensaje fijado del grupo",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

/**
 * P-18 · reto del grupo en la pantalla del cliente.
 *
 * Si no hay reto se muestra una frase motivadora; si lo hay, título,
 * progreso, fechas y estado. Sin acciones: el cliente no gestiona retos.
 */
@Composable
fun ClientChallengeCard(progress: GroupChallengeProgress?) {
    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconMedium),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Reto del grupo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (progress == null) {
                Text(
                    text = "Tu entrenador todavía no ha propuesto un reto. " +
                        "Mientras tanto, cada sesión suma para el grupo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                ChallengeProgressContent(
                    progress = progress,
                    title = progress.challenge.title,
                    description = progress.challenge.description
                )
            }
        }
    }
}

@Composable
private fun ChallengeProgressContent(
    progress: GroupChallengeProgress,
    title: String,
    description: String?
) {
    val challenge = progress.challenge
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            ChallengeStateBadge(isReached = progress.isTargetReached)
        }

        description?.takeIf { it.isNotBlank() }?.let { descriptionText ->
            Text(
                text = descriptionText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LinearProgressIndicator(
                progress = { progress.fraction },
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(ChipShape)
                    // El texto de al lado ya anuncia "12/30 entrenamientos".
                    .clearAndSetSemantics { },
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Text(
                text = "${progress.currentTrainings}/${progress.targetTrainings}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }

        Text(
            text = "${progress.currentTrainings} de ${progress.targetTrainings} entrenamientos",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = challengeDateRange(challenge.startDate, challenge.endDate),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ChallengeStateBadge(isReached: Boolean) {
    Surface(
        shape = ChipShape,
        color = if (isReached) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        }
    ) {
        Text(
            text = if (isReached) "Conseguido" else "En curso",
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isReached) {
                MaterialTheme.colorScheme.onTertiaryContainer
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            }
        )
    }
}

@Composable
private fun PulseStat(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier
                    .padding(Spacing.sm)
                    .size(Sizes.iconMedium),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Column {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** "Del 2 dic al 20 dic", sin año: el reto siempre es de la temporada actual. */
internal fun challengeDateRange(start: kotlinx.datetime.LocalDate, end: kotlinx.datetime.LocalDate): String =
    "Del ${formatDayMonthShort(start)} al ${formatDayMonthShort(end)}"

/**
 * Frase de apoyo del pulso, con concordancia para 0 y 1.
 */
internal fun GroupPulse.supportingLine(): String = when (completedTodayCount) {
    0 -> if (trainingTodayCount == 0) {
        "Todavía nadie ha entrenado hoy. ¡Puedes ser el primero!"
    } else {
        "Todavía nadie ha completado su sesión hoy."
    }
    1 -> "1 miembro ya ha terminado la suya."
    else -> "$completedTodayCount miembros ya han terminado la suya."
}
