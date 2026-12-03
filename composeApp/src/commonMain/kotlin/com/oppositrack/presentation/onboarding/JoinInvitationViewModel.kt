package com.oppositrack.presentation.onboarding

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.InvitationKind
import com.oppositrack.domain.model.invitationKindFor
import com.oppositrack.domain.model.normalizeInvitationCode
import com.oppositrack.domain.usecase.invitation.PendingInvitationHandler

/**
 * Aplica el código de invitación opcional del registro.
 *
 * Si el código existe, se intenta automáticamente. Si falla, el usuario puede
 * reintentar u omitir; omitir limpia el código pendiente para no repetirlo.
 */
class JoinInvitationViewModel(
    private val handler: PendingInvitationHandler
) : BaseViewModel<JoinInvitationState, JoinInvitationEvent>() {

    override fun initialState() = JoinInvitationState()

    init {
        loadAndJoin()
    }

    override fun onEvent(event: JoinInvitationEvent) {
        when (event) {
            JoinInvitationEvent.Retry -> {
                val code = state.value.code
                if (code.isNotBlank()) join(code)
            }
            JoinInvitationEvent.Skip -> skip()
            JoinInvitationEvent.Continue -> updateState { copy(finished = true) }
        }
    }

    private fun loadAndJoin() {
        updateState { copy(isLoading = true, error = null) }

        launch {
            val code = handler.getPendingCode().getOrNull()
            if (code.isNullOrBlank()) {
                updateState { copy(isLoading = false, finished = true) }
                return@launch
            }

            val normalized = normalizeInvitationCode(code)
            updateState {
                copy(
                    code = normalized,
                    kind = invitationKindFor(normalized)
                )
            }
            join(normalized)
        }
    }

    private fun join(code: String) {
        updateState { copy(isLoading = true, error = null) }

        launch {
            handler.joinCurrentUser(code).handleResult(
                onSuccess = { message ->
                    handler.clearPendingCode()
                    updateState {
                        copy(
                            isLoading = false,
                            isSuccess = true,
                            message = message
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            isSuccess = false,
                            error = message ?: "No se pudo usar la invitación"
                        )
                    }
                }
            )
        }
    }

    private fun skip() {
        launch {
            handler.clearPendingCode()
            updateState { copy(finished = true) }
        }
    }
}

data class JoinInvitationState(
    val code: String = "",
    val kind: InvitationKind? = null,
    val isLoading: Boolean = true,
    val isSuccess: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val finished: Boolean = false
) : UiState

sealed class JoinInvitationEvent : UiEvent {
    data object Retry : JoinInvitationEvent()
    data object Skip : JoinInvitationEvent()
    data object Continue : JoinInvitationEvent()
}
