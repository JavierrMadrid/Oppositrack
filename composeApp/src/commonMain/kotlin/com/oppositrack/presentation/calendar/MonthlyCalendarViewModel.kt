package com.oppositrack.presentation.calendar

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.GetMyTrainingsUseCase
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/**
 * ViewModel for the full-screen monthly calendar.
 *
 * Loads all trainings for the current user, filters by displayed month,
 * and groups them by day-of-month for dot rendering.
 *
 * Month navigation (prev/next) reloads the training list filtered to the new month.
 */
class MonthlyCalendarViewModel(
    private val initialYear: Int,
    private val initialMonth: Int,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getMyTrainingsUseCase: GetMyTrainingsUseCase
) : BaseViewModel<MonthlyCalendarState, MonthlyCalendarEvent>() {

    override fun initialState() = MonthlyCalendarState(
        year = initialYear,
        month = initialMonth
    )

    init {
        loadTrainings()
    }

    override fun onEvent(event: MonthlyCalendarEvent) {
        when (event) {
            MonthlyCalendarEvent.PrevMonth -> {
                val newDate = state.value.firstDayOfMonth.plus(-1, DateTimeUnit.MONTH)
                updateState { copy(year = newDate.year, month = newDate.month.number, selectedDay = null, trainingsForSelectedDay = emptyList()) }
                loadTrainings()
            }
            MonthlyCalendarEvent.NextMonth -> {
                val newDate = state.value.firstDayOfMonth.plus(1, DateTimeUnit.MONTH)
                updateState { copy(year = newDate.year, month = newDate.month.number, selectedDay = null, trainingsForSelectedDay = emptyList()) }
                loadTrainings()
            }
            is MonthlyCalendarEvent.SelectDay -> {
                val trainings = state.value.trainingsByDay[event.day] ?: emptyList()
                updateState { copy(selectedDay = event.day, trainingsForSelectedDay = trainings) }
            }
            MonthlyCalendarEvent.Refresh -> loadTrainings()
        }
    }

    private fun loadTrainings() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            val userResult = getCurrentUserUseCase()
            val userId = when (userResult) {
                is Result.Success -> userResult.data?.id
                else -> null
            }
            if (userId == null) {
                updateState { copy(isLoading = false, error = "Usuario no autenticado") }
                return@launch
            }

            val result = getMyTrainingsUseCase(
                GetMyTrainingsUseCase.Params(clientId = userId, status = null)
            )
            result.handleResult(
                onSuccess = { trainings ->
                    val currentState = state.value
                    val filtered = trainings.filter { training ->
                        val d = training.scheduledDate
                            .toLocalDateTime(TimeZone.currentSystemDefault())
                        d.year == currentState.year && d.month.number == currentState.month
                    }
                    val byDay = filtered.groupBy { training ->
                        training.scheduledDate
                            .toLocalDateTime(TimeZone.currentSystemDefault())
                            .day
                    }
                    updateState {
                        copy(
                            trainingsByDay = byDay,
                            trainingsForSelectedDay = if (selectedDay != null) byDay[selectedDay] ?: emptyList() else emptyList(),
                            isLoading = false
                        )
                    }
                },
                onError = { _, message ->
                    updateState { copy(isLoading = false, error = message ?: "Error al cargar entrenamientos") }
                }
            )
        }
    }
}

data class MonthlyCalendarState(
    val year: Int,
    val month: Int,
    val trainingsByDay: Map<Int, List<Training>> = emptyMap(),
    val selectedDay: Int? = null,
    val trainingsForSelectedDay: List<Training> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
) : UiState {

    val firstDayOfMonth: LocalDate get() = LocalDate(year, month, 1)

    val daysInMonth: Int get() {
        val firstOfNextMonth = firstDayOfMonth.plus(1, DateTimeUnit.MONTH)
        return (firstOfNextMonth.toEpochDays() - firstDayOfMonth.toEpochDays()).toInt()
    }

    /** 0 = Monday offset, 6 = Sunday offset (ISO week) */
    val firstDayWeekOffset: Int get() {
        val dow = firstDayOfMonth.dayOfWeek.name
        return when (dow) {
            "MONDAY" -> 0; "TUESDAY" -> 1; "WEDNESDAY" -> 2
            "THURSDAY" -> 3; "FRIDAY" -> 4; "SATURDAY" -> 5
            else -> 6 // SUNDAY
        }
    }

    val monthName: String get() = when (month) {
        1 -> "Enero"; 2 -> "Febrero"; 3 -> "Marzo"; 4 -> "Abril"
        5 -> "Mayo"; 6 -> "Junio"; 7 -> "Julio"; 8 -> "Agosto"
        9 -> "Septiembre"; 10 -> "Octubre"; 11 -> "Noviembre"
        else -> "Diciembre"
    }
}

sealed class MonthlyCalendarEvent : UiEvent {
    data object PrevMonth : MonthlyCalendarEvent()
    data object NextMonth : MonthlyCalendarEvent()
    data class SelectDay(val day: Int) : MonthlyCalendarEvent()
    data object Refresh : MonthlyCalendarEvent()
}
