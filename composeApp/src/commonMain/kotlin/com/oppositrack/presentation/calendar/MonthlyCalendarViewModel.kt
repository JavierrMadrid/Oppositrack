package com.oppositrack.presentation.calendar

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.GetMyTrainingsBasicUseCase
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * ViewModel for the full-screen monthly calendar.
 *
 * Loads all trainings for the current user, filters by displayed month,
 * and groups them by day-of-month for dot/text rendering.
 *
 * Month navigation (prev/next) re-filters from the in-memory cache (TTL 5 min).
 * A new network request is only made when the cache is stale or missing.
 */
class MonthlyCalendarViewModel(
    private val initialYear: Int,
    private val initialMonth: Int,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getMyTrainingsBasicUseCase: GetMyTrainingsBasicUseCase
) : BaseViewModel<MonthlyCalendarState, MonthlyCalendarEvent>() {

    companion object {
        private const val CACHE_TTL_MS = 5 * 60 * 1000L
        private var cachedAt: Instant? = null
        private var cachedUserId: String? = null
        private var cachedTrainings: List<Training>? = null

        private fun isCacheValid(userId: String): Boolean {
            val at = cachedAt ?: return false
            val ageMs = (Clock.System.now() - at).inWholeMilliseconds
            return cachedUserId == userId && ageMs < CACHE_TTL_MS
        }

        fun invalidateCache() {
            cachedAt = null
            cachedUserId = null
            cachedTrainings = null
        }
    }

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
                updateState { copy(year = newDate.year, month = newDate.month.number) }
                applyCurrentMonthFilter()
            }
            MonthlyCalendarEvent.NextMonth -> {
                val newDate = state.value.firstDayOfMonth.plus(1, DateTimeUnit.MONTH)
                updateState { copy(year = newDate.year, month = newDate.month.number) }
                applyCurrentMonthFilter()
            }
            MonthlyCalendarEvent.Refresh -> {
                invalidateCache()
                loadTrainings()
            }
        }
    }

    /**
     * Re-filter the cached training list for the current month without a network call.
     * Falls back to a network load if the cache is stale.
     */
    private fun applyCurrentMonthFilter() {
        val cached = cachedTrainings
        val cachedUser = cachedUserId
        if (cached != null && cachedUser != null && isCacheValid(cachedUser)) {
            filterAndUpdateState(cached)
        } else {
            loadTrainings()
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

            // Use cache if valid
            val cached = cachedTrainings
            if (cached != null && isCacheValid(userId)) {
                filterAndUpdateState(cached)
                return@launch
            }

            // Fetch from network (lightweight — no exercises/comments/attachments)
            val result = getMyTrainingsBasicUseCase(
                GetMyTrainingsBasicUseCase.Params(clientId = userId, status = null)
            )
            result.handleResult(
                onSuccess = { trainings ->
                    // Populate cache
                    cachedAt = Clock.System.now()
                    cachedUserId = userId
                    cachedTrainings = trainings
                    filterAndUpdateState(trainings)
                },
                onError = { _, message ->
                    updateState { copy(isLoading = false, error = message ?: "Error al cargar entrenamientos") }
                }
            )
        }
    }

    private fun filterAndUpdateState(allTrainings: List<Training>) {
        val currentState = state.value
        val filtered = allTrainings.filter { training ->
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
                isLoading = false
            )
        }
    }
}

data class MonthlyCalendarState(
    val year: Int,
    val month: Int,
    val trainingsByDay: Map<Int, List<Training>> = emptyMap(),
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
    data object Refresh : MonthlyCalendarEvent()
}
