package com.oppositrack.presentation.result

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.TestResultInput
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.createEmptyInput
import com.oppositrack.domain.model.formatResult
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.goal.GetTestGoalsUseCase
import com.oppositrack.domain.usecase.progress.GetHistoricalResultsUseCase
import com.oppositrack.domain.usecase.progress.RecordTestResultUseCase
import com.oppositrack.presentation.stats.ResultDelta
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * ViewModel for RecordResultScreen
 * Handles recording physical test results
 *
 * Además del formulario, carga el contexto de la prueba (mejor marca, marca
 * anterior y objetivo personal) para que la pantalla pueda mostrar el récord y
 * el delta en vivo. Esa carga es opcional: si falla, el guardado sigue
 * funcionando exactamente igual.
 */
class RecordResultViewModel(
    private val recordTestResultUseCase: RecordTestResultUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getHistoricalResultsUseCase: GetHistoricalResultsUseCase,
    private val getTestGoalsUseCase: GetTestGoalsUseCase,
    private val physicalTestId: String,
    private val testName: String,
    private val testUnit: TestUnit,
    private val trainingId: String? = null
) : BaseViewModel<RecordResultState, RecordResultEvent>() {

    override fun initialState(): RecordResultState {
        return RecordResultState(
            physicalTestId = physicalTestId,
            testName = testName,
            testUnit = testUnit,
            trainingId = trainingId,
            resultInput = testUnit.createEmptyInput(),
            notes = "",
            isLoading = false,
            error = null,
            success = false
        )
    }

    init {
        loadBaseline()
    }

    override fun onEvent(event: RecordResultEvent) {
        when (event) {
            is RecordResultEvent.UpdateTimeResult -> {
                updateState {
                    copy(
                        resultInput = TestResultInput.TimeResult(
                            hours = event.hours,
                            minutes = event.minutes,
                            seconds = event.seconds,
                            milliseconds = event.milliseconds
                        )
                    )
                }
            }
            is RecordResultEvent.UpdateRepetitionResult -> {
                updateState {
                    copy(
                        resultInput = TestResultInput.RepetitionResult(
                            count = event.count
                        )
                    )
                }
            }
            is RecordResultEvent.UpdateDistanceResult -> {
                updateState {
                    copy(
                        resultInput = TestResultInput.DistanceResult(
                            meters = event.meters
                        )
                    )
                }
            }
            is RecordResultEvent.UpdatePointsResult -> {
                updateState {
                    copy(
                        resultInput = TestResultInput.PointsResult(
                            points = event.points
                        )
                    )
                }
            }
            is RecordResultEvent.UpdateCentimetersResult -> {
                updateState {
                    copy(
                        resultInput = TestResultInput.CentimetersResult(
                            centimeters = event.centimeters
                        )
                    )
                }
            }
            is RecordResultEvent.UpdateNotes -> {
                updateState {
                    copy(notes = event.notes)
                }
            }
            is RecordResultEvent.UpdatePassed -> {
                updateState {
                    copy(passed = event.passed)
                }
            }
            RecordResultEvent.SaveResult -> saveResult()
            RecordResultEvent.ClearError -> {
                updateState {
                    copy(error = null)
                }
            }
        }
    }

    /**
     * Carga el historial de la prueba y el objetivo personal del usuario.
     *
     * Ambas llamadas van en paralelo y ninguna es bloqueante: si fallan, la
     * tarjeta protagonista muestra "Sin datos previos" y el formulario se
     * comporta como antes.
     */
    private fun loadBaseline() {
        if (physicalTestId.isBlank()) {
            updateState { copy(baselineLoading = false) }
            return
        }

        launch {
            updateState { copy(baselineLoading = true, baselineError = null) }

            val user = getCurrentUserUseCase().getOrNull()
            if (user == null) {
                updateState {
                    copy(
                        baselineLoading = false,
                        baselineError = "No se pudieron cargar tus datos"
                    )
                }
                return@launch
            }

            val (historyResult, goalsResult) = coroutineScope {
                val history = async {
                    getHistoricalResultsUseCase(
                        GetHistoricalResultsUseCase.Params(
                            clientId = user.id,
                            physicalTestId = physicalTestId
                        )
                    )
                }
                val goals = async {
                    getTestGoalsUseCase(GetTestGoalsUseCase.Params(clientId = user.id))
                }
                history.await() to goals.await()
            }

            val history = historyResult.getOrNull()
            val goal = goalsResult.getOrNull()
                ?.firstOrNull { it.physicalTestId == physicalTestId }
                ?.targetValue
                ?.takeIf { it > 0.0 }

            updateState {
                copy(
                    bestValue = history?.let { results ->
                        bestValueOf(results.map { result -> result.value }, testUnit)
                    },
                    previousValue = history
                        ?.maxByOrNull { result -> result.recordedDate }
                        ?.value
                        ?.takeIf { it > 0.0 },
                    personalGoal = goal,
                    baselineLoading = false,
                    baselineError = if (history == null) {
                        "No se pudieron cargar tus marcas anteriores"
                    } else {
                        null
                    }
                )
            }
        }
    }

    private fun saveResult() {
        val currentState = state.value
        val rawValue = currentState.resultInput.rawValue

        // Validate input
        if (rawValue <= 0) {
            updateState {
                copy(error = "Por favor, introduce un resultado válido")
            }
            return
        }

        updateState { copy(isLoading = true, error = null) }

        launch {
            val result = recordTestResultUseCase(
                RecordTestResultUseCase.Params(
                    clientId = "", // Will be resolved from auth context in use case/repository
                    physicalTestId = currentState.physicalTestId,
                    trainingId = currentState.trainingId,
                    value = rawValue,
                    passed = currentState.passed,
                    notes = currentState.notes.ifBlank { null }
                )
            )

            result.handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            isLoading = false,
                            success = true,
                            error = null
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al guardar el resultado"
                        )
                    }
                }
            )
        }
    }

    fun getFormattedResult(): String {
        return state.value.resultInput.formatResult()
    }
}

/**
 * State for RecordResultScreen
 *
 * `bestValue`, `previousValue` y `personalGoal` son el contexto de la prueba
 * (pueden faltar). `wouldBeRecord` y `delta` se derivan del valor que el
 * usuario está escribiendo, así que se actualizan solos en cada pulsación.
 */
data class RecordResultState(
    val physicalTestId: String,
    val testName: String,
    val testUnit: TestUnit,
    val trainingId: String?,
    val resultInput: TestResultInput,
    val notes: String,
    val passed: Boolean = false,
    val isLoading: Boolean,
    val error: String?,
    val success: Boolean,
    val bestValue: Double? = null,
    val previousValue: Double? = null,
    val personalGoal: Double? = null,
    val baselineLoading: Boolean = true,
    val baselineError: String? = null
) : UiState {

    /** Valor que se guardaría ahora mismo, en la unidad base de la prueba. */
    val currentValue: Double
        get() = resultInput.rawValue

    /** Hay una cifra válida escrita en el formulario. */
    val hasResult: Boolean
        get() = currentValue > 0.0 && currentValue.isFinite()

    /** ¿La cifra actual superaría la mejor marca conocida? */
    val wouldBeRecord: Boolean
        get() = isNewRecord(current = currentValue, best = bestValue, unit = testUnit)

    /** Diferencia en vivo respecto a la marca anterior. */
    val delta: ResultDelta?
        get() = resultDelta(previous = previousValue, current = currentValue, unit = testUnit)

    /** Hay al menos una marca conocida de esta prueba. */
    val hasBaseline: Boolean
        get() = bestValue != null || previousValue != null

    /** Avance (0..1) hacia el objetivo personal, si existe. */
    val goalProgress: Float?
        get() = goalProgressFraction(current = currentValue, goal = personalGoal, unit = testUnit)

    /** La carga de contexto falló: se muestra "Sin datos previos". */
    val baselineUnavailable: Boolean
        get() = !baselineLoading && baselineError != null && !hasBaseline
}

/**
 * Events for RecordResultScreen
 */
sealed interface RecordResultEvent : UiEvent {
    data class UpdateTimeResult(
        val hours: Int,
        val minutes: Int,
        val seconds: Int,
        val milliseconds: Int
    ) : RecordResultEvent

    data class UpdateRepetitionResult(val count: Int) : RecordResultEvent
    data class UpdateDistanceResult(val meters: Double) : RecordResultEvent
    data class UpdatePointsResult(val points: Double) : RecordResultEvent
    data class UpdateCentimetersResult(val centimeters: Double) : RecordResultEvent
    data class UpdateNotes(val notes: String) : RecordResultEvent
    data class UpdatePassed(val passed: Boolean) : RecordResultEvent
    data object SaveResult : RecordResultEvent
    data object ClearError : RecordResultEvent
}
