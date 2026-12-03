package com.oppositrack.presentation.auth.register

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.data.repository.EmailAlreadyRegisteredException
import com.oppositrack.domain.model.invitationKindFor
import com.oppositrack.domain.model.normalizeInvitationCode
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
                if (event.role == UserRole.TRAINER) {
                    copy(
                        selectedRole = event.role,
                        invitationCode = "",
                        invitationCodeError = null
                    )
                } else {
                    copy(selectedRole = event.role)
                }
            }
            is RegisterEvent.LegalAcceptedChanged -> updateState {
                copy(acceptedLegal = event.accepted, errorMessage = null)
            }
            is RegisterEvent.InvitationCodeChanged -> updateState {
                copy(
                    invitationCode = normalizeInvitationCode(event.value),
                    invitationCodeError = null,
                    errorMessage = null
                )
            }
            is RegisterEvent.RegisterClicked -> register()
            is RegisterEvent.ErrorDismissed -> updateState {
                copy(errorMessage = null)
            }
        }
    }

    private fun register() {
        val currentState = state.value

        if (!currentState.acceptedLegal) {
            updateState {
                copy(
                    errorMessage = "Debes aceptar los términos y la política de privacidad para crear la cuenta"
                )
            }
            return
        }

        val invitationCode = currentState.invitationCode.trim().uppercase()
        if (invitationCode.isNotEmpty() && invitationKindFor(invitationCode) == null) {
            updateState {
                copy(
                    invitationCodeError = "El código debe tener 6 caracteres (grupo) u 8 (entrenador)"
                )
            }
            return
        }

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
                    role = currentState.selectedRole,
                    acceptedLegal = currentState.acceptedLegal,
                    invitationCode = invitationCode.takeIf { it.isNotBlank() }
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
                                user = user,
                                registeredWithInvitation = invitationCode.isNotBlank()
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
    val acceptedLegal: Boolean = false,
    val invitationCode: String = "",
    val invitationCodeError: String? = null,
    val registeredWithInvitation: Boolean = false,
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
    data class LegalAcceptedChanged(val accepted: Boolean) : RegisterEvent()
    data class InvitationCodeChanged(val value: String) : RegisterEvent()
    data object RegisterClicked : RegisterEvent()
    data object ErrorDismissed : RegisterEvent()
}
