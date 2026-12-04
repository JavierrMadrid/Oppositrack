package com.oppositrack.presentation.training.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.oppositrack.presentation.components.AppDialog
import com.oppositrack.presentation.components.AppDialogAction
import com.oppositrack.presentation.components.AppTextField
import com.oppositrack.presentation.components.CheckInScale
import com.oppositrack.presentation.components.FormError
import com.oppositrack.presentation.components.FormSection
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.components.energyLevelLabel
import com.oppositrack.presentation.components.hasCheckIn
import com.oppositrack.presentation.components.isHighPain
import com.oppositrack.presentation.components.painLevelLabel
import com.oppositrack.presentation.components.sleepQualityLabel
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.ChipShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing

/** Maximum length accepted by the backend for the session notes. */
const val MAX_SESSION_NOTES_LENGTH = 500

/**
 * F-09 / P-04 · Feedback card shown once the training is completed.
 *
 * - With RPE/notes/check-in: shows the effort, the sleep/pain/energy check-in
 *   and the notes.
 * - Without feedback: invites the client to register how it felt.
 * - The trainer can read the feedback but never edit it.
 */
@Composable
fun SessionFeedbackCard(
    rpe: Int?,
    notes: String?,
    canEdit: Boolean,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    sleepQuality: Int? = null,
    painLevel: Int? = null,
    energyLevel: Int? = null
) {
    val hasCheckInValues = hasCheckIn(sleepQuality, painLevel, energyLevel)
    val hasFeedback = rpe != null || !notes.isNullOrBlank() || hasCheckInValues

    ModernCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Sensaciones",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (hasFeedback && canEdit) {
                    TextButton(
                        onClick = onEdit,
                        modifier = Modifier.heightIn(min = Sizes.touchTarget)
                    ) {
                        Text("Editar")
                    }
                }
            }

            HorizontalDivider()

            if (hasFeedback) {
                if (rpe != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "$rpe/10",
                                modifier = Modifier.padding(
                                    horizontal = Spacing.lg,
                                    vertical = Spacing.sm
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column {
                            Text(
                                text = "RPE",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = rpeLabel(rpe) ?: "Esfuerzo percibido",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                if (hasCheckInValues) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text(
                            text = "Check-in",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        CheckInValueRow(
                            label = "Sueño",
                            value = sleepQuality,
                            description = sleepQualityLabel(sleepQuality)
                        )
                        CheckInValueRow(
                            label = "Dolor",
                            value = painLevel,
                            description = painLevelLabel(painLevel),
                            alert = isHighPain(painLevel)
                        )
                        CheckInValueRow(
                            label = "Energía",
                            value = energyLevel,
                            description = energyLevelLabel(energyLevel)
                        )
                    }
                }

                if (!notes.isNullOrBlank()) {
                    Text(
                        text = notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Default.SelfImprovement,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(Spacing.md)
                                .size(Sizes.iconMedium),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Text(
                        text = if (canEdit) {
                            "¿Cómo te has sentido? Registra tu esfuerzo y un check-in rápido."
                        } else {
                            "Sin sensaciones registradas"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (canEdit) {
                    Button(
                        onClick = onEdit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.buttonMinHeight),
                        shape = ButtonShape
                    ) {
                        Text("Añadir sensaciones", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/**
 * One read-only row of the check-in summary: "Sueño — Bueno — 4/5".
 * Renders nothing when the value was not registered.
 */
@Composable
private fun CheckInValueRow(
    label: String,
    value: Int?,
    description: String?,
    modifier: Modifier = Modifier,
    alert: Boolean = false
) {
    if (value == null) return

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                color = if (alert) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                shape = ChipShape
            ) {
                Text(
                    text = "$value/${CheckInScale.MAX}",
                    modifier = Modifier.padding(
                        horizontal = Spacing.md,
                        vertical = Spacing.xs
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = if (alert) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    }
                )
            }
        }
    }
}

/**
 * F-09 / P-04 · Dialog to register the RPE (1-10), the optional 3-tap check-in
 * (sleep, pain, energy; 1-5) and optional notes of a session.
 *
 * The three check-in values are always sent back to the caller (null = not
 * registered), so editing only the RPE never wipes a previous check-in.
 *
 * Also used after completing a training: the screen navigates back only when
 * the dialog is closed (save or skip), never while it is open.
 */
@Composable
fun SessionFeedbackDialog(
    initialRpe: Int?,
    initialNotes: String,
    initialSleepQuality: Int?,
    initialPainLevel: Int?,
    initialEnergyLevel: Int?,
    isSaving: Boolean,
    isPostCompletion: Boolean,
    error: String?,
    onSave: (
        rpe: Int?,
        notes: String?,
        sleepQuality: Int?,
        painLevel: Int?,
        energyLevel: Int?
    ) -> Unit,
    onSkip: () -> Unit
) {
    var rpe by remember { mutableStateOf(initialRpe) }
    var notes by remember { mutableStateOf(initialNotes) }
    var sleepQuality by remember { mutableStateOf(initialSleepQuality) }
    var painLevel by remember { mutableStateOf(initialPainLevel) }
    var energyLevel by remember { mutableStateOf(initialEnergyLevel) }

    AppDialog(
        title = if (isPostCompletion) "¡Entrenamiento completado!" else "Sensaciones",
        subtitle = if (isPostCompletion) {
            "¿Qué tal ha ido? Tu esfuerzo y cómo te has sentido ayudan a ajustar las próximas sesiones."
        } else {
            "Registra cómo ha ido la sesión para ver tu evolución."
        },
        icon = if (isPostCompletion) Icons.Rounded.CheckCircle else Icons.Default.SelfImprovement,
        onDismissRequest = { if (!isSaving) onSkip() },
        dismissible = !isSaving,
        primaryAction = AppDialogAction(
            label = if (isSaving) "Guardando…" else "Guardar",
            onClick = {
                onSave(
                    rpe,
                    notes.trim().ifEmpty { null },
                    sleepQuality,
                    painLevel,
                    energyLevel
                )
            },
            enabled = !isSaving,
            loading = isSaving
        ),
        secondaryAction = AppDialogAction(
            label = if (isPostCompletion) "Ahora no" else "Cancelar",
            onClick = onSkip,
            enabled = !isSaving
        )
    ) {
        FormSection(
            label = "Esfuerzo percibido (RPE)",
            helpingText = "Del 1 (muy suave) al 10 (máximo)."
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                listOf(1..5, 6..10).forEach { range ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        range.forEach { value ->
                            FilterChip(
                                selected = rpe == value,
                                onClick = { rpe = if (rpe == value) null else value },
                                label = {
                                    Text(
                                        text = "$value",
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Center
                                    )
                                },
                                shape = ChipShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = Sizes.touchTarget)
                            )
                        }
                    }
                }
            }

            Text(
                text = when (rpe) {
                    null -> "Sin registrar"
                    else -> "${rpeLabel(rpe)} · $rpe/10"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (rpe != null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }

        FormSection(
            label = "Check-in de 3 toques",
            helpingText = "Opcional. Cada escala tiene su propia dirección; " +
                "vuelve a tocar el valor para quitarlo."
        ) {
            CheckInScaleSelector(
                label = "Sueño",
                lowLabel = "Muy malo",
                highLabel = "Muy bueno",
                value = sleepQuality,
                description = sleepQualityLabel(sleepQuality),
                enabled = !isSaving,
                onValueChange = { sleepQuality = it }
            )
            CheckInScaleSelector(
                label = "Dolor",
                lowLabel = "Sin dolor",
                highLabel = "Mucho dolor",
                value = painLevel,
                description = painLevelLabel(painLevel),
                enabled = !isSaving,
                alert = isHighPain(painLevel),
                onValueChange = { painLevel = it }
            )
            CheckInScaleSelector(
                label = "Energía",
                lowLabel = "Agotado",
                highLabel = "Con mucha energía",
                value = energyLevel,
                description = energyLevelLabel(energyLevel),
                enabled = !isSaving,
                onValueChange = { energyLevel = it }
            )
        }

        AppTextField(
            value = notes,
            onValueChange = {
                if (it.length <= MAX_SESSION_NOTES_LENGTH) notes = it
            },
            label = "Notas",
            placeholder = "¿Cómo te has sentido? ¿Algo que ajustar?",
            supportingText = "Opcional",
            counter = "${notes.length}/$MAX_SESSION_NOTES_LENGTH",
            enabled = !isSaving,
            minLines = 3,
            maxLines = 5
        )

        if (error != null) {
            FormError(text = error)
        }
    }
}

/**
 * P-04 · Selector 1-5 for one check-in question.
 *
 * Shows the question, its current value in words, five toggle chips and the
 * direction of the scale under the row. Tapping the selected chip clears it,
 * because the whole check-in is optional.
 */
@Composable
private fun CheckInScaleSelector(
    label: String,
    lowLabel: String,
    highLabel: String,
    value: Int?,
    description: String?,
    enabled: Boolean,
    onValueChange: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    alert: Boolean = false
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = if (value == null) {
                    "Sin marcar"
                } else {
                    "${description ?: ""} · $value/${CheckInScale.MAX}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    value == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    alert -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.primary
                }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            CheckInScale.VALUES.forEach { option ->
                FilterChip(
                    selected = value == option,
                    onClick = { onValueChange(if (value == option) null else option) },
                    enabled = enabled,
                    label = {
                        Text(
                            text = "$option",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    },
                    shape = ChipShape,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Sizes.touchTarget)
                        .semantics {
                            contentDescription = "$label: $option de ${CheckInScale.MAX}"
                        }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "1 · $lowLabel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${CheckInScale.MAX} · $highLabel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
