package com.oppositrack.presentation.template.list

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.template.DeleteTemplateUseCase
import com.oppositrack.domain.usecase.template.GetTrainerTemplatesUseCase

/**
 * ViewModel for Template List screen (TRAINER role)
 */
class TemplateListViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getTrainerTemplatesUseCase: GetTrainerTemplatesUseCase,
    private val deleteTemplateUseCase: DeleteTemplateUseCase
) : BaseViewModel<TemplateListState, TemplateListEvent>() {

    override fun initialState() = TemplateListState()

    init {
        loadTemplates()
    }

    override fun onEvent(event: TemplateListEvent) {
        when (event) {
            TemplateListEvent.Refresh -> loadTemplates()
            is TemplateListEvent.SearchQueryChanged -> {
                updateState { copy(searchQuery = event.query) }
                filterTemplates()
            }
            is TemplateListEvent.FilterByCategory -> {
                updateState { copy(selectedCategory = event.category) }
                filterTemplates()
            }
            is TemplateListEvent.NavigateToCreateTemplate -> {
                // Handled by screen
            }
            is TemplateListEvent.NavigateToTemplateDetail -> {
                // Handled by screen
            }
            is TemplateListEvent.NavigateToAssignTemplate -> {
                // Handled by screen
            }
            is TemplateListEvent.DeleteTemplate -> {
                deleteTemplate(event.templateId)
            }
        }
    }

    private fun loadTemplates() {
        launch {
            updateState { copy(isLoading = true, error = null) }

            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        val result = getTrainerTemplatesUseCase(user.id)
                        result.handleResult(
                            onSuccess = { templates ->
                                updateState {
                                    copy(
                                        templates = templates,
                                        isLoading = false
                                    )
                                }
                            },
                            onError = { _, message ->
                                updateState {
                                    copy(
                                        isLoading = false,
                                        error = message
                                    )
                                }
                            }
                        )
                    } else {
                        updateState {
                            copy(
                                isLoading = false,
                                error = "Usuario no encontrado"
                            )
                        }
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message
                        )
                    }
                }
            )
        }
    }

    private fun filterTemplates() {
        // Filter logic can be implemented here if needed
        // For now, filtering is done in the UI layer
    }

    private fun deleteTemplate(templateId: String) {
        launch {
            val result = deleteTemplateUseCase(templateId)
            result.handleResult(
                onSuccess = {
                    // Reload templates after deletion
                    loadTemplates()
                },
                onError = { _, message ->
                    updateState { copy(error = message) }
                }
            )
        }
    }
}
