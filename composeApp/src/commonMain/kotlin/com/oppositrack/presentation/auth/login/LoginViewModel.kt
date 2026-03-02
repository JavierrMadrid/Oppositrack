package com.oppositrack.presentation.auth.login

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.User
import com.oppositrack.domain.usecase.auth.LoginUseCase
import com.oppositrack.domain.usecase.auth.SignInWithGoogleUseCase

/**
 * ViewModel for Login screen following MVI pattern
 */
class LoginViewModel(
    private val loginUseCase: LoginUseCase,
    private val signInWithGoogleUseCase: SignInWithGoogleUseCase
) : BaseViewModel<LoginState, LoginEvent>() {

    override fun initialState() = LoginState()

    override fun onEvent(event: LoginEvent) {
        when (event) {
            is LoginEvent.EmailChanged -> updateState {
                copy(email = event.email, emailError = null)
            }
            is LoginEvent.PasswordChanged -> updateState {
                copy(password = event.password, passwordError = null)
            }
            is LoginEvent.LoginClicked -> login()
            is LoginEvent.ErrorDismissed -> updateState {
                copy(errorMessage = null)
            }
            is LoginEvent.SetVerificationEmail -> updateState {
                copy(verificationEmail = event.email)
            }
            is LoginEvent.GoogleSignInSucceeded -> completeGoogleSignIn()
            is LoginEvent.GoogleSignInFailed -> updateState {
                copy(isGoogleLoading = false, errorMessage = event.message)
            }
        }
    }

    private fun login() {
        val currentState = state.value

        updateState {
            copy(
                isLoading = true,
                emailError = null,
                passwordError = null,
                errorMessage = null
            )
        }

        launch {
            loginUseCase(
                LoginUseCase.Params(
                    email = currentState.email,
                    password = currentState.password
                )
            ).handleResult(
                onSuccess = { user ->
                    updateState {
                        copy(
                            isLoading = false,
                            loginSuccess = true,
                            user = user
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            errorMessage = message ?: "Error al iniciar sesión"
                        )
                    }
                }
            )
        }
    }

    /**
     * Llamado por la UI tras [LoginEvent.GoogleSignInSucceeded]:
     * compose-auth ya estableció la sesión → cargamos el perfil.
     */
    private fun completeGoogleSignIn() {
        updateState { copy(isGoogleLoading = true, errorMessage = null) }
        launch {
            signInWithGoogleUseCase().handleResult(
                onSuccess = { user ->
                    updateState {
                        copy(isGoogleLoading = false, loginSuccess = true, user = user)
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isGoogleLoading = false,
                            errorMessage = message ?: "Error al iniciar sesión con Google"
                        )
                    }
                }
            )
        }
    }
}

/**
 * UI State for Login screen
 */
data class LoginState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val isGoogleLoading: Boolean = false,
    val loginSuccess: Boolean = false,
    val user: User? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val errorMessage: String? = null,
    val verificationEmail: String? = null   // set when coming from registration
) : UiState {
    val anyLoading: Boolean get() = isLoading || isGoogleLoading
}

/**
 * User events/intents for Login screen
 */
sealed class LoginEvent : UiEvent {
    data class EmailChanged(val email: String) : LoginEvent()
    data class PasswordChanged(val password: String) : LoginEvent()
    data object LoginClicked : LoginEvent()
    data object ErrorDismissed : LoginEvent()
    data class SetVerificationEmail(val email: String) : LoginEvent()
    /** Enviado por la UI cuando compose-auth completa el flujo de Google con éxito. */
    data object GoogleSignInSucceeded : LoginEvent()
    /** Enviado por la UI cuando compose-auth falla o el usuario cancela. */
    data class GoogleSignInFailed(val message: String) : LoginEvent()
}
