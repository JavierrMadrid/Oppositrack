package com.oppositrack.presentation.trainer.calendar

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.group.GetGroupMemberCountsUseCase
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
 * Filter type for training display
 */
enum class TrainingFilterType {
    ALL,          // Todos los entrenamientos
    INDIVIDUAL,   // Solo entrenamientos individuales (groupId == null)
    GROUP         // Solo entrenamientos de grupo (groupId != null)
}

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
    private val getGroupMemberCountsUseCase: GetGroupMemberCountsUseCase,
    private val trainingRepository: TrainingRepository,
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
            is TrainerCalendarEvent.FilterByType -> {
                updateState {
                    copy(
                        trainingFilterType = event.type,
                        // Cuando se cambia a INDIVIDUAL, limpiar filtro de grupo
                        selectedGroup = if (event.type == TrainingFilterType.INDIVIDUAL) null else selectedGroup,
                        // Cuando se cambia a GROUP, limpiar filtro de cliente individual
                        selectedClient = if (event.type == TrainingFilterType.GROUP) null else selectedClient
                    )
                }
            }
            TrainerCalendarEvent.ClearFilters -> {
                updateState {
                    copy(
                        trainingFilterType = TrainingFilterType.ALL,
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
     * Observa cambios en entrenamientos de forma reactiva.
     * When trainer-assigned trainings update, also re-fetch client self-created
     * trainings and merge them so both types appear on the calendar.
     */
    private fun observeTrainingChanges() {
        launch {
            val userResult = getCurrentUserUseCase()
            userResult.handleResult(
                onSuccess = { user ->
                    if (user != null) {
                        trainingRepository.observeTrainingsForTrainer(user.id).collectLatest { result ->
                            result.handleResult(
                                onSuccess = { trainerTrainings ->
                                    val clientIds = state.value.availableClients.map { it.id }
                                    val clientTrainings = if (clientIds.isNotEmpty()) {
                                        val res = trainingRepository.getTrainingsForClients(clientIds)
                                        if (res is com.oppositrack.core.util.Result.Success) res.data
                                        else emptyList()
                                    } else emptyList()

                                val merged = (trainerTrainings + clientTrainings)
                                        .distinctBy { it.id }
                                        .filter { it.trainingType != TrainingType.NOTE || it.trainerId == state.value.trainerId }

                                    updateState {
                                        copy(allTrainings = merged, isLoading = false)
                                    }
                                },
                                onError = { _, _ -> }
                            )
                        }
                    }
                },
                onError = { _, _ -> }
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
                                val clients = when (clientsResult) {
                                    is com.oppositrack.core.util.Result.Success -> clientsResult.data
                                    is com.oppositrack.core.util.Result.Error -> emptyList()
                                }

                                // Also load client self-created trainings (FREE / TEST_SIMULATION)
                                val clientIds = clients.map { it.id }
                                val clientTrainings = if (clientIds.isNotEmpty()) {
                                    val res = trainingRepository.getTrainingsForClients(clientIds)
                                    if (res is com.oppositrack.core.util.Result.Success) res.data
                                    else emptyList()
                                } else emptyList()

                                // Merge trainer-assigned + client self-created, deduplicated
                                // Exclude client NOTEs — trainers only see FREE, TEST_SIMULATION and TRAINER_ASSIGNED
                                val allTrainings = (trainingsResult.data + clientTrainings)
                                    .distinctBy { it.id }
                                    .filter { it.trainingType != TrainingType.NOTE || it.trainerId == user.id }

                                val groups = when (groupsResult) {
                                    is com.oppositrack.core.util.Result.Success -> groupsResult.data
                                    is com.oppositrack.core.util.Result.Error -> emptyList()
                                }

                                // Grupos sin miembros activos, con un único conteo
                                // batch en lugar de una consulta por grupo. Si el
                                // conteo falla, no marcamos ningún grupo como vacío
                                // (mismo comportamiento que antes ante un error).
                                val memberCountsResult = getGroupMemberCountsUseCase(groups.map { it.id })
                                val emptyGroupIds = if (memberCountsResult is com.oppositrack.core.util.Result.Success) {
                                    groups
                                        .filter { group -> (memberCountsResult.data[group.id] ?: 0) == 0 }
                                        .map { it.id }
                                        .toSet()
                                } else {
                                    emptySet()
                                }

                                val oppositions = when (oppositionsResult) {
                                    is com.oppositrack.core.util.Result.Success -> oppositionsResult.data
                                    is com.oppositrack.core.util.Result.Error -> emptyList()
                                }

                                updateState {
                                    copy(
                                        trainerId = user.id,
                                        allTrainings = allTrainings,
                                        availableClients = clients,
                                        availableGroups = groups,
                                        emptyGroupIds = emptyGroupIds,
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
    val trainerId: String = "",
    val allTrainings: List<Training> = emptyList(),
    val selectedGroup: TrainerGroup? = null,
    val selectedClient: User? = null,
    val selectedOpposition: Opposition? = null,
    val trainingFilterType: TrainingFilterType = TrainingFilterType.ALL,
    val availableGroups: List<TrainerGroup> = emptyList(),
    val emptyGroupIds: Set<String> = emptySet(),
    val availableClients: List<User> = emptyList(),
    val availableOppositions: List<Opposition> = emptyList(),
    val showMonthPicker: Boolean = false,
    val showFilterDialog: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null
) : UiState {
    /**
     * Filter trainings by selected date, type (ALL/INDIVIDUAL/GROUP), group, client, and opposition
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

            // Filter by training type (ALL/INDIVIDUAL/GROUP)
            result = when (trainingFilterType) {
                TrainingFilterType.INDIVIDUAL -> result.filter { it.groupId == null }
                TrainingFilterType.GROUP -> result.filter { it.groupId != null }
                TrainingFilterType.ALL -> result
            }

            // Filter by selected client (only if filter type allows it)
            // When filter type is GROUP, ignore client filter
            if (trainingFilterType != TrainingFilterType.GROUP) {
                selectedClient?.let { client ->
                    result = result.filter { it.clientId == client.id }
                }
            }

            // Filter by selected group (only if filter type allows it)
            // When filter type is INDIVIDUAL, ignore group filter
            if (trainingFilterType != TrainingFilterType.INDIVIDUAL) {
                selectedGroup?.let { group ->
                    result = result.filter { training ->
                        training.groupId == group.id
                    }
                }
            }

            // Filter by selected opposition (applies to all types)
            selectedOpposition?.let { opposition ->
                val clientIdsWithOpposition = availableClients
                    .filter { it.oppositionId == opposition.id }
                    .map { it.id }
                    .toSet()

                result = result.filter { training ->
                    training.clientId in clientIdsWithOpposition
                }
            }

            // Notes first, then by scheduledDate descending
            return result.sortedWith(
                compareByDescending<Training> { it.isNote }.thenByDescending { it.scheduledDate }
            )
        }

    /**
     * All NOTE-type trainings for the selected date (trainer's own + notes assigned to clients).
     * Rendered at the top of the list before regular trainings.
     */
    val allNotes: List<Training>
        get() = filteredTrainings.filter { it.isNote }

    /**
     * Group filtered NON-NOTE trainings by client
     * Returns map of Client to their trainings for the selected date
     */
    val trainingsGroupedByClient: Map<User, List<Training>>
        get() {
            // Build a map of clientId -> Client
            val clientMap = availableClients.associateBy { it.id }

            // Group non-note trainings by clientId, then convert to User objects
            return filteredTrainings
                .filter { !it.isNote }
                .groupBy { it.clientId }
                .mapNotNull { (clientId, trainings) ->
                    val client = clientMap[clientId]
                    if (client != null) client to trainings else null
                }
                .sortedBy { (client, _) -> client.name }
                .toMap(LinkedHashMap())
        }

    /**
     * Count of all trainings for selected date
     */
    val allCount: Int
        get() = allTrainings.count { training ->
            val trainingDate = training.scheduledDate
                .toLocalDateTime(TimeZone.currentSystemDefault()).date
            trainingDate == selectedDate
        }

    /**
     * Count of individual trainings for selected date (groupId == null)
     */
    val individualCount: Int
        get() = allTrainings.count { training ->
            val trainingDate = training.scheduledDate
                .toLocalDateTime(TimeZone.currentSystemDefault()).date
            trainingDate == selectedDate && training.groupId == null
        }

    /**
     * Count of group trainings for selected date (groupId != null)
     */
    val groupCount: Int
        get() = allTrainings.count { training ->
            val trainingDate = training.scheduledDate
                .toLocalDateTime(TimeZone.currentSystemDefault()).date
            trainingDate == selectedDate && training.groupId != null
        }

    /**
     * Map of groupId to group name for displaying badges
     */
    val groupIdToNameMap: Map<String, String>
        get() = availableGroups.associate { it.id to it.name }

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
    data class FilterByType(val type: TrainingFilterType) : TrainerCalendarEvent()
    data object ClearFilters : TrainerCalendarEvent()
    data object Refresh : TrainerCalendarEvent()
    data class NavigateToTrainingDetail(val trainingId: String) : TrainerCalendarEvent()
}
