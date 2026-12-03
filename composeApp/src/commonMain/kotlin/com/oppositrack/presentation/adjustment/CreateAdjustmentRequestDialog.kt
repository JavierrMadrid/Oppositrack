package com.oppositrack.presentation.adjustment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.AdjustmentReason
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Límite del mensaje, compartido con el caso de uso. */
private val MaxMessageLength = CreateAdjustmentRequestViewModel.MAX_MESSAGE_LENGTH

/**
 * P-07 · diálogo "Pedir ajuste" del cliente.
 *
 * Se abre desde el detalle de un entrenamiento y envía la solicitud anclada a
 * esa sesión ([trainingId]). El motivo es obligatorio; el mensaje, opcional y
 * con contador. Cuando el envío termina, [onSent] avisa a la pantalla para
 * cerrar el diálogo y mostrar el feedback.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateAdjustmentRequestDialog(
    trainingId: String?,
    onDismiss: () -> Unit,
    onSent: () -> Unit,
    viewModel: CreateAdjustmentRequestViewModel = koinViewModel {
        parametersOf(trainingId)
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // El ViewModel vive con la entrada de navegación: al volver a abrir el
    // diálogo se parte de un formulario limpio.
    LaunchedEffect(Unit) {
        viewModel.onEvent(CreateAdjustmentRequestEvent.Reset)
    }

    LaunchedEffect(state.isSent) {
        if (state.isSent) {
            viewModel.onEvent(CreateAdjustmentRequestEvent.Reset)
            onSent()
        }
    }

    AlertDialog(
        onDismissRequest = { if (!state.isSending) onDismiss() },
        title = { Text("Pedir ajuste") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Text(
                    text = "Cuéntale a tu entrenador qué necesitas cambiar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "Motivo",
                    style = MaterialTheme.typography.labelLarge
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    AdjustmentReason.entries.forEach { reason ->
                        FilterChip(
                            selected = state.reason == reason,
                            onClick = {
                                viewModel.onEvent(CreateAdjustmentRequestEvent.SelectReason(reason))
                            },
                            label = { Text(reason.label) },
                            enabled = !state.isSending
                        )
                    }
                }

                OutlinedTextField(
                    value = state.message,
                    onValueChange = {
                        viewModel.onEvent(CreateAdjustmentRequestEvent.MessageChanged(it))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isSending,
                    label = { Text("Mensaje (opcional)") },
                    placeholder = { Text("Ej.: hoy tengo fiebre, ¿lo pasamos a mañana?") },
                    supportingText = {
                        Text("${state.message.length}/$MaxMessageLength")
                    },
                    minLines = 3,
                    maxLines = 6
                )

                if (state.error != null) {
                    Text(
                        text = state.error!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { viewModel.onEvent(CreateAdjustmentRequestEvent.Submit) },
                enabled = state.canSubmit,
                shape = ButtonShape,
                modifier = Modifier.heightIn(min = Sizes.touchTarget)
            ) {
                if (state.isSending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Sizes.iconSmall),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(Sizes.iconSmall)
                    )
                    Text(
                        text = "Enviar",
                        modifier = Modifier.padding(start = Spacing.xs)
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !state.isSending,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Text("Ahora no")
            }
        }
    )
}
