package com.oppositrack.presentation.training.full_simulation

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.FullSimulationSummary
import com.oppositrack.domain.usecase.simulation.GetFullSimulationSummaryUseCase

/**
 * ViewModel de F-04 · resumen global de un simulacro completo.
 *
 * [GetFullSimulationSummaryUseCase] devuelve el resumen ya enlazado con cada
 * entrenamiento ([com.oppositrack.domain.model.FullSimulationTestSummary.trainingId])
 * y su unidad de medida, así que aquí basta con una única llamada: no hay
 * búsquedas por prueba ni consultas adicionales para pintar el botón "Abrir" o
 * formatear la marca.
 */
class FullSimulationSummaryViewModel(
    private val clientId: String,
    private val groupId: String,
    private val getFullSimulationSummaryUseCase: GetFullSimulationSummaryUseCase
) : BaseViewModel<FullSimulationSummaryState, FullSimulationSummaryEvent>() {

    override fun initialState() = FullSimulationSummaryState()

    init {
        load()
    }

    override fun onEvent(event: FullSimulationSummaryEvent) {
        when (event) {
            // La primera carga la lanza init; al volver del detalle de una prueba
            // el ViewModel sigue vivo y este evento actualiza las marcas.
            FullSimulationSummaryEvent.Refresh -> if (!state.value.isLoading) load()
        }
    }

    private fun load() {
        updateState { copy(isLoading = true, error = null) }

        launch {
            val summaryResult = getFullSimulationSummaryUseCase(
                GetFullSimulationSummaryUseCase.Params(
                    clientId = clientId,
                    groupId = groupId
                )
            )

            when (summaryResult) {
                is Result.Success -> updateState {
                    copy(
                        isLoading = false,
                        summary = summaryResult.data,
                        error = null
                    )
                }
                is Result.Error -> updateState {
                    copy(
                        isLoading = false,
                        error = summaryResult.message
                            ?: "No pudimos cargar el resumen del simulacro. Inténtalo de nuevo."
                    )
                }
            }
        }
    }
}

/**
 * Estado del resumen global.
 */
data class FullSimulationSummaryState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val summary: FullSimulationSummary? = null
) : UiState

sealed class FullSimulationSummaryEvent : UiEvent {
    data object Refresh : FullSimulationSummaryEvent()
}
