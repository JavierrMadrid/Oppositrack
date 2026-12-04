package com.oppositrack.presentation.history

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeCommentRepository
import com.oppositrack.data.repository.fake.FakeOppositionRepository
import com.oppositrack.data.repository.fake.FakeTestResultRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.AddResultCommentUseCase
import com.oppositrack.domain.usecase.training.GetCommentsForResultUseCase
import com.oppositrack.presentation.util.resultsCsvFileName
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * P-06 · comentarios de una marca desde el historial de resultados.
 *
 * Cubre la vista del cliente (clientId null = usuario actual) y la del
 * entrenador (clientId explícito): abrir la hoja, cargar, enviar como el
 * usuario autenticado y los estados de error.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ResultHistoryViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var testResultRepository: FakeTestResultRepository
    private lateinit var oppositionRepository: FakeOppositionRepository
    private lateinit var commentRepository: FakeCommentRepository
    private lateinit var userRepository: FakeUserRepository

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)
        testResultRepository = FakeTestResultRepository()
        oppositionRepository = FakeOppositionRepository()
        commentRepository = FakeCommentRepository()
        userRepository = FakeUserRepository()
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        commentRepository.clear()
        userRepository.clear()
    }

    @Test
    fun `loads the comments of the selected result`() = runTest(dispatcher) {
        seedComment(content = "Buen ritmo en la última serie")

        val viewModel = createViewModel(clientId = null)
        awaitState(viewModel) { !it.isLoading && it.displayedResults.isNotEmpty() }

        viewModel.onEvent(ResultHistoryEvent.OpenComments(RESULT_ID))
        val state = awaitState(viewModel) {
            it.commentResultId == RESULT_ID && !it.isLoadingComments && it.comments.isNotEmpty()
        }

        assertEquals(1, state.comments.size)
        assertEquals("Buen ritmo en la última serie", state.comments.first().content)
    }

    @Test
    fun `adds a comment as the current user from the trainer view`() = runTest(dispatcher) {
        val viewModel = createViewModel(clientId = CLIENT_ID, currentUserId = TRAINER_ID)
        awaitState(viewModel) { !it.isLoading && it.displayedResults.isNotEmpty() }

        viewModel.onEvent(ResultHistoryEvent.OpenComments(RESULT_ID))
        awaitState(viewModel) { it.commentResultId == RESULT_ID && !it.isLoadingComments }

        viewModel.onEvent(ResultHistoryEvent.UpdateCommentText("  Marca revisada  "))
        viewModel.onEvent(ResultHistoryEvent.SendComment)

        val state = awaitState(viewModel) {
            it.comments.size == 1 && !it.isSendingComment
        }
        assertEquals(TRAINER_ID, state.comments.first().authorId)
        assertEquals("Marca revisada", state.comments.first().content)
        assertEquals("", state.commentText)
        assertNull(state.commentError)
        assertEquals(1, commentRepository.allComments().size)
    }

    @Test
    fun `shows an error when comments fail to load and retries`() = runTest(dispatcher) {
        commentRepository.failGetComments = true

        val viewModel = createViewModel(clientId = null)
        awaitState(viewModel) { !it.isLoading && it.displayedResults.isNotEmpty() }

        viewModel.onEvent(ResultHistoryEvent.OpenComments(RESULT_ID))
        val failed = awaitState(viewModel) {
            it.commentResultId == RESULT_ID && !it.isLoadingComments && it.commentsError != null
        }
        assertEquals("No se pudieron cargar los comentarios", failed.commentsError)
        assertTrue(failed.comments.isEmpty())

        commentRepository.failGetComments = false
        seedComment(content = "Comentario recuperado")
        viewModel.onEvent(ResultHistoryEvent.RetryComments)

        val recovered = awaitState(viewModel) {
            !it.isLoadingComments && it.comments.isNotEmpty()
        }
        assertEquals(1, recovered.comments.size)
        assertNull(recovered.commentsError)
    }

    @Test
    fun `keeps the text when sending a comment fails`() = runTest(dispatcher) {
        commentRepository.failAddResultComment = true

        val viewModel = createViewModel(clientId = null)
        awaitState(viewModel) { !it.isLoading && it.displayedResults.isNotEmpty() }

        viewModel.onEvent(ResultHistoryEvent.OpenComments(RESULT_ID))
        awaitState(viewModel) { it.commentResultId == RESULT_ID && !it.isLoadingComments }

        viewModel.onEvent(ResultHistoryEvent.UpdateCommentText("Comentario que falla"))
        viewModel.onEvent(ResultHistoryEvent.SendComment)

        val state = awaitState(viewModel) {
            it.commentResultId == RESULT_ID && !it.isSendingComment && it.commentError != null
        }
        assertEquals("Comentario que falla", state.commentText)
        assertTrue(state.comments.isEmpty())
        assertEquals("No se pudo publicar el comentario", state.commentError)
    }

    @Test
    fun `does not send an empty comment`() = runTest(dispatcher) {
        val viewModel = createViewModel(clientId = null)
        awaitState(viewModel) { !it.isLoading && it.displayedResults.isNotEmpty() }

        viewModel.onEvent(ResultHistoryEvent.OpenComments(RESULT_ID))
        awaitState(viewModel) { it.commentResultId == RESULT_ID && !it.isLoadingComments }

        viewModel.onEvent(ResultHistoryEvent.UpdateCommentText("   "))
        viewModel.onEvent(ResultHistoryEvent.SendComment)

        val state = viewModel.state.value
        assertEquals("Escribe un comentario antes de enviarlo", state.commentError)
        assertTrue(state.comments.isEmpty())
        assertTrue(commentRepository.allComments().isEmpty())
    }

    @Test
    fun `closing the sheet clears the comments and the draft`() = runTest(dispatcher) {
        seedComment(content = "Comentario previo")

        val viewModel = createViewModel(clientId = null)
        awaitState(viewModel) { !it.isLoading && it.displayedResults.isNotEmpty() }

        viewModel.onEvent(ResultHistoryEvent.OpenComments(RESULT_ID))
        awaitState(viewModel) { it.comments.isNotEmpty() }
        viewModel.onEvent(ResultHistoryEvent.UpdateCommentText("Borrador"))
        viewModel.onEvent(ResultHistoryEvent.CloseComments)

        val state = viewModel.state.value
        assertNull(state.commentResultId)
        assertTrue(state.comments.isEmpty())
        assertEquals("", state.commentText)
        assertNull(state.commentError)
        assertNull(state.commentsError)
    }

    // =========================================================================
    // P-22 · EXPORTACIÓN COMO ARCHIVO
    // =========================================================================

    @Test
    fun `exports the raw csv and a dated file name`() = runTest(dispatcher) {
        val viewModel = createViewModel(clientId = null)
        awaitState(viewModel) { !it.isLoading && it.displayedResults.isNotEmpty() }

        viewModel.onEvent(ResultHistoryEvent.ExportRequested)
        val state = awaitState(viewModel) { !it.isExporting && it.exportCsv != null }

        val csv = state.exportCsv!!
        assertTrue(csv.startsWith("Fecha;Prueba;Valor;Apto;Notas"))
        // Ya no se pega el prefijo de texto que usaba la hoja de compartir.
        assertFalse(csv.contains("Oppositrack"))
        assertFalse(csv.contains("CSV de resultados"))

        val today = Clock.System.now()
            .toLocalDateTime(TimeZone.currentSystemDefault())
            .date
        assertEquals(resultsCsvFileName(today), state.exportFileName)
        assertTrue(state.exportFileName!!.endsWith(".csv"))
    }

    @Test
    fun `consuming the share clears the pending csv`() = runTest(dispatcher) {
        val viewModel = createViewModel(clientId = null)
        awaitState(viewModel) { !it.isLoading && it.displayedResults.isNotEmpty() }

        viewModel.onEvent(ResultHistoryEvent.ExportRequested)
        awaitState(viewModel) { it.exportCsv != null }

        viewModel.onEvent(ResultHistoryEvent.ShareConsumed)
        assertNull(viewModel.state.value.exportCsv)
        assertNull(viewModel.state.value.exportFileName)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun seedComment(
        content: String,
        authorId: String = TRAINER_ID
    ) {
        commentRepository.seedComment(
            authorId = authorId,
            content = content,
            createdAt = Clock.System.now(),
            testResultId = RESULT_ID
        )
    }

    private fun createViewModel(
        clientId: String?,
        currentUserId: String = CLIENT_ID
    ) = ResultHistoryViewModel(
        clientId = clientId,
        getCurrentUserUseCase = GetCurrentUserUseCase(
            authRepository = FakeAuthRepository(currentUserId),
            userRepository = userRepository
        ),
        testResultRepository = testResultRepository,
        oppositionRepository = oppositionRepository,
        getCommentsForResultUseCase = GetCommentsForResultUseCase(commentRepository),
        addResultCommentUseCase = AddResultCommentUseCase(commentRepository)
    )

    private suspend fun awaitState(
        viewModel: ResultHistoryViewModel,
        predicate: (ResultHistoryState) -> Boolean
    ): ResultHistoryState {
        val deadline = TimeSource.Monotonic.markNow() + 5.seconds
        while (TimeSource.Monotonic.markNow() < deadline) {
            val state = viewModel.state.value
            if (predicate(state)) return state
            withContext(Dispatchers.Default) { delay(2) }
        }
        throw AssertionError("Timeout esperando el estado del ViewModel: ${viewModel.state.value}")
    }

    private companion object {
        const val CLIENT_ID = "fake-client-1"
        const val TRAINER_ID = "fake-trainer-1"
        const val RESULT_ID = "fake-result-3"
    }
}
