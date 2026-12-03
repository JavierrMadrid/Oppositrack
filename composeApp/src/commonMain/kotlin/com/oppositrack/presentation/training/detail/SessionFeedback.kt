package com.oppositrack.presentation.training.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.ChipShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing

/** Maximum length accepted by the backend for the session notes. */
const val MAX_SESSION_NOTES_LENGTH = 500

/**
 * F-09 · Feedback card shown once the training is completed.
 *
 * - With RPE/notes: shows the effort, its label and the notes.
 * - Without feedback: invites the client to register how it felt.
 * - The trainer can read the feedback but never edit it.
 */
@Composable
fun SessionFeedbackCard(
    rpe: Int?,
    notes: String?,
    canEdit: Boolean,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasFeedback = rpe != null || !notes.isNullOrBlank()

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
                            "¿Cómo te has sentido? Cuéntanoslo para seguir mejorando."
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
 * F-09 · Dialog to register the RPE (1-10) and optional notes of a session.
 *
 * Also used after completing a training: the screen navigates back only when
 * the dialog is closed (save or skip), never while it is open.
 */
@Composable
fun SessionFeedbackDialog(
    initialRpe: Int?,
    initialNotes: String,
    isSaving: Boolean,
    isPostCompletion: Boolean,
    error: String?,
    onSave: (Int?, String?) -> Unit,
    onSkip: () -> Unit
) {
    var rpe by remember { mutableStateOf(initialRpe) }
    var notes by remember { mutableStateOf(initialNotes) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onSkip() },
        title = {
            Text(
                text = if (isPostCompletion) "¡Entrenamiento completado!" else "Sensaciones",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                Text(
                    text = if (isPostCompletion) {
                        "¿Qué tal ha ido? Tu esfuerzo percibido ayuda a ajustar las próximas sesiones."
                    } else {
                        "Registra cómo ha ido la sesión para ver tu evolución."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "Esfuerzo percibido (RPE)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium
                )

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
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = when (rpe) {
                        null -> "Sin registrar · elige del 1 (muy suave) al 10 (máximo)"
                        else -> "${rpeLabel(rpe)} · $rpe/10"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (rpe != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = {
                        if (it.length <= MAX_SESSION_NOTES_LENGTH) notes = it
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Notas (opcional)") },
                    placeholder = { Text("¿Cómo te has sentido? ¿Algo que ajustar?") },
                    minLines = 3,
                    maxLines = 5,
                    enabled = !isSaving,
                    supportingText = {
                        Text(
                            text = "${notes.length}/$MAX_SESSION_NOTES_LENGTH",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.End
                        )
                    }
                )

                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(rpe, notes.trim().ifEmpty { null }) },
                enabled = !isSaving,
                shape = ButtonShape
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Sizes.iconSmall),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Guardar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onSkip, enabled = !isSaving) {
                Text(if (isPostCompletion) "Ahora no" else "Cancelar")
            }
        }
    )
}
