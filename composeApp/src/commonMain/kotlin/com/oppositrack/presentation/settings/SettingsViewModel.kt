package com.oppositrack.presentation.settings

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.usecase.account.DeleteAccountUseCase
import com.oppositrack.domain.usecase.account.ExportAccountDataUseCase
import com.oppositrack.domain.usecase.auth.LogoutUseCase

/**
 * Ajustes y privacidad: exportación completa y borrado de cuenta (RGPD).
 */
class SettingsViewModel(
    private val exportAccountDataUseCase: ExportAccountDataUseCase,
    private val deleteAccountUseCase: DeleteAccountUseCase,
    private val logoutUseCase: LogoutUseCase
) : BaseViewModel<SettingsState, SettingsEvent>() {

    override fun initialState() = SettingsState()

    override fun onEvent(event: SettingsEvent) {
        when (event) {
            SettingsEvent.ExportData -> exportData()
            SettingsEvent.DeleteAccountClicked -> updateState {
                copy(
                    showDeleteDialog = true,
                    deleteConfirmation = "",
                    errorMessage = null
                )
            }
            is SettingsEvent.DeleteConfirmationChanged -> updateState {
                copy(deleteConfirmation = event.value.take(20), errorMessage = null)
            }
            SettingsEvent.ConfirmDelete -> deleteAccount()
            SettingsEvent.DismissDeleteDialog -> updateState {
                copy(showDeleteDialog = false, deleteConfirmation = "", errorMessage = null)
            }
            SettingsEvent.ExportConsumed -> updateState { copy(exportedData = null) }
            SettingsEvent.ClearMessages -> updateState {
                copy(errorMessage = null, successMessage = null)
            }
        }
    }

    private fun exportData() {
        if (state.value.isExporting) return

        updateState { copy(isExporting = true, errorMessage = null, successMessage = null) }

        launch {
            exportAccountDataUseCase().handleResult(
                onSuccess = { json ->
                    updateState {
                        copy(
                            isExporting = false,
                            exportedData = json,
                            successMessage = "Datos preparados. Elige dónde compartir el JSON."
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isExporting = false,
                            errorMessage = message ?: "No se pudieron exportar tus datos"
                        )
                    }
                }
            )
        }
    }

    private fun deleteAccount() {
        if (!state.value.canConfirmDelete) return

        updateState { copy(isDeleting = true, errorMessage = null) }

        launch {
            deleteAccountUseCase().handleResult(
                onSuccess = {
                    // La cuenta ya no existe en el servidor; limpiamos la sesión local.
                    logoutUseCase()
                    updateState {
                        copy(
                            isDeleting = false,
                            showDeleteDialog = false,
                            accountDeleted = true
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isDeleting = false,
                            errorMessage = message ?: "No se pudo eliminar la cuenta"
                        )
                    }
                }
            )
        }
    }
}

data class SettingsState(
    val isExporting: Boolean = false,
    val exportedData: String? = null,
    val isDeleting: Boolean = false,
    val showDeleteDialog: Boolean = false,
    val deleteConfirmation: String = "",
    val accountDeleted: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
) : UiState {

    val canConfirmDelete: Boolean
        get() = deleteConfirmation.trim() == CONFIRM_WORD && !isDeleting

    companion object {
        const val CONFIRM_WORD = "ELIMINAR"
    }
}

sealed class SettingsEvent : UiEvent {
    data object ExportData : SettingsEvent()
    data object DeleteAccountClicked : SettingsEvent()
    data class DeleteConfirmationChanged(val value: String) : SettingsEvent()
    data object ConfirmDelete : SettingsEvent()
    data object DismissDeleteDialog : SettingsEvent()
    data object ExportConsumed : SettingsEvent()
    data object ClearMessages : SettingsEvent()
}
