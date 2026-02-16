package com.oppositrack.presentation.trainer.templates

import androidx.lifecycle.viewModelScope
import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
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
        }
    }

    private fun loadTemplates() {
        viewModelScope.launch {
            updateState { copy(isLoading = true, error = null) }

            getCurrentUserUseCase().onSuccess { user ->
                getTrainerTemplatesUseCase(user.id).fold(
                    onSuccess = { templates ->
                        updateState {
                            copy(
                                templates = templates,
                                isLoading = false
                            )
                        }
                    },
                    onError = { exception, message ->
                        updateState {
                            copy(
                                error = message ?: "Error al cargar plantillas",
                                isLoading = false
                            )
                        }
                    }
                )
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
            deleteTemplateUseCase(templateId).fold(
                onSuccess = {
                    loadTemplates() // Reload templates after deletion
                },
                onError = { _, message ->
                    updateState {
                        copy(error = message ?: "Error al eliminar plantilla")
                    }
                }
            )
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
    val error: String? = null
) : UiState

/**
 * Events for Training Templates screen
 */
sealed class TrainingTemplatesEvent : UiEvent {
    data object ShowCreateDialog : TrainingTemplatesEvent()
    data object HideCreateDialog : TrainingTemplatesEvent()
    data object Refresh : TrainingTemplatesEvent()
    data class DeleteTemplate(val templateId: String) : TrainingTemplatesEvent()
    data class NavigateToDetail(val templateId: String?) : TrainingTemplatesEvent()
}
