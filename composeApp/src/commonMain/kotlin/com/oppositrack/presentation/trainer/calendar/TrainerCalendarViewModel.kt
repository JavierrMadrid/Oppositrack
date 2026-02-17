package com.oppositrack.presentation.trainer.calendar

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.repository.UserRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.group.GetMyGroupsUseCase
import com.oppositrack.domain.usecase.trainer.GetTrainerClientsUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * ViewModel for Trainer Calendar screen
 *
 * Features:
 * - Shows all trainings for trainer's clients
 * - Filters out FREE trainings (client's personal trainings)
 * - Filter by group or specific client
 * - Week strip + trainings grouped by client
 * - Only shows TEST_SIMULATION trainings assigned by trainer or group
 */
class TrainerCalendarViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getTrainerClientsUseCase: GetTrainerClientsUseCase,
    private val getMyGroupsUseCase: GetMyGroupsUseCase,
    private val trainingRepository: TrainingRepository,
    private val groupRepository: GroupRepository,
    private val userRepository: UserRepository,
    private val oppositionRepository: OppositionRepository
) : BaseViewModel<TrainerCalendarState, TrainerCalendarEvent>() {

    override fun initialState() = TrainerCalendarState(
        selectedDate = Clock.System.now()
            .toEpochMilliseconds()
            .let { Instant.fromEpochMilliseconds(it) }
            .toLocalDateTime(TimeZone.currentSystemDefault()).date
    )

    init {
        loadData()
        observeTrainingChanges()
    }

    override fun onEvent(event: TrainerCalendarEvent) {
        when (event) {
            is TrainerCalendarEvent.SelectDate -> {
                updateState {
                    copy(
                        selectedDate = event.date,
                        showMonthPicker = false
                    )
                }
            }
            TrainerCalendarEvent.OpenMonthPicker -> {
                updateState { copy(showMonthPicker = true) }
            }
            TrainerCalendarEvent.CloseMonthPicker -> {
                updateState { copy(showMonthPicker = false) }
            }
            TrainerCalendarEvent.OpenFilterDialog -> {
                updateState { copy(showFilterDialog = true) }
            }
            TrainerCalendarEvent.CloseFilterDialog -> {
                updateState { copy(showFilterDialog = false) }
            }
            is TrainerCalendarEvent.FilterByGroup -> {
                updateState { copy(selectedGroup = event.group) }
            }
            is TrainerCalendarEvent.FilterByClient -> {
                updateState { copy(selectedClient = event.client) }
            }
            is TrainerCalendarEvent.FilterByOpposition -> {
                updateState { copy(selectedOpposition = event.opposition) }
            }
            TrainerCalendarEvent.ClearFilters -> {
                updateState {
                    copy(
                        selectedGroup = null,
                        selectedClient = null,
                        selectedOpposition = null
                    )
                }
            }
            TrainerCalendarEvent.Refresh -> {
                loadData()
            }
            is TrainerCalendarEvent.NavigateToTrainingDetail -> {
                // Navigation handled by screen
            }
        }
    }

    /**
     * Observa cambios en entrenamientos de forma reactiva
     * Se actualiza automáticamente cuando se crea/edita/elimina un entrenamiento
     */
    private fun observeTrainingChanges() {
        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        // Observar cambios reactivos de entrenamientos del entrenador
                        trainingRepository.observeTrainingsForTrainer(user.id).collectLatest { result ->
                            result.handleResult(
                                onSuccess = { allTrainings ->
                                    // Filtrar entrenamientos FREE (personales de clientes)
                                    val filtered = allTrainings.filter {
                                        it.trainingType != TrainingType.FREE
                                    }

                                    updateState {
                                        copy(
                                            allTrainings = filtered,
                                            isLoading = false
                                        )
                                    }
                                },
                                onError = { _, _ ->
                                    // Ignorar errores de observación
                                }
                            )
                        }
                    }
                },
                onError = { _, _ ->
                    // Error manejado en loadData
                }
            )
        }
    }

    private fun loadData() {
        updateState { copy(isLoading = true, error = null) }

        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user == null) {
                        updateState {
                            copy(
                                isLoading = false,
                                error = "Usuario no autenticado"
                            )
                        }
                        return@handleResult
                    }

                    coroutineScope {
                        // Load all data in parallel
                        val trainingsDeferred = async {
                            trainingRepository.getTrainingsForTrainer(user.id)
                        }
                        val clientsDeferred = async {
                            getTrainerClientsUseCase(user.id)
                        }
                        val groupsDeferred = async {
                            getMyGroupsUseCase(
                                GetMyGroupsUseCase.Params(
                                    userId = user.id,
                                    isTrainer = true
                                )
                            )
                        }
                        val oppositionsDeferred = async {
                            oppositionRepository.getAllOppositions()
                        }

                        val trainingsResult = trainingsDeferred.await()
                        val clientsResult = clientsDeferred.await()
                        val groupsResult = groupsDeferred.await()
                        val oppositionsResult = oppositionsDeferred.await()

                        // Handle results
                        when (trainingsResult) {
                            is com.oppositrack.core.util.Result.Success -> {
                                val allTrainings = trainingsResult.data
                                    // Filter out FREE trainings (client's personal trainings)
                                    .filter { it.trainingType != TrainingType.FREE }

                                val clients = when (clientsResult) {
                                    is com.oppositrack.core.util.Result.Success -> clientsResult.data
                                    is com.oppositrack.core.util.Result.Error -> emptyList()
                                }

                                val groups = when (groupsResult) {
                                    is com.oppositrack.core.util.Result.Success -> groupsResult.data
                                    is com.oppositrack.core.util.Result.Error -> emptyList()
                                }

                                val oppositions = when (oppositionsResult) {
                                    is com.oppositrack.core.util.Result.Success -> oppositionsResult.data
                                    is com.oppositrack.core.util.Result.Error -> emptyList()
                                }

                                updateState {
                                    copy(
                                        allTrainings = allTrainings,
                                        availableClients = clients,
                                        availableGroups = groups,
                                        availableOppositions = oppositions,
                                        isLoading = false
                                    )
                                }
                            }
                            is com.oppositrack.core.util.Result.Error -> {
                                updateState {
                                    copy(
                                        isLoading = false,
                                        error = trainingsResult.message ?: "Error al cargar entrenamientos"
                                    )
                                }
                            }
                        }
                    }
                },
                onError = { _, message ->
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
 * State for Trainer Calendar screen
 */
data class TrainerCalendarState(
    val selectedDate: LocalDate,
    val allTrainings: List<Training> = emptyList(),
    val selectedGroup: TrainerGroup? = null,
    val selectedClient: User? = null,
    val selectedOpposition: Opposition? = null,
    val availableGroups: List<TrainerGroup> = emptyList(),
    val availableClients: List<User> = emptyList(),
    val availableOppositions: List<Opposition> = emptyList(),
    val showMonthPicker: Boolean = false,
    val showFilterDialog: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null
) : UiState {
    /**
     * Filter trainings by selected date, group, client, and opposition
     */
    val filteredTrainings: List<Training>
        get() {
            var result = allTrainings

            // Filter by selected date
            result = result.filter { training ->
                val trainingDate = training.scheduledDate
                    .toLocalDateTime(TimeZone.currentSystemDefault()).date
                trainingDate == selectedDate
            }

            // Filter by selected client
            selectedClient?.let { client ->
                result = result.filter { it.clientId == client.id }
            }

            // Filter by selected group
            selectedGroup?.let { group ->
                // Only show trainings for clients in this group
                result = result.filter { training ->
                    training.groupId == group.id
                }
            }

            // Filter by selected opposition
            selectedOpposition?.let { opposition ->
                // Build a set of client IDs that have this opposition
                val clientIdsWithOpposition = availableClients
                    .filter { it.oppositionId == opposition.id }
                    .map { it.id }
                    .toSet()

                // Only show trainings for clients with this opposition
                result = result.filter { training ->
                    training.clientId in clientIdsWithOpposition
                }
            }

            return result.sortedBy { it.scheduledDate }
        }

    /**
     * Group filtered trainings by client
     * Returns map of Client to their trainings for the selected date
     */
    val trainingsGroupedByClient: Map<User, List<Training>>
        get() {
            // Build a map of clientId -> Client
            val clientMap = availableClients.associateBy { it.id }

            // Group trainings by clientId, then convert to User objects
            return filteredTrainings
                .groupBy { it.clientId }
                .mapNotNull { (clientId, trainings) ->
                    val client = clientMap[clientId]
                    if (client != null) {
                        client to trainings
                    } else {
                        null
                    }
                }
                .toMap()
                .toSortedMap(compareBy { it.name })
        }
}

/**
 * Events for Trainer Calendar screen
 */
sealed class TrainerCalendarEvent : UiEvent {
    data class SelectDate(val date: LocalDate) : TrainerCalendarEvent()
    data object OpenMonthPicker : TrainerCalendarEvent()
    data object CloseMonthPicker : TrainerCalendarEvent()
    data object OpenFilterDialog : TrainerCalendarEvent()
    data object CloseFilterDialog : TrainerCalendarEvent()
    data class FilterByGroup(val group: TrainerGroup?) : TrainerCalendarEvent()
    data class FilterByClient(val client: User?) : TrainerCalendarEvent()
    data class FilterByOpposition(val opposition: Opposition?) : TrainerCalendarEvent()
    data object ClearFilters : TrainerCalendarEvent()
    data object Refresh : TrainerCalendarEvent()
    data class NavigateToTrainingDetail(val trainingId: String) : TrainerCalendarEvent()
}
