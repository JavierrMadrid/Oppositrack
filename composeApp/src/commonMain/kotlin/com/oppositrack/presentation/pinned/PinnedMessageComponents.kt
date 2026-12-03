package com.oppositrack.presentation.pinned

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing

/**
 * P-08 · tarjeta de gestión del mensaje fijado para la vista del entrenador
 * (ficha del cliente y detalle de grupo).
 *
 * Cubre los cuatro estados de la tarjeta: comprobando, error con reintento,
 * sin mensaje (botón "Fijar mensaje") y con mensaje (contenido, autor y
 * acciones "Editar" / "Desfijar"). Nunca deja que dos estados se solapen.
 */
@Composable
fun TrainerPinnedMessageCard(
    message: PinnedMessage?,
    isLoading: Boolean,
    error: String?,
    actionError: String?,
    onRetry: () -> Unit,
    onPin: () -> Unit,
    onEdit: () -> Unit,
    onUnpin: () -> Unit,
    emptyDescription: String = "Fija un mensaje para que aparezca destacado en Inicio. " +
        "Puedes cambiarlo o quitarlo cuando quieras."
) {
    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.PushPin,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconMedium),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Mensaje fijado",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            when {
                isLoading -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Sizes.iconMedium),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Comprobando el mensaje fijado…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                error != null && message == null -> {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.touchTarget),
                        shape = ButtonShape
                    ) {
                        Text("Reintentar")
                    }
                }

                message != null -> {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = buildString {
                            append(pinnedAuthorLabel(message))
                            append(" · actualizado el ")
                            append(formatPinnedDate(message.updatedAt))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (actionError != null) {
                        Text(
                            text = actionError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                    ) {
                        OutlinedButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = Sizes.touchTarget),
                            shape = ButtonShape
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(Sizes.iconSmall)
                            )
                            Spacer(modifier = Modifier.width(Spacing.xs))
                            Text("Editar")
                        }
                        OutlinedButton(
                            onClick = onUnpin,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = Sizes.touchTarget),
                            shape = ButtonShape,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Text("Desfijar")
                        }
                    }
                }

                else -> {
                    Text(
                        text = emptyDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onPin,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.touchTarget),
                        shape = ButtonShape
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.iconSmall)
                        )
                        Spacer(modifier = Modifier.width(Spacing.sm))
                        Text("Fijar mensaje")
                    }
                }
            }
        }
    }
}

/**
 * P-08 · fijado de un grupo visto desde la ficha del cliente.
 *
 * Es solo informativo: la gestión (editar/desfijar) vive en el detalle del
 * grupo, así que aquí no se ofrecen acciones para no duplicar el flujo.
 */
@Composable
fun GroupPinnedInfoCard(message: PinnedMessage) {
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
                imageVector = Icons.Default.Groups,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconLarge),
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    text = "Mensaje fijado de un grupo",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = "Se gestiona en el detalle del grupo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

/**
 * P-08 · tarjeta destacada del Inicio del cliente.
 *
 * El fijado directo es el principal (tertiaryContainer); los fijados de sus
 * grupos se muestran debajo como información colectiva (secondaryContainer).
 * No tiene acciones: el cliente solo lee.
 */
@Composable
fun ClientPinnedMessagesSection(
    directMessage: PinnedMessage?,
    groupMessages: List<PinnedMessage>
) {
    if (directMessage == null && groupMessages.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        directMessage?.let { ClientPinnedCard(message = it, isForGroup = false) }
        groupMessages.forEach { ClientPinnedCard(message = it, isForGroup = true) }
    }
}

@Composable
private fun ClientPinnedCard(
    message: PinnedMessage,
    isForGroup: Boolean
) {
    val containerColor = if (isForGroup) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val contentColor = if (isForGroup) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }

    ModernCard(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        containerColor = containerColor
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = if (isForGroup) Icons.Default.Groups else Icons.Default.PushPin,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconLarge),
                tint = contentColor
            )
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    text = if (isForGroup) {
                        "Mensaje para tu grupo"
                    } else {
                        "Mensaje de tu entrenador"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor
                )
                Text(
                    text = pinnedAuthorLabel(message) + " · " +
                        formatPinnedDate(message.updatedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor
                )
            }
        }
    }
}

/**
 * P-08 · diálogo compartido para fijar o editar un mensaje.
 *
 * Mismo formulario en la ficha del cliente y en el detalle del grupo:
 * campo multilínea, contador sobre [PinnedMessage.MAX_CONTENT_LENGTH],
 * validación inline (no se puede guardar vacío), estado de guardado y error
 * del caso de uso. El texto se limita en el campo para no enviar de más.
 */
@Composable
fun PinMessageDialog(
    title: String,
    initialContent: String,
    isSaving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var content by remember { mutableStateOf(initialContent) }
    val trimmed = content.trim()

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.PushPin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(
                    value = content,
                    onValueChange = { newValue ->
                        content = newValue.take(PinnedMessage.MAX_CONTENT_LENGTH)
                    },
                    label = { Text("Mensaje") },
                    placeholder = {
                        Text("Ej.: esta semana prioriza descansar y no fuerces el hombro")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    maxLines = 8,
                    enabled = !isSaving,
                    isError = error != null,
                    supportingText = {
                        Text("${content.length} / ${PinnedMessage.MAX_CONTENT_LENGTH}")
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default)
                )

                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Text(
                        text = "Lo verá destacado en su Inicio. Puedes cambiarlo o quitarlo " +
                            "cuando quieras.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(trimmed) },
                enabled = trimmed.isNotEmpty() && !isSaving,
                modifier = Modifier.heightIn(min = Sizes.touchTarget),
                shape = ButtonShape
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Sizes.iconSmall),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(Spacing.sm))
                }
                Text(if (isSaving) "Guardando…" else "Guardar")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving
            ) {
                Text("Cancelar")
            }
        }
    )
}

/**
 * P-08 · confirmación antes de desfijar: el mensaje deja de verse en Inicio.
 */
@Composable
fun UnpinPinnedMessageDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.PushPin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text("Desfijar mensaje") },
        text = {
            Text(
                text = "Dejará de aparecer destacado para sus destinatarios. " +
                    "Podrás volver a fijarlo cuando quieras.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = ButtonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Desfijar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
