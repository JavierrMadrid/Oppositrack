package com.oppositrack.presentation.trainer.templates

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState

/**
 * ViewModel for Training Templates screen (TRAINER only)
 *
 * POST-MVP Feature:
 * - Create reusable training templates
 * - Assign templates to clients or groups
 * - Manage template library
 *
 * Currently shows placeholder UI for future implementation
 */
class TrainingTemplatesViewModel : BaseViewModel<TrainingTemplatesState, TrainingTemplatesEvent>() {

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
                // TODO: Load templates from repository
                updateState { copy(isLoading = false) }
            }
            is TrainingTemplatesEvent.DeleteTemplate -> {
                // TODO: Implement template deletion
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
}

/**
 * Placeholder data class for training templates (POST-MVP)
 * TODO: Move to domain layer when implementing backend
 */
data class TrainingTemplate(
    val id: String,
    val name: String,
    val description: String,
    val estimatedDuration: Int, // minutes
    val difficulty: TemplateDifficulty,
    val category: TemplateCategory
)

enum class TemplateDifficulty {
    BEGINNER,
    INTERMEDIATE,
    ADVANCED
}

enum class TemplateCategory {
    CARDIO,
    STRENGTH,
    FLEXIBILITY,
    TEST_SIMULATION,
    MIXED
}
