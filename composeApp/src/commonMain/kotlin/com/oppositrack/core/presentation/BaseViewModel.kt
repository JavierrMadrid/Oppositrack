package com.oppositrack.core.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oppositrack.core.util.Result
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Base ViewModel following MVI pattern
 * @param State: The UI state
 * @param Event: User events/intents
 */
abstract class BaseViewModel<State : UiState, Event : UiEvent> : ViewModel() {

    private val _state by lazy { MutableStateFlow(initialState()) }
    val state: StateFlow<State> by lazy { _state.asStateFlow() }

    protected abstract fun initialState(): State

    protected fun updateState(update: State.() -> State) {
        // Actualización atómica: varias corrutinas (cargas en paralelo,
        // observadores y acciones del usuario) pueden escribir a la vez desde
        // hilos distintos. Con `value = value.update()` una escritura podía
        // pisar el campo que acababa de escribir otra.
        _state.update { it.update() }
    }

    abstract fun onEvent(event: Event)

    protected fun launch(block: suspend CoroutineScope.() -> Unit): Job {
        return viewModelScope.launch(block = block)
    }

    protected suspend fun <T> Result<T>.handleResult(
        onSuccess: suspend (T) -> Unit,
        onError: suspend (Throwable, String?) -> Unit = { _, _ -> }
    ) {
        when (this) {
            is Result.Success -> onSuccess(data)
            is Result.Error -> onError(exception, message)
        }
    }
}

/**
 * Marker interface for UI states
 */
interface UiState

/**
 * Marker interface for UI events (user intents)
 */
interface UiEvent

/**
 * Common loading state wrapper
 */
data class LoadingState<T>(
    val isLoading: Boolean = false,
    val data: T? = null,
    val error: String? = null
) {
    val hasError: Boolean get() = error != null
    val hasData: Boolean get() = data != null
}
