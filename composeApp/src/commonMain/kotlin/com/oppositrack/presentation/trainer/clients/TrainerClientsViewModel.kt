package com.oppositrack.presentation.trainer.clients

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.User
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.group.GetMyGroupsUseCase
import com.oppositrack.domain.usecase.trainer.GetTrainerClientsUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * ViewModel for TrainerClients screen (TRAINER only)
 *
 * Features:
 * - List all trainer's clients (direct + from groups)
 * - Search clients by name
 * - Filter by group
 * - Show client summary with progress
 */
class TrainerClientsViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getTrainerClientsUseCase: GetTrainerClientsUseCase,
    private val getMyGroupsUseCase: GetMyGroupsUseCase
) : BaseViewModel<TrainerClientsState, TrainerClientsEvent>() {

    override fun initialState() = TrainerClientsState()

    init {
        loadClients()
    }

    override fun onEvent(event: TrainerClientsEvent) {
        when (event) {
            TrainerClientsEvent.Refresh -> loadClients()
            is TrainerClientsEvent.SearchQueryChanged -> {
                updateState {
                    copy(searchQuery = event.query)
                }
            }
            is TrainerClientsEvent.FilterByGroup -> {
                updateState {
                    copy(selectedGroup = event.group)
                }
            }
            TrainerClientsEvent.ClearFilters -> {
                updateState {
                    copy(
                        searchQuery = "",
                        selectedGroup = null
                    )
                }
            }
        }
    }

    private fun loadClients() {
        updateState { copy(isLoading = true, error = null) }

        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        println("🔍 [TrainerClientsVM] Current user: ${user.id} - ${user.email} - Role: ${user.role}")

                        coroutineScope {
                            // Load clients and groups in parallel
                            val clientsDeferred = async {
                                println("🔍 [TrainerClientsVM] Calling getTrainerClientsUseCase with trainerId: ${user.id}")
                                getTrainerClientsUseCase(user.id)
                            }

                            val groupsParams = GetMyGroupsUseCase.Params(
                                userId = user.id,
                                isTrainer = true
                            )
                            val groupsDeferred = async {
                                getMyGroupsUseCase(groupsParams)
                            }

                            val clientsResult = clientsDeferred.await()
                            val groupsResult = groupsDeferred.await()

                            if (clientsResult is com.oppositrack.core.util.Result.Success) {
                                val clients = clientsResult.data
                                println("✅ [TrainerClientsVM] Loaded ${clients.size} clients successfully")
                                clients.forEach { client ->
                                    println("   - Client: ${client.id} - ${client.name} (${client.email})")
                                }

                                val groups = if (groupsResult is com.oppositrack.core.util.Result.Success) {
                                    groupsResult.data
                                } else {
                                    emptyList()
                                }

                                updateState {
                                    copy(
                                        clients = clients,
                                        availableGroups = groups,
                                        isLoading = false
                                    )
                                }
                            } else {
                                val errorMsg = (clientsResult as com.oppositrack.core.util.Result.Error).message
                                    ?: "Error al cargar clientes"
                                println("❌ [TrainerClientsVM] Error loading clients: $errorMsg")
                                updateState {
                                    copy(
                                        isLoading = false,
                                        error = errorMsg
                                    )
                                }
                            }
                        }
                    } else {
                        println("❌ [TrainerClientsVM] Current user is null!")
                    }
                },
                onError = { _, message ->
                    println("❌ [TrainerClientsVM] Error getting current user: $message")
                    updateState {
                        copy(
                            isLoading = false,
                            error = message ?: "Error al obtener usuario"
                        )
                    }
                }
            )
        }
    }
}

/**
 * State for TrainerClients screen
 */
data class TrainerClientsState(
    val clients: List<User> = emptyList(),
    val searchQuery: String = "",
    val selectedGroup: TrainerGroup? = null,
    val availableGroups: List<TrainerGroup> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
) : UiState {
    /**
     * Filtered clients based on search query and selected group
     */
    val filteredClients: List<User>
        get() {
            var result = clients

            // Filter by search query
            if (searchQuery.isNotBlank()) {
                result = result.filter {
                    it.name.contains(searchQuery, ignoreCase = true) ||
                    it.email.contains(searchQuery, ignoreCase = true)
                }
            }

            // TODO: Filter by selected group
            // This would require loading group memberships
            // For MVP, we'll skip this filter

            return result.sortedBy { it.name }
        }
}

/**
 * Events for TrainerClients screen
 */
sealed class TrainerClientsEvent : UiEvent {
    data object Refresh : TrainerClientsEvent()
    data class SearchQueryChanged(val query: String) : TrainerClientsEvent()
    data class FilterByGroup(val group: TrainerGroup?) : TrainerClientsEvent()
    data object ClearFilters : TrainerClientsEvent()
}
