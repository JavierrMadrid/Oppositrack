package com.oppositrack.presentation.history

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.repository.TrainingRepository
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * ViewModel for paginated training history screen (trainer view of client).
 *
 * Loads all trainings for a client, then paginates + filters in-memory.
 * Filters: group, search by title.
 *
 * Results are cached per clientId for 5 minutes to avoid repeated network calls
 * when the user navigates back and forth.
 */
class TrainingHistoryViewModel(
    private val clientId: String,
    private val trainingRepository: TrainingRepository,
    private val groupRepository: GroupRepository
) : BaseViewModel<TrainingHistoryState, TrainingHistoryEvent>() {

    companion object {
        private const val PAGE_SIZE = 10
        private const val CACHE_TTL_MS = 5 * 60 * 1000L // 5 minutes

        // In-memory cache: clientId → (timestamp, trainings)
        private val trainingsCache = mutableMapOf<String, Pair<Instant, List<Training>>>()
        private val groupsCache = mutableMapOf<String, Pair<Instant, List<TrainerGroup>>>()

        fun invalidateCache(clientId: String) {
            trainingsCache.remove(clientId)
            groupsCache.remove(clientId)
        }
    }

    override fun initialState() = TrainingHistoryState(clientId = clientId)

    init {
        loadData()
    }

    override fun onEvent(event: TrainingHistoryEvent) {
        when (event) {
            is TrainingHistoryEvent.LoadMore -> loadMore()
            is TrainingHistoryEvent.FilterByGroup -> updateState {
                copy(selectedGroupId = event.groupId, currentPage = 1).withFiltered(allTrainings)
            }
            is TrainingHistoryEvent.FilterByType -> updateState {
                copy(selectedType = event.type, currentPage = 1).withFiltered(allTrainings)
            }
            is TrainingHistoryEvent.Search -> updateState {
                copy(searchQuery = event.query, currentPage = 1).withFiltered(allTrainings)
            }
            TrainingHistoryEvent.Refresh -> {
                invalidateCache(clientId)
                loadData()
            }
        }
    }

    private fun loadData() {
        val now = Clock.System.now()

        // Check cache validity
        val cachedTrainings = trainingsCache[clientId]
        val cachedGroups = groupsCache[clientId]
        val cacheValid = cachedTrainings != null &&
                (now.toEpochMilliseconds() - cachedTrainings.first.toEpochMilliseconds()) < CACHE_TTL_MS

        if (cacheValid) {
            val trainings = cachedTrainings.second
            val groups = cachedGroups?.second ?: emptyList()
            updateState {
                copy(
                    allTrainings = trainings,
                    groups = groups,
                    isLoading = false
                ).withFiltered(trainings)
            }
            return
        }

        updateState { copy(isLoading = true, error = null) }
        launch {
            val trainingsResult = trainingRepository.getTrainingsForClient(clientId)
            val groupsResult = groupRepository.getGroupsForClient(clientId)

            val groups = if (groupsResult is Result.Success) groupsResult.data else emptyList()

            trainingsResult.handleResult(
                onSuccess = { trainings ->
                    val sorted = trainings.sortedByDescending { it.scheduledDate }

                    // Populate cache
                    trainingsCache[clientId] = Pair(Clock.System.now(), sorted)
                    groupsCache[clientId] = Pair(Clock.System.now(), groups)

                    updateState {
                        copy(
                            allTrainings = sorted,
                            groups = groups,
                            isLoading = false
                        ).withFiltered(sorted)
                    }
                },
                onError = { _, message ->
                    updateState { copy(isLoading = false, error = message ?: "Error al cargar historial") }
                }
            )
        }
    }

    private fun loadMore() {
        if (state.value.hasMorePages) {
            updateState { copy(currentPage = currentPage + 1).withFiltered(allTrainings) }
        }
    }
}

private fun TrainingHistoryState.withFiltered(all: List<Training>): TrainingHistoryState {
    // Always exclude NOTEs from history — they are not trainings
    val filtered = all.filter { training ->
        val isNotNote = training.trainingType != TrainingType.NOTE
        val matchesGroup = selectedGroupId == null || training.groupId == selectedGroupId
        val matchesType = selectedType == null || training.trainingType == selectedType
        val matchesSearch = searchQuery.isBlank() ||
            training.title.contains(searchQuery, ignoreCase = true)
        isNotNote && matchesGroup && matchesType && matchesSearch
    }
    val displayed = filtered.take(currentPage * PAGE_SIZE)
    return copy(
        allTrainings = all,
        filteredTrainings = filtered,
        displayedTrainings = displayed,
        hasMorePages = displayed.size < filtered.size
    )
}

private const val PAGE_SIZE = 10

data class TrainingHistoryState(
    val clientId: String,
    val allTrainings: List<Training> = emptyList(),
    val filteredTrainings: List<Training> = emptyList(),
    val displayedTrainings: List<Training> = emptyList(),
    val groups: List<TrainerGroup> = emptyList(),
    val selectedGroupId: String? = null,
    val selectedType: TrainingType? = null,
    val searchQuery: String = "",
    val currentPage: Int = 1,
    val hasMorePages: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null
) : UiState

sealed class TrainingHistoryEvent : UiEvent {
    data object LoadMore : TrainingHistoryEvent()
    data object Refresh : TrainingHistoryEvent()
    data class FilterByGroup(val groupId: String?) : TrainingHistoryEvent()
    data class FilterByType(val type: TrainingType?) : TrainingHistoryEvent()
    data class Search(val query: String) : TrainingHistoryEvent()
}
