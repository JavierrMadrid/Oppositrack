package com.oppositrack.presentation.trainer.clients

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.User
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.usecase.adjustment.GetPendingAdjustmentsForTrainerUseCase
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.group.GetMyGroupsUseCase
import com.oppositrack.domain.usecase.trainer.GetTrainerClientsUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.time.Clock

/**
 * ViewModel for TrainerClients screen (TRAINER only)
 *
 * Features:
 * - List all trainer's clients (direct + from groups)
 * - Search clients by name
 * - Filter by group and opposition
 * - Show client summary with progress
 */
class TrainerClientsViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getTrainerClientsUseCase: GetTrainerClientsUseCase,
    private val getMyGroupsUseCase: GetMyGroupsUseCase,
    private val oppositionRepository: OppositionRepository,
    private val groupRepository: GroupRepository,
    private val trainingRepository: TrainingRepository,
    private val testResultRepository: TestResultRepository,
    // P-07 · contador de solicitudes de ajuste sin responder
    private val getPendingAdjustmentsForTrainerUseCase: GetPendingAdjustmentsForTrainerUseCase
) : BaseViewModel<TrainerClientsState, TrainerClientsEvent>() {

    override fun initialState() = TrainerClientsState()

    init {
        loadClients()
        loadAdjustmentSummary()
    }

    override fun onEvent(event: TrainerClientsEvent) {
        when (event) {
            TrainerClientsEvent.Refresh -> loadClients()
            TrainerClientsEvent.RefreshAdjustments -> loadAdjustmentSummary()
            is TrainerClientsEvent.SearchQueryChanged -> {
                updateState {
                    copy(searchQuery = event.query)
                }
            }
            is TrainerClientsEvent.FilterByGroup -> {
                updateState {
                    copy(selectedGroup = event.group)
                }
                // Load group members when group filter is applied
                event.group?.let { loadGroupMembers(it.id) }
                    ?: updateState { copy(groupMembers = emptyList()) }
            }
            is TrainerClientsEvent.FilterByOpposition -> {
                updateState {
                    copy(selectedOpposition = event.opposition)
                }
            }
            TrainerClientsEvent.OpenFilterDialog -> {
                updateState {
                    copy(showFilterDialog = true)
                }
            }
            TrainerClientsEvent.CloseFilterDialog -> {
                updateState {
                    copy(showFilterDialog = false)
                }
            }
            TrainerClientsEvent.ClearFilters -> {
                updateState {
                    copy(
                        searchQuery = "",
                        selectedGroup = null,
                        selectedOpposition = null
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
                            // Load clients, groups, and oppositions in parallel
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

                            val oppositionsDeferred = async {
                                oppositionRepository.getAllOppositions()
                            }

                            val clientsResult = clientsDeferred.await()
                            val groupsResult = groupsDeferred.await()
                            val oppositionsResult = oppositionsDeferred.await()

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

                                val oppositions = if (oppositionsResult is com.oppositrack.core.util.Result.Success) {
                                    oppositionsResult.data
                                } else {
                                    emptyList()
                                }

                                updateState {
                                    copy(
                                        clients = clients,
                                        availableGroups = groups,
                                        availableOppositions = oppositions,
                                        isLoading = false
                                    )
                                }

                                // No bloquea la lista: la tarjeta muestra su propio skeleton.
                                loadAlerts(clients)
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

    /**
     * Calcula las alertas del panel (F-15) sin bloquear la lista de clientes.
     *
     * Carga los entrenamientos y los resultados de todos los clientes con una
     * sola consulta batch cada uno. Si una de las dos partes falla se generan
     * igualmente las alertas que se puedan con la otra, y el fallo se guarda en
     * `alertsError` sin sustituir la lista de clientes por una pantalla de error.
     */
    private fun loadAlerts(clients: List<User>) {
        if (clients.isEmpty()) {
            updateState { copy(alerts = emptyList(), alertsLoading = false, alertsError = null) }
            return
        }

        updateState { copy(alertsLoading = true, alertsError = null) }

        launch {
            val clientIds = clients.map { it.id }
            var trainingsFailed = false
            var resultsFailed = false

            val trainingsResult = trainingRepository.getTrainingsForClients(clientIds)
            if (trainingsResult is com.oppositrack.core.util.Result.Error) trainingsFailed = true
            val trainings: List<Training> = trainingsResult.getOrNull().orEmpty()

            val resultsByClient = when (val res = testResultRepository.getTestResultsForClients(clientIds)) {
                is com.oppositrack.core.util.Result.Success -> res.data
                is com.oppositrack.core.util.Result.Error -> {
                    resultsFailed = true
                    emptyMap()
                }
            }

            // La unidad de cada prueba decide si bajar es mejorar; si no se
            // puede resolver, las reglas que dependen de ella se omiten.
            val testIds = resultsByClient.values
                .flatten()
                .map { it.physicalTestId }
                .distinct()
            val physicalTests = if (testIds.isEmpty()) {
                emptyMap()
            } else {
                oppositionRepository.getPhysicalTestsByIds(testIds).getOrNull().orEmpty()
            }

            val alerts = TrainerAlertRules.buildAlerts(
                clients = clients,
                trainingsByClient = trainings.groupBy { it.clientId },
                resultsByClient = resultsByClient,
                physicalTests = physicalTests,
                now = Clock.System.now()
            )

            val alertsError = when {
                trainingsFailed && resultsFailed ->
                    "No se pudieron revisar los entrenamientos ni los resultados"
                trainingsFailed -> "No se pudieron revisar los entrenamientos recientes"
                resultsFailed -> "No se pudieron revisar todos los resultados de pruebas"
                else -> null
            }

            updateState {
                copy(
                    alerts = alerts,
                    alertsLoading = false,
                    alertsError = alertsError
                )
            }
        }
    }

    /**
     * P-07 · contador de solicitudes pendientes para la tarjeta del panel.
     *
     * Es una consulta ligera e independiente de la lista de clientes: si falla,
     * la tarjeta ofrece reintentar y el resto de la pantalla sigue funcionando.
     * El guard evita lanzar dos consultas a la vez (init + primer ON_RESUME).
     */
    private fun loadAdjustmentSummary() {
        if (state.value.adjustmentsLoading) return
        updateState { copy(adjustmentsLoading = true, adjustmentsError = null) }

        launch {
            when (val result = getPendingAdjustmentsForTrainerUseCase()) {
                is Result.Success -> updateState {
                    copy(
                        adjustmentPendingCount = result.data.size,
                        adjustmentsLoading = false,
                        adjustmentsError = null
                    )
                }

                is Result.Error -> updateState {
                    copy(
                        adjustmentsLoading = false,
                        adjustmentsError = result.message
                            ?: "No se pudieron comprobar las solicitudes"
                    )
                }
            }
        }
    }

    /**
     * Load members of a specific group for filtering
     */
    private fun loadGroupMembers(groupId: String) {
        launch {
            val result = groupRepository.getGroupMembers(groupId)
            result.handleResult(
                onSuccess = { members ->
                    updateState { copy(groupMembers = members) }
                },
                onError = { _, message ->
                    println("⚠️ [TrainerClientsVM] Could not load group members: $message")
                    updateState { copy(groupMembers = emptyList()) }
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
    val selectedOpposition: Opposition? = null,
    val groupMembers: List<User> = emptyList(), // Members of selected group
    val availableGroups: List<TrainerGroup> = emptyList(),
    val availableOppositions: List<Opposition> = emptyList(),
    val showFilterDialog: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,

    // F-15 · panel de alertas del entrenador
    val alerts: List<TrainerAlert> = emptyList(),
    val alertsLoading: Boolean = false,
    val alertsError: String? = null,

    // P-07 · solicitudes de ajuste pendientes (tarjeta del panel)
    val adjustmentPendingCount: Int = 0,
    val adjustmentsLoading: Boolean = false,
    val adjustmentsError: String? = null
) : UiState {
    /**
     * Filtered clients based on search query, selected group, and selected opposition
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

            // Filter by selected opposition
            selectedOpposition?.let { opposition ->
                result = result.filter { client ->
                    client.oppositionId == opposition.id
                }
            }

            // Filter by selected group
            if (selectedGroup != null && groupMembers.isNotEmpty()) {
                val memberIds = groupMembers.map { it.id }.toSet()
                result = result.filter { client ->
                    memberIds.contains(client.id)
                }
            }

            return result.sortedBy { it.name }
        }

    /**
     * Alertas de los clientes que el entrenador está viendo con los filtros
     * activos. Evita que la tarjeta señale a clientes que la lista de abajo
     * está ocultando (por búsqueda, grupo u oposición).
     */
    val visibleAlerts: List<TrainerAlert>
        get() {
            if (alerts.isEmpty()) return emptyList()
            val visibleIds = filteredClients.mapTo(mutableSetOf()) { it.id }
            return alerts.filter { it.clientId in visibleIds }
        }
}

/**
 * Events for TrainerClients screen
 */
sealed class TrainerClientsEvent : UiEvent {
    data object Refresh : TrainerClientsEvent()
    data object RefreshAdjustments : TrainerClientsEvent()
    data class SearchQueryChanged(val query: String) : TrainerClientsEvent()
    data class FilterByGroup(val group: TrainerGroup?) : TrainerClientsEvent()
    data class FilterByOpposition(val opposition: Opposition?) : TrainerClientsEvent()
    data object OpenFilterDialog : TrainerClientsEvent()
    data object CloseFilterDialog : TrainerClientsEvent()
    data object ClearFilters : TrainerClientsEvent()
}
