package com.oppositrack.presentation.trainer.clientdetail

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.WeeklyReview
import com.oppositrack.domain.usecase.pinned.GetPinnedMessagesForTrainerClientUseCase
import com.oppositrack.domain.usecase.pinned.PinClientMessageUseCase
import com.oppositrack.domain.usecase.pinned.UnpinMessageUseCase
import com.oppositrack.domain.usecase.plan.GetActivePlanUseCase
import com.oppositrack.domain.usecase.trainer.GetClientDetailUseCase
import com.oppositrack.domain.usecase.trainer.RemoveClientUseCase
import com.oppositrack.domain.usecase.weeklyreview.GetWeekReviewUseCase
import com.oppositrack.domain.usecase.weeklyreview.MarkWeekReviewedUseCase
import com.oppositrack.domain.usecase.weeklyreview.UnmarkWeekReviewedUseCase
import com.oppositrack.domain.util.currentWeekStart
import kotlinx.datetime.LocalDate

/**
 * ViewModel for Client Detail screen (TRAINER view)
 *
 * Shows complete information about a specific client:
 * - Tab 1: Personal info, groups, opposition, recent trainings
 * - Tab 2: Payments (placeholder for Post-MVP)
 * - Tab 3: Statistics (reuse StatsScreen)
 *
 * P-05: la pestaña Información incluye el estado de revisión semanal. El lunes
 * de la semana lo resuelve el dominio (`currentWeekStart`); la UI no calcula
 * fechas ni zonas horarias.
 */
class ClientDetailViewModel(
    private val clientId: String,
    private val getClientDetailUseCase: GetClientDetailUseCase,
    private val removeClientUseCase: RemoveClientUseCase,
    private val getWeekReviewUseCase: GetWeekReviewUseCase,
    private val markWeekReviewedUseCase: MarkWeekReviewedUseCase,
    private val unmarkWeekReviewedUseCase: UnmarkWeekReviewedUseCase,
    // P-08 · mensaje fijado para el cliente (solo el directo es editable aquí)
    private val getPinnedMessagesForTrainerClientUseCase: GetPinnedMessagesForTrainerClientUseCase,
    private val pinClientMessageUseCase: PinClientMessageUseCase,
    private val unpinMessageUseCase: UnpinMessageUseCase,
    // P-09 · plan activo del cliente (borrador editable por el entrenador)
    private val getActivePlanUseCase: GetActivePlanUseCase
) : BaseViewModel<ClientDetailState, ClientDetailEvent>() {

    override fun initialState() = ClientDetailState(clientId = clientId)

    // Stored so we can reference it during unlink
    private var currentTrainerId: String? = null

    init {
        loadClientDetail()
        loadWeekReview()
        loadPinnedMessages()
    }

    override fun onEvent(event: ClientDetailEvent) {
        when (event) {
            is ClientDetailEvent.SelectTab -> {
                updateState { copy(selectedTab = event.tabIndex) }
            }
            ClientDetailEvent.Refresh -> {
                loadClientDetail()
                loadWeekReview()
                loadPinnedMessages()
                loadPlan()
            }
            ClientDetailEvent.RequestUnlink -> updateState { copy(showUnlinkDialog = true) }
            ClientDetailEvent.DismissUnlink -> updateState { copy(showUnlinkDialog = false) }
            ClientDetailEvent.ConfirmUnlink -> removeClient()

            // P-05 · revisión semanal
            ClientDetailEvent.RefreshWeekReview -> loadWeekReview()
            ClientDetailEvent.MarkWeekReviewed -> markWeekReviewed()
            ClientDetailEvent.RequestUnmarkReview -> updateState {
                copy(showUnmarkReviewDialog = true)
            }
            ClientDetailEvent.DismissUnmarkReview -> updateState {
                copy(showUnmarkReviewDialog = false)
            }
            ClientDetailEvent.ConfirmUnmarkReview -> unmarkWeekReviewed()

            // P-08 · mensaje fijado directo del cliente
            ClientDetailEvent.RefreshPinned -> loadPinnedMessages()
            ClientDetailEvent.OpenPinDialog -> updateState {
                copy(showPinDialog = true, pinDialogError = null)
            }
            ClientDetailEvent.DismissPinDialog -> updateState {
                copy(showPinDialog = false, pinDialogError = null)
            }
            is ClientDetailEvent.SavePinned -> savePinned(event.content)
            ClientDetailEvent.RequestUnpinPinned -> updateState {
                copy(showUnpinPinnedDialog = true, pinnedActionError = null)
            }
            ClientDetailEvent.DismissUnpinPinned -> updateState {
                copy(showUnpinPinnedDialog = false)
            }
            ClientDetailEvent.ConfirmUnpinPinned -> unpinPinnedMessage()

            // P-09 · plan de entrenamiento
            ClientDetailEvent.RefreshPlan -> loadPlan()
            ClientDetailEvent.OpenGeneratePlanDialog -> if (state.value.plan == null) {
                updateState { copy(showGeneratePlanDialog = true) }
            }
            ClientDetailEvent.DismissGeneratePlanDialog -> updateState {
                copy(showGeneratePlanDialog = false)
            }
        }
    }

    private fun loadClientDetail() {
        updateState { copy(isLoading = true, error = null) }

        launch {
            val result = getClientDetailUseCase(clientId)
            result.handleResult(
                onSuccess = { clientDetail ->
                    currentTrainerId = clientDetail.user.trainerId
                    updateState {
                        copy(
                            client = clientDetail.user,
                            groups = clientDetail.groups,
                            totalTrainings = clientDetail.totalTrainings,
                            completedTrainings = clientDetail.completedTrainings,
                            upcomingTrainings = clientDetail.upcomingTrainings,
                            recentAssignedTrainings = clientDetail.recentAssignedTrainings,
                            recentResults = clientDetail.recentResults,
                            allTrainings = clientDetail.allTrainings,
                            isLoading = false
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al cargar información del cliente"
                        )
                    }
                }
            )
        }
    }

    // =========================================================================
    // P-05 · REVISIÓN SEMANAL
    // =========================================================================

    /**
     * Carga el estado de la semana en curso. `weekStart` se resuelve una vez y
     * se guarda en el estado para que leer, marcar y desmarcar hablen siempre
     * de la misma semana aunque el reloj cambie a mitad de la pantalla.
     */
    private fun loadWeekReview() {
        val weekStart = currentWeekStart()
        updateState {
            copy(weekStart = weekStart, isLoadingReview = true, reviewError = null)
        }

        launch {
            getWeekReviewUseCase(
                GetWeekReviewUseCase.Params(clientId = clientId, weekStart = weekStart)
            ).handleResult(
                onSuccess = { review ->
                    updateState {
                        copy(weekReview = review, isLoadingReview = false)
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoadingReview = false,
                            reviewError = message
                                ?: "No se pudo cargar la revisión de la semana"
                        )
                    }
                }
            )
        }
    }

    private fun markWeekReviewed() {
        if (state.value.isSavingReview) return
        val weekStart = state.value.weekStart ?: currentWeekStart()

        updateState { copy(isSavingReview = true, reviewError = null) }

        launch {
            markWeekReviewedUseCase(
                MarkWeekReviewedUseCase.Params(clientId = clientId, weekStart = weekStart)
            ).handleResult(
                onSuccess = { review ->
                    updateState {
                        copy(
                            weekReview = review,
                            isSavingReview = false,
                            reviewError = null
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSavingReview = false,
                            reviewError = message
                                ?: "No se pudo marcar la semana como revisada"
                        )
                    }
                }
            )
        }
    }

    private fun unmarkWeekReviewed() {
        if (state.value.isSavingReview) return
        val weekStart = state.value.weekStart ?: currentWeekStart()

        updateState {
            copy(showUnmarkReviewDialog = false, isSavingReview = true, reviewError = null)
        }

        launch {
            unmarkWeekReviewedUseCase(
                UnmarkWeekReviewedUseCase.Params(clientId = clientId, weekStart = weekStart)
            ).handleResult(
                onSuccess = {
                    updateState {
                        copy(weekReview = null, isSavingReview = false, reviewError = null)
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSavingReview = false,
                            reviewError = message
                                ?: "No se pudo desmarcar la semana como revisada"
                        )
                    }
                }
            )
        }
    }

    // =========================================================================
    // P-08 · MENSAJE FIJADO
    // =========================================================================

    /**
     * Carga el fijado directo del cliente y los fijados de sus grupos. Los de
     * grupo se muestran solo como información: se gestionan en su detalle.
     */
    private fun loadPinnedMessages() {
        updateState { copy(isLoadingPinned = true, pinnedError = null) }

        launch {
            getPinnedMessagesForTrainerClientUseCase(
                GetPinnedMessagesForTrainerClientUseCase.Params(clientId = clientId)
            ).handleResult(
                onSuccess = { messages ->
                    updateState {
                        copy(
                            pinnedMessages = messages,
                            isLoadingPinned = false,
                            pinnedError = null
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoadingPinned = false,
                            pinnedError = message
                                ?: "No se pudo cargar el mensaje fijado"
                        )
                    }
                }
            )
        }
    }

    /**
     * Fija o reemplaza el mensaje directo del cliente. La validación de la UI
     * se repite aquí (vacío y máximo) para que un evento mal formado no llegue
     * al caso de uso ni a la base de datos.
     */
    private fun savePinned(rawContent: String) {
        if (state.value.isSavingPinned) return

        val content = rawContent.trim()
        when {
            content.isEmpty() -> {
                updateState {
                    copy(pinDialogError = "El mensaje fijado no puede estar vacío")
                }
                return
            }
            content.length > PinnedMessage.MAX_CONTENT_LENGTH -> {
                updateState {
                    copy(
                        pinDialogError = "El mensaje fijado no puede superar los " +
                            PinnedMessage.MAX_CONTENT_LENGTH + " caracteres"
                    )
                }
                return
            }
        }

        updateState { copy(isSavingPinned = true, pinDialogError = null) }

        launch {
            pinClientMessageUseCase(
                PinClientMessageUseCase.Params(clientId = clientId, content = content)
            ).handleResult(
                onSuccess = { pinned ->
                    updateState {
                        copy(
                            pinnedMessages = pinnedMessages
                                .filterNot { it.clientId == clientId } + pinned,
                            isSavingPinned = false,
                            showPinDialog = false,
                            pinDialogError = null,
                            pinnedActionError = null
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSavingPinned = false,
                            pinDialogError = message
                                ?: "No se pudo guardar el mensaje fijado"
                        )
                    }
                }
            )
        }
    }

    private fun unpinPinnedMessage() {
        val message = state.value.directPinnedMessage ?: return
        if (state.value.isSavingPinned) return

        updateState {
            copy(
                showUnpinPinnedDialog = false,
                isSavingPinned = true,
                pinnedActionError = null
            )
        }

        launch {
            unpinMessageUseCase(UnpinMessageUseCase.Params(id = message.id)).handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            pinnedMessages = pinnedMessages.filterNot { it.id == message.id },
                            isSavingPinned = false,
                            pinnedActionError = null
                        )
                    }
                },
                onError = { _, messageText ->
                    updateState {
                        copy(
                            isSavingPinned = false,
                            pinnedActionError = messageText
                                ?: "No se pudo desfijar el mensaje"
                        )
                    }
                }
            )
        }
    }

    // =========================================================================
    // P-09 · PLAN DE ENTRENAMIENTO
    // =========================================================================

    /**
     * Carga el plan activo del cliente. La pantalla lo refresca al entrar, de
     * modo que al volver del editor el estado refleja lo que se acaba de
     * guardar o eliminar. Un fallo no rompe la ficha: la tarjeta ofrece
     * reintentar.
     */
    private fun loadPlan() {
        updateState { copy(isLoadingPlan = true, planError = null) }

        launch {
            getActivePlanUseCase(GetActivePlanUseCase.Params(clientId)).handleResult(
                onSuccess = { plan ->
                    updateState {
                        copy(plan = plan, isLoadingPlan = false, planError = null)
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isLoadingPlan = false,
                            planError = message
                                ?: "No se pudo cargar el plan de entrenamiento"
                        )
                    }
                }
            )
        }
    }

    private fun removeClient() {
        val trainerId = currentTrainerId ?: return

        updateState { copy(showUnlinkDialog = false, isUnlinking = true) }

        launch {
            val result = removeClientUseCase(
                RemoveClientUseCase.Params(trainerId = trainerId, clientId = clientId)
            )
            result.handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            isUnlinking = false,
                            unlinkSuccess = true
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isUnlinking = false,
                            unlinkError = message ?: "Error al desvincular el cliente"
                        )
                    }
                }
            )
        }
    }
}

/**
 * State for Client Detail screen
 */
data class ClientDetailState(
    val clientId: String,
    val client: User? = null,
    val groups: List<TrainerGroup> = emptyList(),
    val totalTrainings: Int = 0,
    val completedTrainings: Int = 0,
    val upcomingTrainings: List<Training> = emptyList(),
    val recentAssignedTrainings: List<Training> = emptyList(),
    val recentResults: List<TestResult> = emptyList(),
    /** Todos los entrenamientos del cliente; alimentan las gráficas de la pestaña Información. */
    val allTrainings: List<Training> = emptyList(),
    val selectedTab: Int = 0,
    val isLoading: Boolean = true,
    val error: String? = null,
    val showUnlinkDialog: Boolean = false,
    val isUnlinking: Boolean = false,
    val unlinkSuccess: Boolean = false,
    val unlinkError: String? = null,
    // P-05 · revisión semanal (lunes de la semana en curso, resuelto en dominio)
    val weekStart: LocalDate? = null,
    val weekReview: WeeklyReview? = null,
    val isLoadingReview: Boolean = true,
    val isSavingReview: Boolean = false,
    val reviewError: String? = null,
    val showUnmarkReviewDialog: Boolean = false,
    // P-08 · mensaje fijado (directo editable + fijados de grupo informativos)
    val pinnedMessages: List<PinnedMessage> = emptyList(),
    val isLoadingPinned: Boolean = true,
    val pinnedError: String? = null,
    val pinnedActionError: String? = null,
    val showPinDialog: Boolean = false,
    val isSavingPinned: Boolean = false,
    val pinDialogError: String? = null,
    val showUnpinPinnedDialog: Boolean = false,
    // P-09 · plan de entrenamiento
    val plan: TrainingPlan? = null,
    val isLoadingPlan: Boolean = true,
    val planError: String? = null,
    val showGeneratePlanDialog: Boolean = false
) : UiState {
    val progressPercentage: Int
        get() = if (totalTrainings > 0) {
            ((completedTrainings.toFloat() / totalTrainings) * 100).toInt()
        } else {
            0
        }

    /** La semana en curso ya está marcada como revisada. */
    val isWeekReviewed: Boolean
        get() = weekReview != null

    /** Fijado directo del cliente: único editable desde esta ficha. */
    val directPinnedMessage: PinnedMessage?
        get() = pinnedMessages.firstOrNull { it.clientId != null && !it.isForGroup }

    /** Fijados de sus grupos: informativos, se gestionan en el detalle del grupo. */
    val groupPinnedMessages: List<PinnedMessage>
        get() = pinnedMessages.filter { it.isForGroup }
}

/**
 * Events for Client Detail screen
 */
sealed class ClientDetailEvent : UiEvent {
    data class SelectTab(val tabIndex: Int) : ClientDetailEvent()
    data object Refresh : ClientDetailEvent()
    data object RequestUnlink : ClientDetailEvent()
    data object DismissUnlink : ClientDetailEvent()
    data object ConfirmUnlink : ClientDetailEvent()

    // P-05 · revisión semanal
    /** Reintenta solo la tarjeta de revisión, sin recargar toda la ficha. */
    data object RefreshWeekReview : ClientDetailEvent()
    data object MarkWeekReviewed : ClientDetailEvent()
    data object RequestUnmarkReview : ClientDetailEvent()
    data object DismissUnmarkReview : ClientDetailEvent()
    data object ConfirmUnmarkReview : ClientDetailEvent()

    // P-08 · mensaje fijado
    data object RefreshPinned : ClientDetailEvent()
    data object OpenPinDialog : ClientDetailEvent()
    data object DismissPinDialog : ClientDetailEvent()
    data class SavePinned(val content: String) : ClientDetailEvent()
    data object RequestUnpinPinned : ClientDetailEvent()
    data object DismissUnpinPinned : ClientDetailEvent()
    data object ConfirmUnpinPinned : ClientDetailEvent()

    // P-09 · plan de entrenamiento
    /** Relee el plan activo sin recargar toda la ficha. */
    data object RefreshPlan : ClientDetailEvent()
    data object OpenGeneratePlanDialog : ClientDetailEvent()
    data object DismissGeneratePlanDialog : ClientDetailEvent()
}
