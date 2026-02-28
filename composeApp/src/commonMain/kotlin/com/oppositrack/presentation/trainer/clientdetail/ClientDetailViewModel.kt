package com.oppositrack.presentation.trainer.clientdetail

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.User
import com.oppositrack.domain.usecase.trainer.GetClientDetailUseCase
import com.oppositrack.domain.usecase.trainer.RemoveClientUseCase

/**
 * ViewModel for Client Detail screen (TRAINER view)
 *
 * Shows complete information about a specific client:
 * - Tab 1: Personal info, groups, opposition, recent trainings
 * - Tab 2: Payments (placeholder for Post-MVP)
 * - Tab 3: Statistics (reuse StatsScreen)
 */
class ClientDetailViewModel(
    private val clientId: String,
    private val getClientDetailUseCase: GetClientDetailUseCase,
    private val removeClientUseCase: RemoveClientUseCase
) : BaseViewModel<ClientDetailState, ClientDetailEvent>() {

    override fun initialState() = ClientDetailState(clientId = clientId)

    // Stored so we can reference it during unlink
    private var currentTrainerId: String? = null

    init {
        loadClientDetail()
    }

    override fun onEvent(event: ClientDetailEvent) {
        when (event) {
            is ClientDetailEvent.SelectTab -> {
                updateState { copy(selectedTab = event.tabIndex) }
            }
            ClientDetailEvent.Refresh -> {
                loadClientDetail()
            }
            ClientDetailEvent.RequestUnlink -> updateState { copy(showUnlinkDialog = true) }
            ClientDetailEvent.DismissUnlink -> updateState { copy(showUnlinkDialog = false) }
            ClientDetailEvent.ConfirmUnlink -> removeClient()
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
    val selectedTab: Int = 0,
    val isLoading: Boolean = true,
    val error: String? = null,
    val showUnlinkDialog: Boolean = false,
    val isUnlinking: Boolean = false,
    val unlinkSuccess: Boolean = false,
    val unlinkError: String? = null
) : UiState {
    val progressPercentage: Int
        get() = if (totalTrainings > 0) {
            ((completedTrainings.toFloat() / totalTrainings) * 100).toInt()
        } else {
            0
        }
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
}
