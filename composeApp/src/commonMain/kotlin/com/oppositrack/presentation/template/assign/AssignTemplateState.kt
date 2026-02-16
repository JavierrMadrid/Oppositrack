package com.oppositrack.presentation.template.assign

import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.ClientProfile
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.TrainingTemplate
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/**
 * State for Assign Template screen
 */
data class AssignTemplateState(
    val template: TrainingTemplate? = null,
    val clients: List<ClientProfile> = emptyList(),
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
    val showTimePicker: Boolean = false
) : UiState
