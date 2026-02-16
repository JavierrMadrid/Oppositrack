package com.oppositrack.presentation.trainer.invite

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.TrainerInvitation
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.trainer.CancelInvitationUseCase
import com.oppositrack.domain.usecase.trainer.GetPendingInvitationsUseCase
import com.oppositrack.domain.usecase.trainer.InviteClientByEmailUseCase

/**
 * ViewModel for InviteClient screen (TRAINER only)
 *
 * Features:
 * - Send client invitations by email
 * - View pending invitations
 * - Cancel pending invitations
 * - Real-time validation and error handling
 */
class InviteClientViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val inviteClientByEmailUseCase: InviteClientByEmailUseCase,
    private val getPendingInvitationsUseCase: GetPendingInvitationsUseCase,
    private val cancelInvitationUseCase: CancelInvitationUseCase
) : BaseViewModel<InviteClientState, InviteClientEvent>() {

    override fun initialState() = InviteClientState()

    init {
        loadPendingInvitations()
    }

    override fun onEvent(event: InviteClientEvent) {
        when (event) {
            is InviteClientEvent.EmailChanged -> {
                updateState {
                    copy(
                        email = event.email,
                        error = null
                    )
                }
            }
            is InviteClientEvent.MessageChanged -> {
                updateState {
                    copy(
                        message = event.message,
                        error = null
                    )
                }
            }
            InviteClientEvent.SendInvitation -> sendInvitation()
            is InviteClientEvent.CancelInvitation -> cancelInvitation(event.invitationId)
            InviteClientEvent.ClearSuccess -> {
                updateState { copy(successMessage = null) }
            }
            InviteClientEvent.Refresh -> loadPendingInvitations()
        }
    }

    private fun loadPendingInvitations() {
        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        val invitationsResult = getPendingInvitationsUseCase(user.id)
                        invitationsResult.handleResult(
                            onSuccess = { invitations ->
                                updateState {
                                    copy(pendingInvitations = invitations)
                                }
                            },
                            onError = { _, message ->
                                updateState {
                                    copy(error = message ?: "Error al cargar invitaciones")
                                }
                            }
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(error = message ?: "Error al obtener usuario")
                    }
                }
            )
        }
    }

    private fun sendInvitation() {
        val currentState = state.value

        // Validate email
        if (currentState.email.isBlank()) {
            updateState {
                copy(error = "Por favor ingresa un email")
            }
            return
        }

        updateState {
            copy(
                isSending = true,
                error = null,
                successMessage = null
            )
        }

        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        val params = InviteClientByEmailUseCase.Params(
                            trainerId = user.id,
                            clientEmail = currentState.email,
                            message = currentState.message.ifBlank { null }
                        )

                        val result = inviteClientByEmailUseCase(params)
                        result.handleResult(
                            onSuccess = { invitation ->
                                updateState {
                                    copy(
                                        isSending = false,
                                        email = "",
                                        message = "",
                                        successMessage = "Invitación enviada a ${invitation.clientEmail}",
                                        pendingInvitations = pendingInvitations + invitation
                                    )
                                }
                            },
                            onError = { _, message ->
                                updateState {
                                    copy(
                                        isSending = false,
                                        error = message ?: "Error al enviar invitación"
                                    )
                                }
                            }
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSending = false,
                            error = message ?: "Error al obtener usuario"
                        )
                    }
                }
            )
        }
    }

    private fun cancelInvitation(invitationId: String) {
        launch {
            val result = cancelInvitationUseCase(invitationId)
            result.handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            pendingInvitations = pendingInvitations.filter { it.id != invitationId },
                            successMessage = "Invitación cancelada"
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(error = message ?: "Error al cancelar invitación")
                    }
                }
            )
        }
    }
}

/**
 * State for InviteClient screen
 */
data class InviteClientState(
    val email: String = "",
    val message: String = "",
    val pendingInvitations: List<TrainerInvitation> = emptyList(),
    val isLoading: Boolean = false,
    val isSending: Boolean = false,
    val successMessage: String? = null,
    val error: String? = null
) : UiState

/**
 * Events for InviteClient screen
 */
sealed class InviteClientEvent : UiEvent {
    data class EmailChanged(val email: String) : InviteClientEvent()
    data class MessageChanged(val message: String) : InviteClientEvent()
    data object SendInvitation : InviteClientEvent()
    data class CancelInvitation(val invitationId: String) : InviteClientEvent()
    data object ClearSuccess : InviteClientEvent()
    data object Refresh : InviteClientEvent()
}
