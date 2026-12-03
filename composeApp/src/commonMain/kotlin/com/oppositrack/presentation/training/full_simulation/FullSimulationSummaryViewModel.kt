package com.oppositrack.presentation.training.full_simulation

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.FullSimulationSummary
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.usecase.opposition.GetPhysicalTestByIdUseCase
import com.oppositrack.domain.usecase.simulation.GetFullSimulationSummaryUseCase
import com.oppositrack.domain.usecase.training.GetMyTrainingsUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * ViewModel de F-04 · resumen global de un simulacro completo.
 *
 * Carga en paralelo el resumen (que ya trae marcas y aptos) y los entrenamientos
 * del cliente para poder ofrecer "Abrir" en cada prueba. El resumen no incluye
 * el trainingId ni la unidad de medida, así que:
 * - el training se resuelve filtrando por `simulationGroupId` y `physicalTestId`;
 * - la unidad se resuelve con [GetPhysicalTestByIdUseCase] para poder formatear la marca.
 *
 * Si falla la carga de entrenamientos o de unidades, el resumen se muestra igual:
 * esas filas quedan sin botón "Abrir" o sin unidad.
 */
class FullSimulationSummaryViewModel(
    private val clientId: String,
    private val groupId: String,
    private val getFullSimulationSummaryUseCase: GetFullSimulationSummaryUseCase,
    private val getMyTrainingsUseCase: GetMyTrainingsUseCase,
    private val getPhysicalTestByIdUseCase: GetPhysicalTestByIdUseCase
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
            val summaryDeferred = async {
                getFullSimulationSummaryUseCase(
                    GetFullSimulationSummaryUseCase.Params(
                        clientId = clientId,
                        groupId = groupId
                    )
                )
            }
            val trainingsDeferred = async {
                getMyTrainingsUseCase(GetMyTrainingsUseCase.Params(clientId = clientId))
            }

            val summaryResult = summaryDeferred.await()
            val trainings = trainingsDeferred.await()
                .getOrNull()
                .orEmpty()
                .filter { it.simulationGroupId == groupId }

            val trainingIdByTestId = trainings
                .mapNotNull { training ->
                    training.physicalTestId?.let { testId -> testId to training.id }
                }
                .toMap()

            val unitByTestId = when (summaryResult) {
                is Result.Success -> loadUnits(
                    summaryResult.data.tests.mapNotNull { it.testId }.distinct()
                )
                is Result.Error -> emptyMap()
            }

            when (summaryResult) {
                is Result.Success -> updateState {
                    copy(
                        isLoading = false,
                        summary = summaryResult.data,
                        trainingIdByTestId = trainingIdByTestId,
                        unitByTestId = unitByTestId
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

    private suspend fun loadUnits(testIds: List<String>): Map<String, TestUnit> {
        if (testIds.isEmpty()) return emptyMap()

        return coroutineScope {
            val lookups = testIds.map { testId ->
                testId to async {
                    getPhysicalTestByIdUseCase(testId).getOrNull()?.measurementUnit
                }
            }

            val units = mutableMapOf<String, TestUnit>()
            lookups.forEach { (testId, deferred) ->
                deferred.await()?.let { unit -> units[testId] = unit }
            }
            units
        }
    }
}

/**
 * Estado del resumen global.
 */
data class FullSimulationSummaryState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val summary: FullSimulationSummary? = null,
    /** physicalTestId → trainingId, para el botón "Abrir". */
    val trainingIdByTestId: Map<String, String> = emptyMap(),
    /** physicalTestId → unidad de medida, para formatear la marca. */
    val unitByTestId: Map<String, TestUnit> = emptyMap()
) : UiState

sealed class FullSimulationSummaryEvent : UiEvent {
    data object Refresh : FullSimulationSummaryEvent()
}
