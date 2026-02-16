package com.oppositrack.presentation.template.list

import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.TrainingTemplate

/**
 * State for Template List screen
 */
data class TemplateListState(
    val templates: List<TrainingTemplate> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val searchQuery: String = "",
    val selectedCategory: String? = null
) : UiState
