package com.oppositrack.presentation.trainer.templates

import androidx.lifecycle.viewModelScope
import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TrainingTemplate
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.template.DeleteTemplateUseCase
import com.oppositrack.domain.usecase.template.GetTrainerTemplatesUseCase
import kotlinx.coroutines.launch

/**
 * ViewModel for Training Templates screen (TRAINER only)
 *
 * Manages reusable training templates for trainers
 */
class TrainingTemplatesViewModel(
    private val getTrainerTemplatesUseCase: GetTrainerTemplatesUseCase,
    private val deleteTemplateUseCase: DeleteTemplateUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase
) : BaseViewModel<TrainingTemplatesState, TrainingTemplatesEvent>() {

    init {
        loadTemplates()
    }

    override fun initialState() = TrainingTemplatesState()

    override fun onEvent(event: TrainingTemplatesEvent) {
        when (event) {
            TrainingTemplatesEvent.ShowCreateDialog -> {
                updateState { copy(showCreateDialog = true) }
            }
            TrainingTemplatesEvent.HideCreateDialog -> {
                updateState { copy(showCreateDialog = false) }
            }
            TrainingTemplatesEvent.Refresh -> {
                loadTemplates()
            }
            is TrainingTemplatesEvent.DeleteTemplate -> {
                deleteTemplate(event.templateId)
            }
            is TrainingTemplatesEvent.NavigateToDetail -> {
                // Will be handled by navigation
            }
            is TrainingTemplatesEvent.SearchQueryChanged -> {
                updateState { copy(searchQuery = event.query) }
            }
            is TrainingTemplatesEvent.FilterByCategory -> {
                updateState { copy(selectedCategory = event.category) }
            }
            TrainingTemplatesEvent.ClearFilters -> {
                updateState { copy(searchQuery = "", selectedCategory = null) }
            }
            TrainingTemplatesEvent.DismissError -> {
                updateState { copy(error = null) }
            }
        }
    }

    private fun loadTemplates() {
        viewModelScope.launch {
            updateState { copy(isLoading = true, error = null) }

            getCurrentUserUseCase().onSuccess { user ->
                getTrainerTemplatesUseCase(user!!.id).onSuccess { templates ->
                    updateState {
                        copy(
                            templates = templates,
                            isLoading = false
                        )
                    }
                }.onError { _, message ->
                    updateState {
                        copy(
                            error = message ?: "Error al cargar plantillas",
                            isLoading = false
                        )
                    }
                }
            }.onError { _, message ->
                updateState {
                    copy(
                        error = message ?: "Error al obtener usuario",
                        isLoading = false
                    )
                }
            }
        }
    }

    private fun deleteTemplate(templateId: String) {
        viewModelScope.launch {
            deleteTemplateUseCase(templateId).onSuccess {
                loadTemplates() // Reload templates after deletion
            }.onError { _, message ->
                updateState {
                    copy(error = message ?: "Error al eliminar plantilla")
                }
            }
        }
    }
}

/**
 * State for Training Templates screen
 */
data class TrainingTemplatesState(
    val templates: List<TrainingTemplate> = emptyList(),
    val showCreateDialog: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val searchQuery: String = "",
    val selectedCategory: TemplateCategory? = null
) : UiState {
    // Propiedad computada para filtrado en tiempo real
    val filteredTemplates: List<TrainingTemplate>
        get() {
            var result = templates

            // Filtrar por búsqueda
            if (searchQuery.isNotBlank()) {
                result = result.filter {
                    it.name.contains(searchQuery, ignoreCase = true) ||
                    it.description.contains(searchQuery, ignoreCase = true)
                }
            }

            // Filtrar por categoría
            selectedCategory?.let { cat ->
                result = result.filter { it.category == cat }
            }

            return result
        }

    // Agrupación por categoría para la UI
    val templatesByCategory: Map<TemplateCategory, List<TrainingTemplate>>
        get() = filteredTemplates.groupBy { it.category }
}

/**
 * Events for Training Templates screen
 */
sealed class TrainingTemplatesEvent : UiEvent {
    data object ShowCreateDialog : TrainingTemplatesEvent()
    data object HideCreateDialog : TrainingTemplatesEvent()
    data object Refresh : TrainingTemplatesEvent()
    data class DeleteTemplate(val templateId: String) : TrainingTemplatesEvent()
    data class NavigateToDetail(val templateId: String?) : TrainingTemplatesEvent()
    data class SearchQueryChanged(val query: String) : TrainingTemplatesEvent()
    data class FilterByCategory(val category: TemplateCategory?) : TrainingTemplatesEvent()
    data object ClearFilters : TrainingTemplatesEvent()
    data object DismissError : TrainingTemplatesEvent()
}
