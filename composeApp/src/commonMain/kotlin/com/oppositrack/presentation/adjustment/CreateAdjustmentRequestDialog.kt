package com.oppositrack.presentation.adjustment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.AdjustmentReason
import com.oppositrack.presentation.components.AppDialog
import com.oppositrack.presentation.components.AppDialogAction
import com.oppositrack.presentation.components.AppTextField
import com.oppositrack.presentation.components.FormError
import com.oppositrack.presentation.components.FormOptionGroup
import com.oppositrack.presentation.components.FormSection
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
 *
 * El motivo se elige en una lista de opciones, no en chips: cinco motivos
 * cortos se leen mejor en vertical y mantienen el formulario en calma.
 */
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

    AppDialog(
        title = "Pedir ajuste",
        subtitle = "Cuéntale a tu entrenador qué necesitas cambiar.",
        onDismissRequest = { if (!state.isSending) onDismiss() },
        dismissible = !state.isSending,
        primaryAction = AppDialogAction(
            label = if (state.isSending) "Enviando…" else "Enviar",
            onClick = { viewModel.onEvent(CreateAdjustmentRequestEvent.Submit) },
            enabled = state.canSubmit,
            loading = state.isSending
        ),
        secondaryAction = AppDialogAction(
            label = "Ahora no",
            onClick = onDismiss,
            enabled = !state.isSending
        )
    ) {
        FormSection(label = "Motivo") {
            FormOptionGroup(
                options = AdjustmentReason.entries,
                selected = state.reason,
                onSelect = { reason ->
                    viewModel.onEvent(CreateAdjustmentRequestEvent.SelectReason(reason))
                },
                label = { it.label },
                enabled = !state.isSending
            )
        }

        AppTextField(
            value = state.message,
            onValueChange = {
                viewModel.onEvent(CreateAdjustmentRequestEvent.MessageChanged(it))
            },
            label = "Mensaje",
            supportingText = "Opcional",
            counter = "${state.message.length}/$MaxMessageLength",
            placeholder = "Ej.: hoy tengo fiebre, ¿lo pasamos a mañana?",
            enabled = !state.isSending,
            minLines = 3,
            maxLines = 6
        )

        state.error?.let { message ->
            FormError(text = message)
        }
    }
}
