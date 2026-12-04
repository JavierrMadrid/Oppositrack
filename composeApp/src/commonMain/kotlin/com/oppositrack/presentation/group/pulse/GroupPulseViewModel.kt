package com.oppositrack.presentation.group.pulse

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.GroupPulse
import com.oppositrack.domain.usecase.group.GetGroupPulseUseCase

/**
 * P-18 · pulso diario del grupo visto por el cliente que pertenece a él.
 *
 * Solo lectura: cuántos miembros entrenan hoy, cuántos han completado, el
 * reto colectivo activo y el mensaje fijado del grupo. No hay ranking ni
 * resultados individuales.
 */
class GroupPulseViewModel(
    private val groupId: String,
    private val getGroupPulseUseCase: GetGroupPulseUseCase
) : BaseViewModel<GroupPulseState, GroupPulseEvent>() {

    override fun initialState() = GroupPulseState(groupId = groupId)

    init {
        loadPulse()
    }

    override fun onEvent(event: GroupPulseEvent) {
        when (event) {
            GroupPulseEvent.Refresh -> loadPulse(showLoading = state.value.pulse == null)
            GroupPulseEvent.ErrorShown -> updateState { copy(error = null) }
        }
    }

    private fun loadPulse(showLoading: Boolean = true) {
        updateState {
            copy(
                isLoading = showLoading,
                isRefreshing = !showLoading,
                error = null
            )
        }

        launch {
            getGroupPulseUseCase(
                GetGroupPulseUseCase.Params(groupId = groupId)
            ).handleResult(
                onSuccess = { pulse ->
                    updateState {
                        copy(
                            pulse = pulse,
                            isLoading = false,
                            isRefreshing = false,
                            error = null
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            isRefreshing = false,
                            error = message ?: "No se pudo cargar el pulso del grupo"
                        )
                    }
                }
            )
        }
    }
}

/**
 * Estado del pulso del cliente.
 *
 * [isLoading] es la primera carga (pantalla completa); [isRefreshing] es una
 * recarga con contenido ya visible (no tapa la tarjeta).
 */
data class GroupPulseState(
    val groupId: String,
    val pulse: GroupPulse? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null
) : UiState {
    val hasChallenge: Boolean
        get() = pulse?.activeChallenge != null
}

sealed class GroupPulseEvent : UiEvent {
    data object Refresh : GroupPulseEvent()
    data object ErrorShown : GroupPulseEvent()
}
