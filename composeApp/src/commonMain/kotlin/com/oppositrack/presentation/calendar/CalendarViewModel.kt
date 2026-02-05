package com.oppositrack.presentation.calendar

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.GetMyTrainingsUseCase
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * ViewModel for Calendar screen (CLIENT role)
 *
 * Features:
 * - Shows trainings for selected date
 * - Week strip navigation (7 days)
 * - Month picker modal
 * - FAB to create training
 */
class CalendarViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getMyTrainingsUseCase: GetMyTrainingsUseCase
) : BaseViewModel<CalendarState, CalendarEvent>() {

    override fun initialState() = CalendarState(
        selectedDate = Clock.System.now()
            .toEpochMilliseconds()
            .let { Instant.fromEpochMilliseconds(it) }
            .toLocalDateTime(TimeZone.currentSystemDefault()).date
    )

    init {
        loadTrainings()
    }

    override fun onEvent(event: CalendarEvent) {
        when (event) {
            is CalendarEvent.SelectDate -> {
                updateState { copy(selectedDate = event.date, showMonthPicker = false) }
                loadTrainings()
            }
            CalendarEvent.OpenMonthPicker -> {
                updateState { copy(showMonthPicker = true) }
            }
            CalendarEvent.CloseMonthPicker -> {
                updateState { copy(showMonthPicker = false) }
            }
            is CalendarEvent.CreateTraining -> {
                // Navigation handled by screen
            }
            is CalendarEvent.NavigateToTrainingDetail -> {
                // Navigation handled by screen
            }
            CalendarEvent.Refresh -> {
                loadTrainings()
            }
        }
    }

    private fun loadTrainings() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            // Get current user first
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user == null) {
                        updateState {
                            copy(
                                isLoading = false,
                                error = "Usuario no autenticado"
                            )
                        }
                        return@handleResult
                    }

                    // Get trainings for the user
                    val params = GetMyTrainingsUseCase.Params(
                        clientId = user.id,
                        status = null // Get all trainings regardless of status
                    )
                    val result = getMyTrainingsUseCase(params)
                    result.handleResult(
                        onSuccess = { allTrainings ->
                            // Filter trainings for selected date
                            val trainingsForDate = allTrainings.filter { training ->
                                val trainingDate = training.scheduledDate
                                    .toLocalDateTime(TimeZone.currentSystemDefault()).date
                                trainingDate == state.value.selectedDate
                            }

                            updateState {
                                copy(
                                    trainings = trainingsForDate,
                                    isLoading = false
                                )
                            }
                        },
                        onError = { _, message ->
                            updateState {
                                copy(
                                    isLoading = false,
                                    error = message ?: "Error al cargar entrenamientos"
                                )
                            }
                        }
                    )
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al obtener usuario"
                        )
                    }
                }
            )
        }
    }
}

/**
 * State for Calendar screen
 */
data class CalendarState(
    val selectedDate: LocalDate,
    val trainings: List<Training> = emptyList(),
    val showMonthPicker: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null
) : UiState

/**
 * Events for Calendar screen
 */
sealed class CalendarEvent : UiEvent {
    data class SelectDate(val date: LocalDate) : CalendarEvent()
    data object OpenMonthPicker : CalendarEvent()
    data object CloseMonthPicker : CalendarEvent()
    data class CreateTraining(val date: LocalDate) : CalendarEvent()
    data class NavigateToTrainingDetail(val trainingId: String) : CalendarEvent()
    data object Refresh : CalendarEvent()
}
