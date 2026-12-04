package com.oppositrack.presentation.settings

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.widget.TrainingReminderManager
import com.oppositrack.core.widget.TrainingReminderSettings
import com.oppositrack.core.widget.WidgetCache
import com.oppositrack.core.widget.refreshHomeWidget
import com.oppositrack.domain.usecase.account.DeleteAccountUseCase
import com.oppositrack.domain.usecase.account.ExportAccountDataUseCase
import com.oppositrack.domain.usecase.auth.LogoutUseCase

/**
 * Ajustes y privacidad: exportación completa y borrado de cuenta (RGPD).
 */
class SettingsViewModel(
    private val exportAccountDataUseCase: ExportAccountDataUseCase,
    private val deleteAccountUseCase: DeleteAccountUseCase,
    private val logoutUseCase: LogoutUseCase,
    // P-20 · recordatorio diario local (preferencia del dispositivo)
    private val reminderManager: TrainingReminderManager = TrainingReminderManager(),
    // P-20 · al borrar la cuenta no debe quedar rastro en el widget
    private val widgetCache: WidgetCache = WidgetCache()
) : BaseViewModel<SettingsState, SettingsEvent>() {

    override fun initialState() = SettingsState(reminder = reminderManager.load())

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
            // P-20 · programar o cancelar el recordatorio diario al cambiarlo
            is SettingsEvent.SetReminderEnabled -> {
                val updated = reminderManager.save(
                    state.value.reminder.copy(enabled = event.enabled)
                )
                updateState { copy(reminder = updated) }
            }
            is SettingsEvent.SetReminderTime -> {
                val updated = reminderManager.save(
                    state.value.reminder.copy(hour = event.hour, minute = event.minute)
                )
                updateState { copy(reminder = updated) }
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
                    widgetCache.clear()
                    refreshHomeWidget()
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
    // P-20 · ajuste del recordatorio diario; se carga del almacén local
    val reminder: TrainingReminderSettings = TrainingReminderSettings(),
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
    // P-20 · recordatorio diario
    data class SetReminderEnabled(val enabled: Boolean) : SettingsEvent()
    data class SetReminderTime(val hour: Int, val minute: Int) : SettingsEvent()
}
