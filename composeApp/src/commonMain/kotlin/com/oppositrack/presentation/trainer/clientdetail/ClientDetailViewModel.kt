package com.oppositrack.presentation.trainer.clientdetail

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.WeeklyReview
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
    private val unmarkWeekReviewedUseCase: UnmarkWeekReviewedUseCase
) : BaseViewModel<ClientDetailState, ClientDetailEvent>() {

    override fun initialState() = ClientDetailState(clientId = clientId)

    // Stored so we can reference it during unlink
    private var currentTrainerId: String? = null

    init {
        loadClientDetail()
        loadWeekReview()
    }

    override fun onEvent(event: ClientDetailEvent) {
        when (event) {
            is ClientDetailEvent.SelectTab -> {
                updateState { copy(selectedTab = event.tabIndex) }
            }
            ClientDetailEvent.Refresh -> {
                loadClientDetail()
                loadWeekReview()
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
    val showUnmarkReviewDialog: Boolean = false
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
}
