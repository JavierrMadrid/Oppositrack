package com.oppositrack.presentation.trainer.clientdetail

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.User
import com.oppositrack.domain.usecase.trainer.GetClientDetailUseCase
import kotlin.time.Instant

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
    private val getClientDetailUseCase: GetClientDetailUseCase
) : BaseViewModel<ClientDetailState, ClientDetailEvent>() {

    override fun initialState() = ClientDetailState(clientId = clientId)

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
        }
    }

    private fun loadClientDetail() {
        updateState { copy(isLoading = true, error = null) }

        launch {
            val result = getClientDetailUseCase(clientId)
            result.handleResult(
                onSuccess = { clientDetail ->
                    updateState {
                        copy(
                            client = clientDetail.user,
                            opposition = clientDetail.opposition,
                            groups = clientDetail.groups,
                            totalTrainings = clientDetail.totalTrainings,
                            completedTrainings = clientDetail.completedTrainings,
                            upcomingTrainings = clientDetail.upcomingTrainings,
                            recentResults = clientDetail.recentResults,
                            memberSince = clientDetail.memberSince,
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
}

/**
 * State for Client Detail screen
 */
data class ClientDetailState(
    val clientId: String,
    val client: User? = null,
    val opposition: Opposition? = null,
    val groups: List<TrainerGroup> = emptyList(),
    val totalTrainings: Int = 0,
    val completedTrainings: Int = 0,
    val upcomingTrainings: List<Training> = emptyList(),
    val recentResults: List<TestResult> = emptyList(),
    val memberSince: Instant? = null,
    val selectedTab: Int = 0,
    val isLoading: Boolean = true,
    val error: String? = null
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
}
