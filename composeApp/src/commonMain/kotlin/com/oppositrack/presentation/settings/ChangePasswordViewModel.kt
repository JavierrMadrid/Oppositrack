package com.oppositrack.presentation.settings

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.repository.AuthRepository

data class ChangePasswordState(
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val success: Boolean = false
) : UiState

sealed class ChangePasswordEvent : UiEvent {
    data class CurrentPasswordChanged(val value: String) : ChangePasswordEvent()
    data class NewPasswordChanged(val value: String) : ChangePasswordEvent()
    data class ConfirmPasswordChanged(val value: String) : ChangePasswordEvent()
    data object Submit : ChangePasswordEvent()
    data object ClearError : ChangePasswordEvent()
}

class ChangePasswordViewModel(
    private val authRepository: AuthRepository
) : BaseViewModel<ChangePasswordState, ChangePasswordEvent>() {

    override fun initialState() = ChangePasswordState()

    override fun onEvent(event: ChangePasswordEvent) {
        when (event) {
            is ChangePasswordEvent.CurrentPasswordChanged ->
                updateState { copy(currentPassword = event.value, error = null) }
            is ChangePasswordEvent.NewPasswordChanged ->
                updateState { copy(newPassword = event.value, error = null) }
            is ChangePasswordEvent.ConfirmPasswordChanged ->
                updateState { copy(confirmPassword = event.value, error = null) }
            is ChangePasswordEvent.Submit -> submit()
            is ChangePasswordEvent.ClearError -> updateState { copy(error = null) }
        }
    }

    private fun submit() {
        val s = state.value
        if (s.newPassword != s.confirmPassword) {
            updateState { copy(error = "Las contraseñas nuevas no coinciden") }
            return
        }
        if (s.newPassword.length < 6) {
            updateState { copy(error = "La contraseña debe tener al menos 6 caracteres") }
            return
        }
        updateState { copy(isLoading = true, error = null) }
        launch {
            authRepository.updatePassword(s.currentPassword, s.newPassword).handleResult(
                onSuccess = { updateState { copy(isLoading = false, success = true) } },
                onError = { _, msg ->
                    updateState { copy(isLoading = false, error = msg ?: "Error al cambiar la contraseña") }
                }
            )
        }
    }
}
