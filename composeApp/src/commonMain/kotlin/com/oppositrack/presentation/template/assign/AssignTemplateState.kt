package com.oppositrack.presentation.template.assign

import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.TrainingTemplate
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/**
 * Modo de asignación: una fecha concreta o una plantilla repetida durante
 * varias semanas (P-12).
 */
enum class AssignMode {
    SINGLE_DATE,
    WEEKS
}

/**
 * Resultado de una asignación por semanas, listo para el diálogo de cierre.
 */
data class WeekAssignSummary(
    val createdCount: Int,
    val dates: List<LocalDate>,
    val failedDates: List<LocalDate>
) {
    /** Fechas que sí se asignaron, en orden cronológico. */
    val succeededDates: List<LocalDate>
        get() = dates.filterNot { it in failedDates }

    val hasFailures: Boolean
        get() = failedDates.isNotEmpty()
}

/**
 * State for Assign Template screen
 */
data class AssignTemplateState(
    val template: TrainingTemplate? = null,
    val clients: List<User> = emptyList(),
    val groups: List<TrainerGroup> = emptyList(),
    val selectedClientIds: Set<String> = emptySet(),
    val selectedGroupIds: Set<String> = emptySet(),
    val selectedDate: LocalDate? = null,
    val selectedTime: LocalTime? = null,
    val notes: String = "",
    val isLoading: Boolean = false,
    val isAssigning: Boolean = false,
    val error: String? = null,
    val showDatePicker: Boolean = false,
    val showTimePicker: Boolean = false,
    val singleAssignmentDone: Boolean = false,
    // P-12 · asignación repetida por semanas
    val mode: AssignMode = AssignMode.SINGLE_DATE,
    val weekStartDate: LocalDate? = null,
    val weeks: Int = DEFAULT_WEEKS,
    val selectedDays: Set<DayOfWeek> = emptySet(),
    val weekHour: Int = DEFAULT_HOUR,
    val weekMinute: Int = DEFAULT_MINUTE,
    val isAssigningWeeks: Boolean = false,
    val targetsError: String? = null,
    val weeksError: String? = null,
    val daysError: String? = null,
    val weekSummary: WeekAssignSummary? = null
) : UiState {

    /**
     * Fechas que se crearían con la configuración actual. Misma regla que
     * [com.oppositrack.domain.usecase.template.AssignTemplateForWeeksUseCase]
     * (ver [weekSchedule]); sirve para el resumen en vivo y no toca la red.
     */
    val weekDates: List<LocalDate>
        get() = weekSchedule(weekStartDate, weeks, selectedDays)

    val isAssigningAny: Boolean
        get() = isAssigning || isAssigningWeeks

    companion object {
        const val MIN_WEEKS = 1
        const val MAX_WEEKS = 12
        const val DEFAULT_WEEKS = 4
        const val DEFAULT_HOUR = 18
        const val DEFAULT_MINUTE = 0
    }
}
