package com.oppositrack.presentation.history

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Comment
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.AddResultCommentUseCase
import com.oppositrack.domain.usecase.training.GetCommentsForResultUseCase
import com.oppositrack.presentation.util.buildResultsCsv
import com.oppositrack.presentation.util.resultsCsvFileName
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/**
 * ViewModel del historial de resultados (vista de cliente o de entrenador).
 *
 * Si se pasa [clientId], se muestran los resultados de ese cliente (vista del
 * entrenador). Si es null, se resuelven los del usuario autenticado.
 *
 * La paginación y el filtro por prueba se resuelven en el servidor. Los chips
 * de prueba se cargan aparte, con una consulta ligera de identificadores, para
 * no depender de la página visible.
 */
class ResultHistoryViewModel(
    private val clientId: String?,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val testResultRepository: TestResultRepository,
    private val oppositionRepository: OppositionRepository,
    private val getCommentsForResultUseCase: GetCommentsForResultUseCase,
    private val addResultCommentUseCase: AddResultCommentUseCase
) : BaseViewModel<ResultHistoryState, ResultHistoryEvent>() {

    companion object {
        /** Tamaño de página del historial. */
        private const val PAGE_SIZE = 10
    }

    /** Cliente o usuario cuyos resultados se están mostrando. */
    private var targetId: String? = null

    /** Usuario autenticado: autor de los comentarios (cliente o entrenador). */
    private var currentUserId: String? = null

    /** Token de la última petición de página; descarta respuestas antiguas. */
    private var pageRequestToken = 0

    override fun initialState() = ResultHistoryState()

    init {
        loadData()
    }

    override fun onEvent(event: ResultHistoryEvent) {
        when (event) {
            ResultHistoryEvent.LoadMore -> loadMore()
            ResultHistoryEvent.Refresh -> refresh()
            ResultHistoryEvent.ExportRequested -> exportCsv()
            ResultHistoryEvent.ShareConsumed -> updateState {
                copy(exportCsv = null, exportFileName = null)
            }

            is ResultHistoryEvent.FilterByTest -> {
                updateState { copy(selectedTestId = event.testId) }
                loadFirstPage()
            }

            // ── P-06 · comentarios de una marca ─────────────────────────────
            is ResultHistoryEvent.OpenComments -> openComments(event.resultId)
            ResultHistoryEvent.CloseComments -> updateState {
                copy(
                    commentResultId = null,
                    comments = emptyList(),
                    commentText = "",
                    isLoadingComments = false,
                    isSendingComment = false,
                    commentsError = null,
                    commentError = null
                )
            }
            is ResultHistoryEvent.UpdateCommentText -> updateState {
                copy(commentText = event.text, commentError = null)
            }
            ResultHistoryEvent.SendComment -> sendResultComment()
            ResultHistoryEvent.RetryComments -> loadComments()
        }
    }

    /** Resuelve el destinatario y lanza la carga inicial (chips + primera página). */
    private fun loadData() {
        updateState { copy(isLoading = true, error = null) }
        launch {
            // El usuario autenticado siempre hace falta: es el autor de los
            // comentarios. El historial puede ser del cliente o de un cliente
            // que está viendo el entrenador.
            val user = when (val userResult = getCurrentUserUseCase()) {
                is Result.Success -> userResult.data
                is Result.Error -> null
            }
            currentUserId = user?.id

            val resolved: String? = clientId ?: user?.id

            targetId = resolved
            if (resolved == null) {
                updateState { copy(isLoading = false, error = "Usuario no autenticado") }
                return@launch
            }

            loadMetadata()
            loadFirstPage()
        }
    }

    /** Recarga: primero los chips de prueba y después la primera página. */
    private fun refresh() {
        if (targetId == null) {
            loadData()
            return
        }
        loadMetadata()
        loadFirstPage()
    }

    /**
     * Carga los identificadores de las pruebas con resultados y sus nombres.
     * Un fallo aquí no bloquea el historial: simplemente no aparecen chips.
     */
    private fun loadMetadata() {
        val id = targetId ?: return
        launch {
            val idsResult = testResultRepository.getPhysicalTestIdsForClientResults(id)
            if (idsResult !is Result.Success) return@launch

            val ids = idsResult.data
            val names: Map<String, String> = if (ids.isEmpty()) {
                emptyMap()
            } else {
                when (val testsResult = oppositionRepository.getPhysicalTestsByIds(ids)) {
                    is Result.Success -> testsResult.data.mapValues { (_, test) -> test.name }
                    is Result.Error -> emptyMap()
                }
            }

            updateState { copy(testIds = ids, testNames = names) }
        }
    }

    /** Descarta la lista actual y pide la primera página con el filtro vigente. */
    private fun loadFirstPage() {
        val id = targetId ?: return
        val token = ++pageRequestToken

        updateState {
            copy(
                displayedResults = emptyList(),
                totalCount = null,
                hasMorePages = false,
                isLoading = true,
                isLoadingMore = false,
                error = null
            )
        }

        launch {
            val selectedTestId = state.value.selectedTestId
            val result = testResultRepository.getTestResultsForClientPage(
                clientId = id,
                physicalTestId = selectedTestId,
                limit = PAGE_SIZE,
                offset = 0
            )
            if (token != pageRequestToken) return@launch

            when (result) {
                is Result.Success -> updateState {
                    copy(
                        displayedResults = result.data.items,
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
                        error = result.message ?: "Error al cargar los resultados"
                    )
                }
            }
        }
    }

    /** Añade la siguiente página al final, sin duplicar resultados. */
    private fun loadMore() {
        val id = targetId ?: return
        val current = state.value
        if (current.isLoading || current.isLoadingMore || !current.hasMorePages) return

        val token = pageRequestToken
        updateState { copy(isLoadingMore = true) }

        launch {
            val result = testResultRepository.getTestResultsForClientPage(
                clientId = id,
                physicalTestId = current.selectedTestId,
                limit = PAGE_SIZE,
                offset = current.displayedResults.size
            )
            if (token != pageRequestToken) return@launch

            when (result) {
                is Result.Success -> updateState {
                    val knownIds = displayedResults.mapTo(HashSet()) { it.id }
                    val newItems = result.data.items.filter { knownIds.add(it.id) }
                    val merged = displayedResults + newItems
                    copy(
                        displayedResults = merged,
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
                        error = result.message ?: "Error al cargar más resultados"
                    )
                }
            }
        }
    }

    /**
     * Exporta el historial completo a CSV.
     *
     * Solo aquí se carga la lista completa (sin paginar), aplicando el filtro de
     * prueba en memoria para incluir todo, no solo la página visible.
     */
    private fun exportCsv() {
        val id = targetId ?: return
        if (state.value.isExporting) return
        updateState { copy(isExporting = true) }

        launch {
            when (val result = testResultRepository.getTestResultsForClient(id)) {
                is Result.Success -> {
                    val snapshot = state.value
                    val selectedTestId = snapshot.selectedTestId
                    val exportable = result.data
                        .filter { selectedTestId == null || it.physicalTestId == selectedTestId }
                        .sortedByDescending { it.recordedDate }

                    val csv = buildResultsCsv(exportable, snapshot.testNames)
                    val today = Clock.System.now()
                        .toLocalDateTime(TimeZone.currentSystemDefault())
                        .date

                    updateState {
                        copy(
                            isExporting = false,
                            exportCsv = csv,
                            exportFileName = resultsCsvFileName(today)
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

    // =========================================================================
    // P-06 · COMENTARIOS DE UNA MARCA
    // =========================================================================

    /** Abre la hoja de comentarios de [resultId] y carga los existentes. */
    private fun openComments(resultId: String) {
        if (state.value.commentResultId == resultId && state.value.comments.isNotEmpty()) return
        updateState {
            copy(
                commentResultId = resultId,
                comments = emptyList(),
                commentText = "",
                commentsError = null,
                commentError = null,
                isLoadingComments = true
            )
        }
        loadComments()
    }

    /**
     * Carga los comentarios de la marca abierta. Se descarta la respuesta si
     * mientras tanto el usuario abrió otra marca.
     */
    private fun loadComments() {
        val resultId = state.value.commentResultId ?: return
        updateState { copy(isLoadingComments = true, commentsError = null) }
        launch {
            getCommentsForResultUseCase(
                GetCommentsForResultUseCase.Params(testResultId = resultId)
            ).handleResult(
                onSuccess = { comments ->
                    if (state.value.commentResultId != resultId) return@handleResult
                    updateState {
                        copy(isLoadingComments = false, comments = comments, commentsError = null)
                    }
                },
                onError = { _, message ->
                    if (state.value.commentResultId != resultId) return@handleResult
                    updateState {
                        copy(
                            isLoadingComments = false,
                            commentsError = message
                                ?: "No se pudieron cargar los comentarios. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    /**
     * Publica un comentario del usuario actual en la marca abierta.
     * En la vista del entrenador el autor es él; en la del cliente, el cliente.
     */
    private fun sendResultComment() {
        val resultId = state.value.commentResultId ?: return
        if (state.value.isSendingComment) return

        val authorId = currentUserId
        if (authorId.isNullOrBlank()) {
            updateState {
                copy(commentError = "No se pudo identificar tu usuario. Vuelve a iniciar sesión.")
            }
            return
        }

        val content = state.value.commentText.trim()
        if (content.isEmpty()) {
            updateState { copy(commentError = "Escribe un comentario antes de enviarlo") }
            return
        }
        if (content.length > AddResultCommentUseCase.MAX_LENGTH) {
            updateState {
                copy(
                    commentError = "El comentario no puede superar los " +
                        "${AddResultCommentUseCase.MAX_LENGTH} caracteres"
                )
            }
            return
        }

        updateState { copy(isSendingComment = true, commentError = null) }
        launch {
            addResultCommentUseCase(
                AddResultCommentUseCase.Params(
                    testResultId = resultId,
                    authorId = authorId,
                    content = content
                )
            ).handleResult(
                onSuccess = { comment ->
                    if (state.value.commentResultId != resultId) return@handleResult
                    updateState {
                        copy(
                            comments = comments + comment,
                            isSendingComment = false,
                            commentText = "",
                            commentError = null
                        )
                    }
                },
                onError = { _, message ->
                    if (state.value.commentResultId != resultId) return@handleResult
                    updateState {
                        copy(
                            isSendingComment = false,
                            commentError = message
                                ?: "No se pudo publicar el comentario. Inténtalo de nuevo."
                        )
                    }
                }
            )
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

data class ResultHistoryState(
    val displayedResults: List<TestResult> = emptyList(),
    val testIds: List<String> = emptyList(),
    val testNames: Map<String, String> = emptyMap(),   // physicalTestId → nombre visible
    val selectedTestId: String? = null,
    val totalCount: Int? = null,
    val hasMorePages: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val isExporting: Boolean = false,
    /** CSV completo pendiente de compartir como archivo; null si no hay. */
    val exportCsv: String? = null,
    /** Nombre del archivo CSV, con fecha del día de la exportación. */
    val exportFileName: String? = null,

    // ── P-06 · comentarios de una marca ──────────────────────────────────
    /** Marca cuyos comentarios están abiertos en la hoja; null = hoja cerrada. */
    val commentResultId: String? = null,
    val comments: List<Comment> = emptyList(),
    val isLoadingComments: Boolean = false,
    val commentText: String = "",
    val isSendingComment: Boolean = false,
    /** Error al cargar la lista de comentarios (se puede reintentar). */
    val commentsError: String? = null,
    /** Error al enviar el comentario (el texto se conserva). */
    val commentError: String? = null
) : UiState {

    /** Texto por encima del máximo del dominio: se avisa en el formulario. */
    val isCommentTooLong: Boolean
        get() = commentText.length > AddResultCommentUseCase.MAX_LENGTH

    /** Habilita "Enviar" solo con un comentario válido y sin envío en curso. */
    val canSendComment: Boolean
        get() = !isSendingComment && commentText.isNotBlank() && !isCommentTooLong
}

sealed class ResultHistoryEvent : UiEvent {
    data object LoadMore : ResultHistoryEvent()
    data object Refresh : ResultHistoryEvent()

    /** Solicita el CSV completo; el ViewModel lo deja en [ResultHistoryState.exportCsv]. */
    data object ExportRequested : ResultHistoryEvent()

    /** La pantalla ya compartió el archivo; limpia el CSV pendiente. */
    data object ShareConsumed : ResultHistoryEvent()

    data class FilterByTest(val testId: String?) : ResultHistoryEvent()

    // P-06 · comentarios de una marca
    data class OpenComments(val resultId: String) : ResultHistoryEvent()
    data object CloseComments : ResultHistoryEvent()
    data class UpdateCommentText(val text: String) : ResultHistoryEvent()
    data object SendComment : ResultHistoryEvent()
    data object RetryComments : ResultHistoryEvent()
}
