package com.oppositrack.presentation.adjustment

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.AdjustmentReason
import com.oppositrack.domain.usecase.adjustment.CreateAdjustmentRequestUseCase

/**
 * P-07 · formulario "Pedir ajuste" del cliente, anclado a una sesión concreta.
 *
 * Solo gestiona la selección de motivo, el mensaje opcional y el envío. El
 * entrenador destinatario lo resuelve el caso de uso con la sesión, así que la
 * UI no necesita saberlo. Cuando no hay entrenador asignado, el mensaje del
 * caso de uso se muestra tal cual en el diálogo.
 */
class CreateAdjustmentRequestViewModel(
    private val trainingId: String?,
    private val createAdjustmentRequestUseCase: CreateAdjustmentRequestUseCase
) : BaseViewModel<CreateAdjustmentRequestState, CreateAdjustmentRequestEvent>() {

    override fun initialState() = CreateAdjustmentRequestState()

    override fun onEvent(event: CreateAdjustmentRequestEvent) {
        when (event) {
            is CreateAdjustmentRequestEvent.SelectReason -> updateState {
                copy(reason = event.reason, error = null)
            }

            is CreateAdjustmentRequestEvent.MessageChanged -> {
                // El límite se aplica al escribir para no dejar enviar algo que
                // el caso de uso rechazaría; el contador avisa del máximo.
                if (event.message.length <= MAX_MESSAGE_LENGTH) {
                    updateState { copy(message = event.message, error = null) }
                }
            }

            CreateAdjustmentRequestEvent.Submit -> submit()
            CreateAdjustmentRequestEvent.Reset -> updateState { CreateAdjustmentRequestState() }
        }
    }

    private fun submit() {
        val current = state.value
        if (current.isSending) return

        val reason = current.reason
        if (reason == null) {
            updateState { copy(error = "Selecciona un motivo para continuar") }
            return
        }

        updateState { copy(isSending = true, error = null) }

        launch {
            val result = createAdjustmentRequestUseCase(
                CreateAdjustmentRequestUseCase.Params(
                    reason = reason.name,
                    message = current.message.trim().takeIf { it.isNotEmpty() },
                    trainingId = trainingId
                )
            )

            when (result) {
                is Result.Success -> updateState { copy(isSending = false, isSent = true) }
                is Result.Error -> updateState {
                    copy(
                        isSending = false,
                        error = result.message ?: SEND_ERROR
                    )
                }
            }
        }
    }

    companion object {
        const val MAX_MESSAGE_LENGTH = CreateAdjustmentRequestUseCase.MAX_MESSAGE_LENGTH
        private const val SEND_ERROR = "No se pudo enviar la solicitud. Inténtalo de nuevo"
    }
}

data class CreateAdjustmentRequestState(
    val reason: AdjustmentReason? = null,
    val message: String = "",
    val isSending: Boolean = false,
    val isSent: Boolean = false,
    val error: String? = null
) : UiState {
    val canSubmit: Boolean get() = reason != null && !isSending
}

sealed class CreateAdjustmentRequestEvent : UiEvent {
    data class SelectReason(val reason: AdjustmentReason) : CreateAdjustmentRequestEvent()
    data class MessageChanged(val message: String) : CreateAdjustmentRequestEvent()
    data object Submit : CreateAdjustmentRequestEvent()
    data object Reset : CreateAdjustmentRequestEvent()
}
