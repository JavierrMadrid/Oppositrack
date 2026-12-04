package com.oppositrack.presentation.history

import androidx.lifecycle.viewModelScope
import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.presentation.util.buildTrainingsCsv
import com.oppositrack.presentation.util.trainingsCsvFileName
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/**
 * ViewModel del historial de entrenamientos de un cliente (vista del entrenador).
 *
 * La paginación y el filtrado se resuelven en el servidor: cada página trae
 * [PAGE_SIZE] entrenamientos ya ordenados por fecha descendente, junto con el
 * total de filas que cumplen el filtro. Los filtros (grupo, tipo y búsqueda por
 * título) se envían al repositorio en cada petición.
 *
 * Las respuestas que llegan tarde se descartan con un token de petición, de
 * forma que cambiar de filtro o escribir rápido nunca pinta datos obsoletos.
 */
class TrainingHistoryViewModel(
    private val clientId: String,
    private val trainingRepository: TrainingRepository,
    private val groupRepository: GroupRepository
) : BaseViewModel<TrainingHistoryState, TrainingHistoryEvent>() {

    companion object {
        /** Tamaño de página del historial. */
        private const val PAGE_SIZE = 10

        /** Espera antes de buscar, para no lanzar una petición por pulsación. */
        private const val SEARCH_DEBOUNCE_MS = 300L
    }

    /** Token de la última petición de página; descarta respuestas antiguas. */
    private var pageRequestToken = 0

    /** Búsqueda pendiente del debounce, cancelable al cambiar de filtro. */
    private var searchJob: Job? = null

    override fun initialState() = TrainingHistoryState(clientId = clientId)

    init {
        loadGroups()
        loadFirstPage()
    }

    override fun onEvent(event: TrainingHistoryEvent) {
        when (event) {
            TrainingHistoryEvent.LoadMore -> loadMore()
            TrainingHistoryEvent.Refresh -> {
                loadGroups()
                loadFirstPage()
            }
            TrainingHistoryEvent.ExportRequested -> exportCsv()
            TrainingHistoryEvent.ShareConsumed -> updateState {
                copy(exportCsv = null, exportFileName = null)
            }

            is TrainingHistoryEvent.FilterByGroup -> {
                searchJob?.cancel()
                updateState { copy(selectedGroupId = event.groupId) }
                loadFirstPage()
            }

            is TrainingHistoryEvent.FilterByType -> {
                searchJob?.cancel()
                updateState { copy(selectedType = event.type) }
                loadFirstPage()
            }

            is TrainingHistoryEvent.Search -> onSearch(event.query)
        }
    }

    /**
     * Carga los grupos del cliente sin bloquear el historial. Si falla, la
     * pantalla se queda sin chips de grupo: son un filtro opcional.
     */
    private fun loadGroups() {
        launch {
            when (val result = groupRepository.getGroupsForClient(clientId)) {
                is Result.Success -> updateState { copy(groups = result.data) }
                is Result.Error -> Unit
            }
        }
    }

    /** Busca con debounce: guarda el texto al instante y espera antes de pedir. */
    private fun onSearch(query: String) {
        updateState { copy(searchQuery = query) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            loadFirstPage()
        }
    }

    /** Descarta la lista actual y pide la primera página con los filtros vigentes. */
    private fun loadFirstPage() {
        val token = ++pageRequestToken
        updateState {
            copy(
                displayedTrainings = emptyList(),
                totalCount = null,
                hasMorePages = false,
                isLoading = true,
                isLoadingMore = false,
                error = null
            )
        }

        launch {
            val filters = state.value
            val result = trainingRepository.getTrainingsForClientHistoryPage(
                clientId = clientId,
                groupId = filters.selectedGroupId,
                trainingType = filters.selectedType,
                searchQuery = filters.searchQuery.takeIf { it.isNotBlank() },
                limit = PAGE_SIZE,
                offset = 0
            )
            if (token != pageRequestToken) return@launch

            when (result) {
                is Result.Success -> updateState {
                    copy(
                        displayedTrainings = result.data.items,
                        totalCount = result.data.total,
                        hasMorePages = hasMorePagesAfter(
                            total = result.data.total,
                            pageItemCount = result.data.items.size,
                            loadedCount = result.data.items.size
                        ),
                        isLoading = false
                    )
                }

                is Result.Error -> updateState {
                    copy(
                        isLoading = false,
                        error = result.message ?: "Error al cargar el historial"
                    )
                }
            }
        }
    }

    /** Añade la siguiente página al final, sin duplicar entrenamientos. */
    private fun loadMore() {
        val current = state.value
        if (current.isLoading || current.isLoadingMore || !current.hasMorePages) return

        val token = pageRequestToken
        updateState { copy(isLoadingMore = true) }

        launch {
            val filters = state.value
            val result = trainingRepository.getTrainingsForClientHistoryPage(
                clientId = clientId,
                groupId = filters.selectedGroupId,
                trainingType = filters.selectedType,
                searchQuery = filters.searchQuery.takeIf { it.isNotBlank() },
                limit = PAGE_SIZE,
                offset = current.displayedTrainings.size
            )
            if (token != pageRequestToken) return@launch

            when (result) {
                is Result.Success -> updateState {
                    val knownIds = displayedTrainings.mapTo(HashSet()) { it.id }
                    val newItems = result.data.items.filter { knownIds.add(it.id) }
                    val merged = displayedTrainings + newItems
                    copy(
                        displayedTrainings = merged,
                        totalCount = result.data.total ?: totalCount,
                        hasMorePages = hasMorePagesAfter(
                            total = result.data.total,
                            pageItemCount = result.data.items.size,
                            loadedCount = merged.size
                        ),
                        isLoadingMore = false,
                        error = null
                    )
                }

                is Result.Error -> updateState {
                    copy(
                        isLoadingMore = false,
                        error = result.message ?: "Error al cargar más entrenamientos"
                    )
                }
            }
        }
    }

    /**
     * Exporta el historial completo a CSV.
     *
     * Solo aquí se carga la lista completa (sin paginar): la exportación debe
     * incluir todo lo que cumple los filtros, no únicamente la página visible.
     */
    private fun exportCsv() {
        if (state.value.isExporting) return
        updateState { copy(isExporting = true) }

        launch {
            val filters = state.value
            when (val result = trainingRepository.getTrainingsForClient(clientId)) {
                is Result.Success -> {
                    val groupNames = filters.groups.associate { it.id to it.name }
                    val exportable = result.data
                        .filter { it.trainingType != TrainingType.NOTE }
                        .filter { filters.selectedGroupId == null || it.groupId == filters.selectedGroupId }
                        .filter { filters.selectedType == null || it.trainingType == filters.selectedType }
                        .filter {
                            filters.searchQuery.isBlank() ||
                                it.title.contains(filters.searchQuery, ignoreCase = true)
                        }
                        .sortedByDescending { it.scheduledDate }

                    val csv = buildTrainingsCsv(exportable, groupNames)
                    val today = Clock.System.now()
                        .toLocalDateTime(TimeZone.currentSystemDefault())
                        .date

                    updateState {
                        copy(
                            isExporting = false,
                            exportCsv = csv,
                            exportFileName = trainingsCsvFileName(today)
                        )
                    }
                }

                is Result.Error -> updateState {
                    copy(
                        isExporting = false,
                        error = result.message ?: "No se pudo exportar el historial"
                    )
                }
            }
        }
    }

    /**
     * Decide si quedan más páginas: con total del servidor se compara con lo
     * cargado; sin total se asume que una página incompleta es la última.
     */
    private fun hasMorePagesAfter(
        total: Int?,
        pageItemCount: Int,
        loadedCount: Int
    ): Boolean = total?.let { loadedCount < it } ?: (pageItemCount == PAGE_SIZE)
}

data class TrainingHistoryState(
    val clientId: String,
    val displayedTrainings: List<Training> = emptyList(),
    val groups: List<TrainerGroup> = emptyList(),
    val selectedGroupId: String? = null,
    val selectedType: TrainingType? = null,
    val searchQuery: String = "",
    val totalCount: Int? = null,
    val hasMorePages: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val isExporting: Boolean = false,
    /** CSV completo pendiente de compartir como archivo; null si no hay. */
    val exportCsv: String? = null,
    /** Nombre del archivo CSV, con fecha del día de la exportación. */
    val exportFileName: String? = null
) : UiState

sealed class TrainingHistoryEvent : UiEvent {
    data object LoadMore : TrainingHistoryEvent()
    data object Refresh : TrainingHistoryEvent()

    /** Solicita el CSV completo; el ViewModel lo deja en [TrainingHistoryState.exportCsv]. */
    data object ExportRequested : TrainingHistoryEvent()

    /** La pantalla ya compartió el archivo; limpia el CSV pendiente. */
    data object ShareConsumed : TrainingHistoryEvent()

    data class FilterByGroup(val groupId: String?) : TrainingHistoryEvent()
    data class FilterByType(val type: TrainingType?) : TrainingHistoryEvent()
    data class Search(val query: String) : TrainingHistoryEvent()
}
