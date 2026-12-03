package com.oppositrack.presentation.auth.login

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.User
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.auth.LoginUseCase
import kotlinx.coroutines.delay

/**
 * ViewModel for Login screen following MVI pattern
 */
class LoginViewModel(
    private val loginUseCase: LoginUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase
) : BaseViewModel<LoginState, LoginEvent>() {

    override fun initialState() = LoginState()

    init {
        restoreSession()
    }

    /**
     * Supabase restores the persisted session on startup. If it is valid,
     * skip the login screen and continue into the app.
     */
    private fun restoreSession() {
        launch {
            repeat(3) { attempt ->
                if (attempt > 0) delay(400L * attempt)

                var sessionFound = false
                getCurrentUserUseCase().handleResult(
                    onSuccess = { user ->
                        if (user != null) {
                            sessionFound = true
                            updateState {
                                copy(
                                    loginSuccess = true,
                                    user = user,
                                    isLoading = false
                                )
                            }
                        }
                    },
                    onError = { _, _ -> }
                )

                if (sessionFound) {
                    return@launch
                }
            }
        }
    }

    override fun onEvent(event: LoginEvent) {
        when (event) {
            is LoginEvent.EmailChanged -> updateState { copy(email = event.email, emailError = null) }
            is LoginEvent.PasswordChanged -> updateState { copy(password = event.password, passwordError = null) }
            is LoginEvent.LoginClicked -> login()
            is LoginEvent.ErrorDismissed -> updateState { copy(errorMessage = null) }
            is LoginEvent.SetVerificationEmail -> updateState { copy(verificationEmail = event.email) }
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

    private fun completeGoogleSignIn() {
        updateState { copy(isGoogleLoading = true, errorMessage = null) }
        launch {
            // Pequeña espera para que la sesión quede persistida tras el sign-in
            delay(300)

            var user: User? = null
            var lastError: String? = null
            repeat(5) { attempt ->
                if (user != null) return@repeat
                if (attempt > 0) delay(500L * attempt)
                getCurrentUserUseCase().handleResult(
                    onSuccess = { u -> user = u },
                    onError = { _, msg -> lastError = msg }
                )
            }

            if (user != null) {
                updateState { copy(isGoogleLoading = false, loginSuccess = true, user = user) }
            } else {
                updateState {
                    copy(
                        isGoogleLoading = false,
                        errorMessage = lastError ?: "Error al iniciar sesión con Google"
                    )
                }
            }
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
    val verificationEmail: String? = null
) : UiState {
    val anyLoading: Boolean get() = isLoading || isGoogleLoading
}

sealed class LoginEvent : UiEvent {
    data class EmailChanged(val email: String) : LoginEvent()
    data class PasswordChanged(val password: String) : LoginEvent()
    data object LoginClicked : LoginEvent()
    data object ErrorDismissed : LoginEvent()
    data class SetVerificationEmail(val email: String) : LoginEvent()
    data object GoogleSignInSucceeded : LoginEvent()
    data class GoogleSignInFailed(val message: String) : LoginEvent()
}
