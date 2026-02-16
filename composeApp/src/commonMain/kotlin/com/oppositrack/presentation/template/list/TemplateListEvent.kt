package com.oppositrack.presentation.template.list

import com.oppositrack.core.presentation.UiEvent

/**
 * Events for Template List screen
 */
sealed class TemplateListEvent : UiEvent {
    data object Refresh : TemplateListEvent()
    data class SearchQueryChanged(val query: String) : TemplateListEvent()
    data class FilterByCategory(val category: String?) : TemplateListEvent()
    data object NavigateToCreateTemplate : TemplateListEvent()
    data class NavigateToTemplateDetail(val templateId: String) : TemplateListEvent()
    data class NavigateToAssignTemplate(val templateId: String) : TemplateListEvent()
    data class DeleteTemplate(val templateId: String) : TemplateListEvent()
}
