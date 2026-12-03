package com.oppositrack.presentation.splash

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import kotlinx.coroutines.delay

/**
 * Destino inicial que resuelve el splash tras comprobar la sesión persistida.
 */
enum class SplashDestination {
    MAIN,
    LOGIN
}

/**
 * ViewModel del splash de arranque.
 *
 * Supabase restaura la sesión persistida al iniciar la app, pero puede tardar
 * unos instantes. Este ViewModel sondea la sesión con el mismo patrón de
 * reintentos que usaba el login (3 intentos, 400 ms × intento) y publica el
 * destino en el estado. La navegación la resuelve NavGraph, nunca el ViewModel.
 */
class SplashViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase
) : BaseViewModel<SplashState, SplashEvent>() {

    override fun initialState() = SplashState()

    init {
        resolveDestination()
    }

    override fun onEvent(event: SplashEvent) {
        // El splash no tiene interacción del usuario: solo espera la comprobación.
    }

    private fun resolveDestination() {
        launch {
            repeat(3) { attempt ->
                if (attempt > 0) delay(400L * attempt)

                var sessionFound = false
                getCurrentUserUseCase().handleResult(
                    onSuccess = { user ->
                        if (user != null) {
                            sessionFound = true
                            updateState { copy(destination = SplashDestination.MAIN) }
                        }
                    },
                    onError = { _, _ -> }
                )

                if (sessionFound) {
                    return@launch
                }
            }

            // Sin sesión válida tras agotar los reintentos: al login.
            updateState { copy(destination = SplashDestination.LOGIN) }
        }
    }
}

/**
 * Estado del splash. [destination] es null mientras se comprueba la sesión.
 */
data class SplashState(
    val destination: SplashDestination? = null
) : UiState

/**
 * El splash no recibe eventos de usuario.
 */
sealed class SplashEvent : UiEvent
