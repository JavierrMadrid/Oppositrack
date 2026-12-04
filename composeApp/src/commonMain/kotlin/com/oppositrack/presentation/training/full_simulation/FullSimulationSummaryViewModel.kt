package com.oppositrack.presentation.training.full_simulation

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.FullSimulationSummary
import com.oppositrack.domain.model.SimulationScore
import com.oppositrack.domain.usecase.simulation.GetFullSimulationSummaryUseCase
import com.oppositrack.domain.usecase.simulation.GetSimulationScoreUseCase

/**
 * ViewModel de F-04 · resumen global de un simulacro completo y P-14 · nota
 * estimada.
 *
 * Se cargan dos bloques independientes con el mismo `simulationGroupId`:
 * - [GetFullSimulationSummaryUseCase], que pinta el resumen de aptos,
 *   suspendidos y pendientes (F-04).
 * - [GetSimulationScoreUseCase], que calcula la nota estimada, el delta al
 *   corte y el desglose por prueba (P-14).
 *
 * La nota es información secundaria: si falla, el resumen sigue visible y el
 * error se muestra solo en su tarjeta. Por eso [FullSimulationSummaryState]
 * guarda [FullSimulationSummaryState.isScoreLoading] y
 * [FullSimulationSummaryState.scoreError] aparte de la carga principal.
 */
class FullSimulationSummaryViewModel(
    private val clientId: String,
    private val groupId: String,
    private val getFullSimulationSummaryUseCase: GetFullSimulationSummaryUseCase,
    private val getSimulationScoreUseCase: GetSimulationScoreUseCase
) : BaseViewModel<FullSimulationSummaryState, FullSimulationSummaryEvent>() {

    override fun initialState() = FullSimulationSummaryState()

    init {
        load()
    }

    override fun onEvent(event: FullSimulationSummaryEvent) {
        when (event) {
            // La primera carga la lanza init; al volver del detalle de una prueba
            // el ViewModel sigue vivo y este evento actualiza marcas y nota.
            FullSimulationSummaryEvent.Refresh -> {
                val current = state.value
                if (!current.isLoading && !current.isScoreLoading) load()
            }
        }
    }

    private fun load() {
        updateState {
            copy(
                isLoading = true,
                error = null,
                isScoreLoading = true,
                scoreError = null
            )
        }
        loadSummary()
        loadScore()
    }

    private fun loadSummary() {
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

    private fun loadScore() {
        launch {
            val scoreResult = getSimulationScoreUseCase(
                GetSimulationScoreUseCase.Params(simulationGroupId = groupId)
            )

            when (scoreResult) {
                is Result.Success -> updateState {
                    copy(
                        isScoreLoading = false,
                        score = scoreResult.data,
                        scoreError = null
                    )
                }
                is Result.Error -> updateState {
                    copy(
                        isScoreLoading = false,
                        score = null,
                        scoreError = scoreResult.message
                            ?: "No pudimos calcular la nota estimada. Inténtalo de nuevo."
                    )
                }
            }
        }
    }
}

/**
 * Estado del resumen global.
 *
 * [score] puede ser null mientras carga o si el cálculo falla, sin afectar a
 * [summary]. [scoreError] solo describe el fallo de la nota.
 */
data class FullSimulationSummaryState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val summary: FullSimulationSummary? = null,
    val isScoreLoading: Boolean = true,
    val scoreError: String? = null,
    val score: SimulationScore? = null
) : UiState

sealed class FullSimulationSummaryEvent : UiEvent {
    data object Refresh : FullSimulationSummaryEvent()
}
