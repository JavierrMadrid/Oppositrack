package com.oppositrack.presentation.result

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.TestResultInput
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.createEmptyInput
import com.oppositrack.domain.model.formatResult
import com.oppositrack.domain.usecase.progress.RecordTestResultUseCase

/**
 * ViewModel for RecordResultScreen
 * Handles recording physical test results
 */
class RecordResultViewModel(
    private val recordTestResultUseCase: RecordTestResultUseCase,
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
    val success: Boolean
) : UiState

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
