package com.oppositrack.presentation.template.assign

import com.oppositrack.core.presentation.UiEvent
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/**
 * Events for AssignTemplateScreen
 */
sealed class AssignTemplateEvent : UiEvent {
    data class ToggleClient(val clientId: String) : AssignTemplateEvent()
    data class ToggleGroup(val groupId: String) : AssignTemplateEvent()
    data class SelectDate(val date: LocalDate) : AssignTemplateEvent()
    data class SelectTime(val time: LocalTime) : AssignTemplateEvent()
    data class UpdateNotes(val notes: String) : AssignTemplateEvent()

    data object OpenDatePicker : AssignTemplateEvent()
    data object CloseDatePicker : AssignTemplateEvent()
    data object OpenTimePicker : AssignTemplateEvent()
    data object CloseTimePicker : AssignTemplateEvent()
    data object AssignTemplate : AssignTemplateEvent()
}

