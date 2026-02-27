package com.oppositrack.presentation.group.preview

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.group.GetGroupByInvitationCodeUseCase
import com.oppositrack.domain.usecase.group.JoinGroupByCodeUseCase

/**
 * ViewModel for GroupPreview screen.
 * Loads group info by invitation code and handles the join action.
 */
class GroupPreviewViewModel(
    private val invitationCode: String,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getGroupByInvitationCodeUseCase: GetGroupByInvitationCodeUseCase,
    private val joinGroupByCodeUseCase: JoinGroupByCodeUseCase
) : BaseViewModel<GroupPreviewState, GroupPreviewEvent>() {

    override fun initialState() = GroupPreviewState(invitationCode = invitationCode)

    init {
        loadGroupPreview()
    }

    override fun onEvent(event: GroupPreviewEvent) {
        when (event) {
            GroupPreviewEvent.JoinGroup -> joinGroup()
            GroupPreviewEvent.ClearJoinedFlag -> updateState { copy(joined = false) }
        }
    }

    private fun loadGroupPreview() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            val result = getGroupByInvitationCodeUseCase(
                GetGroupByInvitationCodeUseCase.Params(invitationCode)
            )
            result.handleResult(
                onSuccess = { group ->
                    updateState { copy(group = group, isLoading = false) }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Código de invitación no válido"
                        )
                    }
                }
            )
        }
    }

    private fun joinGroup() {
        updateState { copy(isJoining = true, error = null) }
        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user == null) {
                        updateState { copy(isJoining = false, error = "Usuario no autenticado") }
                        return@handleResult
                    }
                    val result = joinGroupByCodeUseCase(
                        JoinGroupByCodeUseCase.Params(
                            clientId = user.id,
                            invitationCode = invitationCode
                        )
                    )
                    result.handleResult(
                        onSuccess = {
                            updateState { copy(isJoining = false, joined = true) }
                        },
                        onError = { _, message ->
                            updateState {
                                copy(
                                    isJoining = false,
                                    error = message ?: "No se pudo unir al grupo"
                                )
                            }
                        }
                    )
                },
                onError = { _, message ->
                    updateState {
                        copy(isJoining = false, error = message ?: "Error al obtener usuario")
                    }
                }
            )
        }
    }
}

data class GroupPreviewState(
    val invitationCode: String,
    val group: TrainerGroup? = null,
    val isLoading: Boolean = true,
    val isJoining: Boolean = false,
    val joined: Boolean = false,
    val error: String? = null
) : UiState

sealed class GroupPreviewEvent : UiEvent {
    data object JoinGroup : GroupPreviewEvent()
    data object ClearJoinedFlag : GroupPreviewEvent()
}
