package com.oppositrack.presentation.adjustment

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.AdjustmentRequest
import com.oppositrack.domain.model.AdjustmentRequestWithContext
import com.oppositrack.domain.model.AdjustmentStatus
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.adjustment.CancelAdjustmentRequestUseCase
import com.oppositrack.domain.usecase.adjustment.GetAdjustmentsForClientUseCase
import com.oppositrack.domain.usecase.adjustment.GetPendingAdjustmentsWithContextUseCase
import com.oppositrack.domain.usecase.adjustment.ResolveAdjustmentRequestUseCase
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * P-07 · pantalla de solicitudes de ajuste, con una sola ruta para los dos
 * roles:
 *
 * - **Entrenador**: cola de solicitudes pendientes de sus clientes. Puede
 *   resolver o descartar con una nota opcional; la solicitud desaparece de la
 *   cola al responderla.
 * - **Cliente**: historial de sus solicitudes con estado y nota de resolución.
 *   Puede cancelar las que sigan pendientes.
 *
 * El rol y el usuario salen de la sesión, nunca de la ruta, para que las
 * notificaciones puedan abrir la pantalla desde cualquier punto de la app.
 */
class AdjustmentRequestsViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getPendingAdjustmentsWithContextUseCase: GetPendingAdjustmentsWithContextUseCase,
    private val getAdjustmentsForClientUseCase: GetAdjustmentsForClientUseCase,
    private val resolveAdjustmentRequestUseCase: ResolveAdjustmentRequestUseCase,
    private val cancelAdjustmentRequestUseCase: CancelAdjustmentRequestUseCase
) : BaseViewModel<AdjustmentRequestsState, AdjustmentRequestsEvent>() {

    override fun initialState() = AdjustmentRequestsState()

    init {
        load()
    }

    override fun onEvent(event: AdjustmentRequestsEvent) {
        when (event) {
            AdjustmentRequestsEvent.Refresh -> load()
            is AdjustmentRequestsEvent.StartResolve -> startResolve(event.item, event.status)
            is AdjustmentRequestsEvent.ResolutionNoteChanged -> {
                // Mismo límite que valida el caso de uso: la UI no deja
                // escribir más de lo que se puede guardar.
                if (event.note.length <= MAX_NOTE_LENGTH) {
                    updateState { copy(resolutionNote = event.note, resolveError = null) }
                }
            }
            AdjustmentRequestsEvent.ConfirmResolve -> confirmResolve()
            AdjustmentRequestsEvent.DismissResolveDialog -> {
                if (!state.value.isResponding) {
                    updateState {
                        copy(
                            resolveRequest = null,
                            resolveStatus = null,
                            resolutionNote = "",
                            resolveError = null
                        )
                    }
                }
            }
            is AdjustmentRequestsEvent.StartCancel ->
                updateState { copy(cancelRequest = event.request) }
            AdjustmentRequestsEvent.ConfirmCancel -> confirmCancel()
            AdjustmentRequestsEvent.DismissCancelDialog ->
                updateState { copy(cancelRequest = null) }
            AdjustmentRequestsEvent.MessageShown ->
                updateState { copy(feedbackMessage = null, actionError = null) }
        }
    }

    // =========================================================================
    // CARGA
    // =========================================================================

    private fun load() {
        updateState { copy(isLoading = true, error = null) }

        launch {
            when (val userResult = getCurrentUserUseCase()) {
                is Result.Error -> updateState {
                    copy(isLoading = false, error = userResult.message ?: LOAD_ERROR)
                }

                is Result.Success -> {
                    val user = userResult.data
                    if (user == null) {
                        updateState { copy(isLoading = false, error = SESSION_ERROR) }
                        return@launch
                    }

                    // El rol se guarda antes de la consulta para pintar el
                    // título correcto mientras se cargan los datos.
                    updateState { copy(role = user.role) }

                    when (user.role) {
                        UserRole.TRAINER -> loadPendingQueue()
                        UserRole.CLIENT -> loadClientHistory()
                    }
                }
            }
        }
    }

    private suspend fun loadPendingQueue() {
        // P-11 · la cola llega con el contexto de cada cliente ya calculado en
        // lote por el dominio; la UI no consulta entrenamientos ni marcas.
        when (val result = getPendingAdjustmentsWithContextUseCase()) {
            is Result.Success -> updateState {
                copy(pending = result.data, isLoading = false, error = null)
            }

            is Result.Error -> updateState {
                copy(isLoading = false, error = result.message ?: LOAD_ERROR)
            }
        }
    }

    private suspend fun loadClientHistory() {
        when (val result = getAdjustmentsForClientUseCase(GetAdjustmentsForClientUseCase.Params(HISTORY_LIMIT))) {
            is Result.Success -> updateState {
                copy(history = result.data, isLoading = false, error = null)
            }

            is Result.Error -> updateState {
                copy(isLoading = false, error = result.message ?: LOAD_ERROR)
            }
        }
    }

    // =========================================================================
    // ENTRENADOR · RESOLVER / DESCARTAR
    // =========================================================================

    private fun startResolve(item: AdjustmentRequestWithContext, status: AdjustmentStatus) {
        if (status != AdjustmentStatus.RESOLVED && status != AdjustmentStatus.DISMISSED) return
        updateState {
            copy(
                resolveRequest = item,
                resolveStatus = status,
                resolutionNote = "",
                resolveError = null,
                actionError = null
            )
        }
    }

    private fun confirmResolve() {
        val current = state.value
        val item = current.resolveRequest ?: return
        val request = item.request
        val status = current.resolveStatus ?: return
        if (current.isResponding) return

        updateState { copy(isResponding = true, resolveError = null) }

        launch {
            val result = resolveAdjustmentRequestUseCase(
                ResolveAdjustmentRequestUseCase.Params(
                    requestId = request.id,
                    status = status,
                    resolutionNote = current.resolutionNote.trim().takeIf { it.isNotEmpty() }
                )
            )

            when (result) {
                is Result.Success -> updateState {
                    copy(
                        pending = pending.filterNot { it.request.id == request.id },
                        isResponding = false,
                        resolveRequest = null,
                        resolveStatus = null,
                        resolutionNote = "",
                        resolveError = null,
                        feedbackMessage = if (status == AdjustmentStatus.RESOLVED) {
                            "Solicitud resuelta"
                        } else {
                            "Solicitud descartada"
                        }
                    )
                }

                is Result.Error -> updateState {
                    copy(
                        isResponding = false,
                        resolveError = result.message ?: RESPOND_ERROR
                    )
                }
            }
        }
    }

    // =========================================================================
    // CLIENTE · CANCELAR
    // =========================================================================

    private fun confirmCancel() {
        val request = state.value.cancelRequest ?: return
        if (state.value.isCancelling) return

        updateState { copy(isCancelling = true, actionError = null) }

        launch {
            val result = cancelAdjustmentRequestUseCase(
                CancelAdjustmentRequestUseCase.Params(requestId = request.id)
            )

            when (result) {
                is Result.Success -> {
                    val updated = result.data
                    updateState {
                        copy(
                            history = history.map { if (it.id == updated.id) updated else it },
                            isCancelling = false,
                            cancelRequest = null,
                            feedbackMessage = "Solicitud cancelada"
                        )
                    }
                }

                is Result.Error -> updateState {
                    copy(
                        isCancelling = false,
                        cancelRequest = null,
                        actionError = result.message ?: CANCEL_ERROR
                    )
                }
            }
        }
    }

    companion object {
        /** Entradas de historial que se piden al abrir la pantalla del cliente. */
        const val HISTORY_LIMIT = 20

        /** Nota de resolución: mismo límite que valida el caso de uso. */
        const val MAX_NOTE_LENGTH = ResolveAdjustmentRequestUseCase.MAX_NOTE_LENGTH

        private const val LOAD_ERROR = "No se pudieron cargar las solicitudes. Inténtalo de nuevo"
        private const val SESSION_ERROR = "No se pudieron cargar las solicitudes: inicia sesión de nuevo"
        private const val RESPOND_ERROR = "No se pudo responder la solicitud. Inténtalo de nuevo"
        private const val CANCEL_ERROR = "No se pudo cancelar la solicitud. Inténtalo de nuevo"
    }
}

data class AdjustmentRequestsState(
    val role: UserRole? = null,
    val isLoading: Boolean = true,
    val error: String? = null,

    /** Cola del entrenador (solo PENDING), con el contexto de cada cliente. */
    val pending: List<AdjustmentRequestWithContext> = emptyList(),

    /** Historial del cliente (todos los estados). */
    val history: List<AdjustmentRequest> = emptyList(),

    // Diálogo de resolución / descarte (entrenador)
    val resolveRequest: AdjustmentRequestWithContext? = null,
    val resolveStatus: AdjustmentStatus? = null,
    val resolutionNote: String = "",
    val isResponding: Boolean = false,
    val resolveError: String? = null,

    // Confirmación de cancelación (cliente)
    val cancelRequest: AdjustmentRequest? = null,
    val isCancelling: Boolean = false,

    // Feedback efímero de la pantalla
    val feedbackMessage: String? = null,
    val actionError: String? = null
) : UiState {
    val isTrainer: Boolean get() = role == UserRole.TRAINER
    val isClient: Boolean get() = role == UserRole.CLIENT

    /** Contador que se anuncia en la cabecera del entrenador. */
    val pendingCount: Int get() = pending.size

    val isEmpty: Boolean
        get() = when {
            isLoading || error != null -> false
            isTrainer -> pending.isEmpty()
            isClient -> history.isEmpty()
            else -> false
        }
}

sealed class AdjustmentRequestsEvent : UiEvent {
    data object Refresh : AdjustmentRequestsEvent()
    data class StartResolve(
        val item: AdjustmentRequestWithContext,
        val status: AdjustmentStatus
    ) : AdjustmentRequestsEvent()

    data class ResolutionNoteChanged(val note: String) : AdjustmentRequestsEvent()
    data object ConfirmResolve : AdjustmentRequestsEvent()
    data object DismissResolveDialog : AdjustmentRequestsEvent()
    data class StartCancel(val request: AdjustmentRequest) : AdjustmentRequestsEvent()
    data object ConfirmCancel : AdjustmentRequestsEvent()
    data object DismissCancelDialog : AdjustmentRequestsEvent()
    data object MessageShown : AdjustmentRequestsEvent()
}
