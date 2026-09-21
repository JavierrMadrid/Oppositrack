package com.oppositrack.presentation.auth.register

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.data.repository.EmailAlreadyRegisteredException
import com.oppositrack.domain.usecase.auth.RegisterUseCase

/**
 * ViewModel for Register screen following MVI pattern
 */
class RegisterViewModel(
    private val registerUseCase: RegisterUseCase
) : BaseViewModel<RegisterState, RegisterEvent>() {

    override fun initialState() = RegisterState()

    override fun onEvent(event: RegisterEvent) {
        when (event) {
            is RegisterEvent.NameChanged -> updateState {
                copy(name = event.name, nameError = null)
            }
            is RegisterEvent.EmailChanged -> updateState {
                copy(email = event.email, emailError = null)
            }
            is RegisterEvent.PasswordChanged -> updateState {
                copy(password = event.password, passwordError = null)
            }
            is RegisterEvent.ConfirmPasswordChanged -> updateState {
                copy(confirmPassword = event.confirmPassword, confirmPasswordError = null)
            }
            is RegisterEvent.RoleSelected -> updateState {
                copy(selectedRole = event.role)
            }
            is RegisterEvent.RegisterClicked -> register()
            is RegisterEvent.ErrorDismissed -> updateState {
                copy(errorMessage = null)
            }
        }
    }

    private fun register() {
        val currentState = state.value

        // Clear previous errors
        updateState {
            copy(
                isLoading = true,
                nameError = null,
                emailError = null,
                passwordError = null,
                confirmPasswordError = null,
                errorMessage = null
            )
        }

        launch {
            val result = registerUseCase(
                RegisterUseCase.Params(
                    email = currentState.email,
                    password = currentState.password,
                    confirmPassword = currentState.confirmPassword,
                    name = currentState.name,
                    role = currentState.selectedRole
                )
            )

            result.handleResult(
                onSuccess = { user ->
                    if (user == null) {
                        // Email confirmation required — show "check your email" screen
                        updateState {
                            copy(
                                isLoading = false,
                                awaitingEmailVerification = true
                            )
                        }
                    } else {
                        // Dev mode: session available immediately
                        updateState {
                            copy(
                                isLoading = false,
                                registerSuccess = true,
                                user = user
                            )
                        }
                    }
                },
                onError = { exception, message ->
                    updateState {
                        if (exception is EmailAlreadyRegisteredException) {
                            copy(
                                isLoading = false,
                                emailError = message
                            )
                        } else {
                            copy(
                                isLoading = false,
                                errorMessage = message ?: "Error al registrarse"
                            )
                        }
                    }
                }
            )
        }
    }
}

/**
 * UI State for Register screen
 */
data class RegisterState(
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val selectedRole: UserRole = UserRole.CLIENT,
    val isLoading: Boolean = false,
    val registerSuccess: Boolean = false,
    val awaitingEmailVerification: Boolean = false,
    val user: User? = null,
    val nameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val errorMessage: String? = null
) : UiState

/**
 * User events/intents for Register screen
 */
sealed class RegisterEvent : UiEvent {
    data class NameChanged(val name: String) : RegisterEvent()
    data class EmailChanged(val email: String) : RegisterEvent()
    data class PasswordChanged(val password: String) : RegisterEvent()
    data class ConfirmPasswordChanged(val confirmPassword: String) : RegisterEvent()
    data class RoleSelected(val role: UserRole) : RegisterEvent()
    data object RegisterClicked : RegisterEvent()
    data object ErrorDismissed : RegisterEvent()
}
