package com.oppositrack.presentation.calls

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.OppositionCall
import com.oppositrack.domain.model.User
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.call.CreateOppositionCallUseCase
import com.oppositrack.domain.usecase.call.DeleteOppositionCallUseCase
import com.oppositrack.domain.usecase.call.GetUpcomingOppositionCallsUseCase
import com.oppositrack.domain.usecase.opposition.GetAllOppositionsUseCase
import com.oppositrack.domain.usecase.user.UpdateExamDateUseCase
import kotlinx.datetime.LocalDate

/**
 * ViewModel del calendario de convocatorias (F-05).
 *
 * El cliente ve las convocatorias de su oposición y puede fijar una como
 * fecha de examen. El entrenador elige una oposición y administra su propio
 * calendario (alta y borrado). La autorización real vive en RLS.
 */
class OppositionCallsViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getUpcomingOppositionCallsUseCase: GetUpcomingOppositionCallsUseCase,
    private val createOppositionCallUseCase: CreateOppositionCallUseCase,
    private val deleteOppositionCallUseCase: DeleteOppositionCallUseCase,
    private val updateExamDateUseCase: UpdateExamDateUseCase,
    private val getAllOppositionsUseCase: GetAllOppositionsUseCase
) : BaseViewModel<OppositionCallsState, OppositionCallsEvent>() {

    private var currentUserId: String? = null

    override fun initialState() = OppositionCallsState()

    init {
        load()
    }

    override fun onEvent(event: OppositionCallsEvent) {
        when (event) {
            OppositionCallsEvent.Refresh -> load()
            is OppositionCallsEvent.SelectOpposition -> selectOpposition(event.oppositionId)
            OppositionCallsEvent.OpenForm -> updateState {
                copy(showForm = true, formError = null)
            }
            OppositionCallsEvent.CloseForm -> updateState {
                copy(
                    showForm = false,
                    formError = null,
                    title = "",
                    callDate = null,
                    registrationStart = null,
                    registrationEnd = null,
                    sourceUrl = "",
                    notes = ""
                )
            }
            is OppositionCallsEvent.TitleChanged -> updateState {
                copy(title = event.value.take(MAX_TITLE_LENGTH), formError = null)
            }
            is OppositionCallsEvent.CallDateChanged -> updateState {
                copy(callDate = event.date, formError = null)
            }
            is OppositionCallsEvent.RegistrationStartChanged -> updateState {
                copy(registrationStart = event.date, formError = null)
            }
            is OppositionCallsEvent.RegistrationEndChanged -> updateState {
                copy(registrationEnd = event.date, formError = null)
            }
            is OppositionCallsEvent.SourceUrlChanged -> updateState {
                copy(sourceUrl = event.value, formError = null)
            }
            is OppositionCallsEvent.NotesChanged -> updateState {
                copy(notes = event.value, formError = null)
            }
            OppositionCallsEvent.SaveCall -> saveCall()
            is OppositionCallsEvent.DeleteCall -> deleteCall(event.callId)
            is OppositionCallsEvent.UseAsExamDate -> useAsExamDate(event.call)
            OppositionCallsEvent.ClearMessages -> updateState {
                copy(examDateSaved = false, deletedCallId = null, actionError = null)
            }
        }
    }

    // =========================================================================
    // CARGA
    // =========================================================================

    private fun load() {
        updateState {
            copy(
                isLoading = true,
                error = null,
                noOppositionConfigured = false,
                deletedCallId = null,
                examDateSaved = false,
                actionError = null
            )
        }

        launch {
            val userResult = getCurrentUserUseCase()
            val user = userResult.getOrNull()

            if (user == null) {
                updateState {
                    copy(
                        isLoading = false,
                        error = "No hemos podido identificar tu cuenta. Vuelve a iniciar sesión."
                    )
                }
                return@launch
            }

            currentUserId = user.id

            if (user.isTrainer) {
                loadTrainer(user)
            } else {
                loadClient(user)
            }
        }
    }

    private suspend fun loadTrainer(user: User) {
        val oppositionsResult = getAllOppositionsUseCase(Unit)
        val oppositions = oppositionsResult.getOrNull()

        if (oppositions == null) {
            updateState {
                copy(
                    isTrainer = true,
                    isLoading = false,
                    error = "No hemos podido cargar las oposiciones. Inténtalo de nuevo."
                )
            }
            return
        }

        val selectedId = state.value.selectedOppositionId
            ?.takeIf { id -> oppositions.any { it.id == id } }
            ?: oppositions.firstOrNull()?.id

        updateState {
            copy(
                isTrainer = true,
                oppositions = oppositions,
                selectedOppositionId = selectedId,
                oppositionName = oppositions.firstOrNull { it.id == selectedId }?.name,
                noOppositionConfigured = selectedId == null
            )
        }

        if (selectedId == null) {
            updateState { copy(isLoading = false, calls = emptyList()) }
            return
        }

        loadCalls(selectedId)
    }

    private suspend fun loadClient(user: User) {
        val oppositionId = user.oppositionId

        updateState {
            copy(
                isTrainer = false,
                oppositionId = oppositionId,
                oppositionName = user.oppositionName ?: "Tu oposición",
                selectedOppositionId = oppositionId,
                oppositions = emptyList(),
                noOppositionConfigured = oppositionId == null
            )
        }

        if (oppositionId == null) {
            updateState { copy(isLoading = false, calls = emptyList()) }
            return
        }

        loadCalls(oppositionId)
    }

    private fun loadCalls(oppositionId: String) {
        updateState { copy(isLoading = true, error = null) }

        launch {
            val result = getUpcomingOppositionCallsUseCase(
                GetUpcomingOppositionCallsUseCase.Params(oppositionId = oppositionId)
            )

            result.handleResult(
                onSuccess = { calls ->
                    updateState {
                        copy(calls = calls, isLoading = false, error = null)
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message
                                ?: "No hemos podido cargar las convocatorias. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    // =========================================================================
    // ENTRENADOR
    // =========================================================================

    private fun selectOpposition(oppositionId: String) {
        updateState {
            copy(
                selectedOppositionId = oppositionId,
                oppositionName = oppositions.firstOrNull { it.id == oppositionId }?.name,
                calls = emptyList(),
                error = null
            )
        }
        loadCalls(oppositionId)
    }

    private fun saveCall() {
        val state = state.value

        if (state.isSaving) return

        val oppositionId = state.selectedOppositionId
        val userId = currentUserId
        val title = state.title.trim()
        val callDate = state.callDate

        val validationError = when {
            oppositionId == null -> "Selecciona una oposición antes de guardar"
            userId == null -> "No hemos podido identificar tu cuenta. Vuelve a iniciar sesión."
            title.isEmpty() -> "El título de la convocatoria es obligatorio"
            callDate == null -> "Elige la fecha de la convocatoria"
            state.registrationStart != null &&
                state.registrationEnd != null &&
                state.registrationEnd < state.registrationStart ->
                "El fin de la inscripción no puede ser anterior al inicio"
            else -> null
        }

        if (validationError != null) {
            updateState { copy(formError = validationError) }
            return
        }

        val opposition = oppositionId ?: return
        val author = userId ?: return
        val date = callDate ?: return

        updateState { copy(isSaving = true, formError = null) }

        launch {
            val result = createOppositionCallUseCase(
                CreateOppositionCallUseCase.Params(
                    oppositionId = opposition,
                    title = title,
                    callDate = date,
                    registrationStart = state.registrationStart,
                    registrationEnd = state.registrationEnd,
                    sourceUrl = state.sourceUrl,
                    notes = state.notes,
                    createdBy = author
                )
            )

            result.handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            isSaving = false,
                            showForm = false,
                            title = "",
                            callDate = null,
                            registrationStart = null,
                            registrationEnd = null,
                            sourceUrl = "",
                            notes = "",
                            formError = null
                        )
                    }
                    loadCalls(opposition)
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSaving = false,
                            formError = message
                                ?: "No hemos podido guardar la convocatoria. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    private fun deleteCall(callId: String) {
        launch {
            val result = deleteOppositionCallUseCase(
                DeleteOppositionCallUseCase.Params(callId = callId)
            )

            result.handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            calls = calls.filterNot { it.id == callId },
                            deletedCallId = callId,
                            actionError = null
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            actionError = message
                                ?: "No hemos podido eliminar la convocatoria. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    // =========================================================================
    // CLIENTE
    // =========================================================================

    private fun useAsExamDate(call: OppositionCall) {
        val userId = currentUserId ?: run {
            updateState {
                copy(actionError = "No hemos podido identificar tu cuenta. Vuelve a iniciar sesión.")
            }
            return
        }

        launch {
            val result = updateExamDateUseCase(
                UpdateExamDateUseCase.Params(userId = userId, examDate = call.callDate)
            )

            result.handleResult(
                onSuccess = {
                    updateState {
                        copy(examDateSaved = true, actionError = null)
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            actionError = message
                                ?: "No hemos podido actualizar tu fecha de examen. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    companion object {
        const val MAX_TITLE_LENGTH = 120
    }
}

/**
 * State del calendario de convocatorias.
 */
data class OppositionCallsState(
    val isTrainer: Boolean = false,
    val oppositionName: String? = null,
    val oppositionId: String? = null,
    val oppositions: List<Opposition> = emptyList(),
    val selectedOppositionId: String? = null,
    val calls: List<OppositionCall> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val noOppositionConfigured: Boolean = false,
    val showForm: Boolean = false,
    val title: String = "",
    val callDate: LocalDate? = null,
    val registrationStart: LocalDate? = null,
    val registrationEnd: LocalDate? = null,
    val sourceUrl: String = "",
    val notes: String = "",
    val isSaving: Boolean = false,
    val formError: String? = null,
    val examDateSaved: Boolean = false,
    val deletedCallId: String? = null,
    val actionError: String? = null
) : UiState {

    /** Nombre de la oposición activa (cliente o seleccionada por el entrenador). */
    val selectedOppositionName: String?
        get() = oppositions.firstOrNull { it.id == selectedOppositionId }?.name
            ?: oppositionName

    /** El formulario tiene lo mínimo para intentar guardar. */
    val canSave: Boolean
        get() = title.isNotBlank() && callDate != null && !isSaving
}

/**
 * Eventos del calendario de convocatorias.
 */
sealed class OppositionCallsEvent : UiEvent {
    data object Refresh : OppositionCallsEvent()
    data class SelectOpposition(val oppositionId: String) : OppositionCallsEvent()
    data object OpenForm : OppositionCallsEvent()
    data object CloseForm : OppositionCallsEvent()
    data class TitleChanged(val value: String) : OppositionCallsEvent()
    data class CallDateChanged(val date: LocalDate) : OppositionCallsEvent()
    data class RegistrationStartChanged(val date: LocalDate?) : OppositionCallsEvent()
    data class RegistrationEndChanged(val date: LocalDate?) : OppositionCallsEvent()
    data class SourceUrlChanged(val value: String) : OppositionCallsEvent()
    data class NotesChanged(val value: String) : OppositionCallsEvent()
    data object SaveCall : OppositionCallsEvent()
    data class DeleteCall(val callId: String) : OppositionCallsEvent()
    data class UseAsExamDate(val call: OppositionCall) : OppositionCallsEvent()
    data object ClearMessages : OppositionCallsEvent()
}
