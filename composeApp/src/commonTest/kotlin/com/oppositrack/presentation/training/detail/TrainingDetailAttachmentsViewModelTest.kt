package com.oppositrack.presentation.training.detail

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeOppositionRepository
import com.oppositrack.data.repository.fake.FakeTestResultRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.Attachment
import com.oppositrack.domain.model.AttachmentType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.repository.AuthRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.training.AddCommentUseCase
import com.oppositrack.domain.usecase.training.AddSessionMediaUseCase
import com.oppositrack.domain.usecase.training.CompleteTrainingUseCase
import com.oppositrack.domain.usecase.training.CreateTrainingUseCase
import com.oppositrack.domain.usecase.training.DeleteSessionMediaUseCase
import com.oppositrack.domain.usecase.training.DeleteTrainingUseCase
import com.oppositrack.domain.usecase.training.DuplicateTrainingUseCase
import com.oppositrack.domain.usecase.training.GetTrainingDetailUseCase
import com.oppositrack.domain.usecase.training.SetExerciseCompletedUseCase
import com.oppositrack.domain.usecase.training.StartTrainingSessionUseCase
import com.oppositrack.domain.usecase.training.UpdateTrainingFeedbackUseCase
import com.oppositrack.domain.usecase.user.GetUserByIdUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * P-17 · notas de voz y vídeo en el detalle de sesión.
 *
 * Cubre la carga de adjuntos con nombres de autor, la subida (éxito, error de
 * repositorio y validaciones de tamaño/MIME), el borrado propio, ajeno y por
 * el entrenador, la renovación al refrescar y el toggle de reproducción.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TrainingDetailAttachmentsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var trainingRepository: FakeTrainingRepository

    private companion object {
        const val TRAINING_ID = "fake-training-1"
        const val CLIENT_ID = "fake-client-1"
        const val TRAINER_ID = "fake-trainer-1"
    }

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)
        trainingRepository = FakeTrainingRepository()
        trainingRepository.currentUserId = CLIENT_ID
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loads attachments and resolves the author name`() = runTest(dispatcher) {
        addStoredAttachment(
            uploadedBy = TRAINER_ID,
            fileName = "correccion.m4a",
            type = AttachmentType.AUDIO,
            durationSeconds = 24
        )

        val viewModel = createLoadedViewModel()
        val state = awaitState(viewModel) { it.attachments.isNotEmpty() && it.attachmentAuthorNames.isNotEmpty() }

        assertEquals(1, state.attachments.size)
        val attachment = state.attachments.single()
        assertEquals(AttachmentType.AUDIO, attachment.fileType)
        assertEquals(24, attachment.durationSeconds)
        assertEquals("Test Trainer", state.attachmentAuthorNames[TRAINER_ID])
        assertFalse(state.isLoadingAttachments)
    }

    @Test
    fun `uploads an audio and appends it without reloading`() = runTest(dispatcher) {
        val viewModel = createLoadedViewModel()
        assertEquals(0, viewModel.state.value.attachments.size)

        viewModel.onEvent(
            TrainingDetailEvent.UploadAttachment(
                fileName = "nota de voz.m4a",
                mimeType = "audio/mp4",
                fileData = ByteArray(64) { 1 },
                durationSeconds = 12
            )
        )
        val state = awaitState(viewModel) {
            !it.isUploadingAttachment && it.attachments.isNotEmpty()
        }

        val attachment = state.attachments.single()
        assertEquals("nota de voz.m4a", attachment.fileName)
        assertEquals(AttachmentType.AUDIO, attachment.fileType)
        assertEquals(CLIENT_ID, attachment.uploadedBy)
        assertEquals(12, attachment.durationSeconds)
        assertTrue(attachment.fileUrl.startsWith("fake-signed://"))
        assertEquals("Test Client", state.attachmentAuthorNames[CLIENT_ID])
        assertNull(state.attachmentError)
        assertNull(state.uploadingAttachmentName)
        assertEquals(1, trainingRepository.getAttachments(TRAINING_ID).getOrNull()?.size)
    }

    @Test
    fun `keeps the error message when the upload fails`() = runTest(dispatcher) {
        trainingRepository.failAddAttachment = IllegalStateException("storage caído")
        val viewModel = createLoadedViewModel()

        viewModel.onEvent(
            TrainingDetailEvent.UploadAttachment(
                fileName = "nota.m4a",
                mimeType = "audio/mp4",
                fileData = ByteArray(8),
                durationSeconds = 5
            )
        )
        val state = awaitState(viewModel) {
            !it.isUploadingAttachment && it.attachmentError != null
        }

        assertEquals("Error al añadir adjunto", state.attachmentError)
        assertTrue(state.attachments.isEmpty())
        assertNull(state.uploadingAttachmentName)
    }

    @Test
    fun `rejects files over 25 MB before touching storage`() = runTest(dispatcher) {
        val viewModel = createLoadedViewModel()
        val tooBig = ByteArray((AddSessionMediaUseCase.MAX_SIZE_BYTES + 1).toInt())

        viewModel.onEvent(
            TrainingDetailEvent.UploadAttachment(
                fileName = "largo.m4a",
                mimeType = "audio/mp4",
                fileData = tooBig,
                durationSeconds = 30
            )
        )

        val state = viewModel.state.value
        assertEquals("El archivo no puede superar los 25 MB", state.attachmentError)
        assertFalse(state.isUploadingAttachment)
        assertTrue(state.attachments.isEmpty())
        assertTrue(trainingRepository.getAttachments(TRAINING_ID).getOrNull().isNullOrEmpty())
    }

    @Test
    fun `rejects an image mime type`() = runTest(dispatcher) {
        val viewModel = createLoadedViewModel()

        viewModel.onEvent(
            TrainingDetailEvent.UploadAttachment(
                fileName = "foto.jpg",
                mimeType = "image/jpeg",
                fileData = ByteArray(16)
            )
        )

        val state = viewModel.state.value
        assertEquals("Solo se pueden adjuntar notas de voz o vídeos", state.attachmentError)
        assertTrue(state.attachments.isEmpty())
    }

    @Test
    fun `deletes the user's own attachment`() = runTest(dispatcher) {
        addStoredAttachment(
            uploadedBy = CLIENT_ID,
            fileName = "mia.m4a",
            type = AttachmentType.AUDIO,
            durationSeconds = 9
        )
        val viewModel = createLoadedViewModel()
        val loaded = awaitState(viewModel) { it.attachments.isNotEmpty() }
        val attachmentId = loaded.attachments.single().id

        viewModel.onEvent(TrainingDetailEvent.DeleteAttachment(attachmentId))
        val state = awaitState(viewModel) { it.attachments.isEmpty() }

        assertTrue(state.deletingAttachmentIds.isEmpty())
        assertNull(state.attachmentError)
        assertTrue(trainingRepository.getAttachments(TRAINING_ID).getOrNull().isNullOrEmpty())
    }

    @Test
    fun `does not delete an attachment uploaded by someone else`() = runTest(dispatcher) {
        addStoredAttachment(
            uploadedBy = TRAINER_ID,
            fileName = "del entrenador.m4a",
            type = AttachmentType.AUDIO,
            durationSeconds = 9
        )
        val viewModel = createLoadedViewModel()
        val loaded = awaitState(viewModel) { it.attachments.isNotEmpty() }
        val attachmentId = loaded.attachments.single().id

        viewModel.onEvent(TrainingDetailEvent.DeleteAttachment(attachmentId))
        val state = awaitState(viewModel) { it.attachmentError != null }

        assertEquals("No tienes permiso para borrar este adjunto", state.attachmentError)
        assertEquals(1, state.attachments.size)
        assertEquals(1, trainingRepository.getAttachments(TRAINING_ID).getOrNull()?.size)
    }

    @Test
    fun `the trainer can delete the client's attachment`() = runTest(dispatcher) {
        trainingRepository.currentUserId = TRAINER_ID
        addStoredAttachment(
            uploadedBy = CLIENT_ID,
            fileName = "del cliente.m4a",
            type = AttachmentType.AUDIO,
            durationSeconds = 9
        )
        val viewModel = createLoadedViewModel(authUserId = TRAINER_ID)
        val loaded = awaitState(viewModel) { it.attachments.isNotEmpty() }
        val attachmentId = loaded.attachments.single().id

        viewModel.onEvent(TrainingDetailEvent.DeleteAttachment(attachmentId))
        val state = awaitState(viewModel) { it.attachments.isEmpty() }

        assertNull(state.attachmentError)
        assertTrue(trainingRepository.getAttachments(TRAINING_ID).getOrNull().isNullOrEmpty())
    }

    @Test
    fun `refresh picks up attachments added after the first load`() = runTest(dispatcher) {
        val viewModel = createLoadedViewModel()
        awaitState(viewModel) { !it.isLoadingAttachments && it.attachments.isEmpty() }

        addStoredAttachment(
            uploadedBy = TRAINER_ID,
            fileName = "plan.pdf",
            type = AttachmentType.PDF,
            durationSeconds = null
        )

        viewModel.onEvent(TrainingDetailEvent.Refresh)
        val state = awaitState(viewModel) {
            it.attachments.any { attachment -> attachment.fileType == AttachmentType.PDF }
        }

        assertEquals(1, state.attachments.size)
        assertEquals(AttachmentType.PDF, state.attachments.single().fileType)
        // PDF e imágenes se abren con la app del sistema, sin reproductor in-app.
        assertNull(state.playingAttachmentId)
    }

    @Test
    fun `toggles audio playback on and off`() = runTest(dispatcher) {
        addStoredAttachment(
            uploadedBy = CLIENT_ID,
            fileName = "mia.m4a",
            type = AttachmentType.AUDIO,
            durationSeconds = 9
        )
        val viewModel = createLoadedViewModel()
        val loaded = awaitState(viewModel) { it.attachments.isNotEmpty() }
        val attachmentId = loaded.attachments.single().id

        viewModel.onEvent(TrainingDetailEvent.ToggleAttachmentPlayback(attachmentId))
        assertEquals(attachmentId, viewModel.state.value.playingAttachmentId)

        viewModel.onEvent(TrainingDetailEvent.AttachmentPlaybackFinished)
        assertNull(viewModel.state.value.playingAttachmentId)

        viewModel.onEvent(TrainingDetailEvent.ToggleAttachmentPlayback(attachmentId))
        assertEquals(attachmentId, viewModel.state.value.playingAttachmentId)
        viewModel.onEvent(TrainingDetailEvent.ToggleAttachmentPlayback(attachmentId))
        assertNull(viewModel.state.value.playingAttachmentId)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private suspend fun addStoredAttachment(
        uploadedBy: String,
        fileName: String,
        type: AttachmentType,
        durationSeconds: Int?
    ) {
        val result = trainingRepository.addAttachment(
            trainingId = TRAINING_ID,
            uploadedBy = uploadedBy,
            fileName = fileName,
            fileData = ByteArray(32),
            fileType = type,
            mimeType = when (type) {
                AttachmentType.AUDIO -> "audio/mp4"
                AttachmentType.VIDEO -> "video/mp4"
                AttachmentType.IMAGE -> "image/jpeg"
                AttachmentType.PDF -> "application/pdf"
                AttachmentType.OTHER -> "application/octet-stream"
            },
            durationSeconds = durationSeconds
        )
        assertTrue(result is Result.Success<Attachment>)
    }

    private suspend fun createLoadedViewModel(authUserId: String = CLIENT_ID): TrainingDetailViewModel {
        val viewModel = createViewModel(authUserId)
        awaitState(viewModel) { it.training != null && !it.isLoading }
        return viewModel
    }

    private suspend fun awaitState(
        viewModel: TrainingDetailViewModel,
        predicate: (TrainingDetailState) -> Boolean
    ): TrainingDetailState {
        val deadline = TimeSource.Monotonic.markNow() + 5.seconds
        while (TimeSource.Monotonic.markNow() < deadline) {
            val state = viewModel.state.value
            if (predicate(state)) return state
            withContext(Dispatchers.Default) { delay(2) }
        }
        throw AssertionError("Timeout esperando el estado del ViewModel: ${viewModel.state.value}")
    }

    private fun createViewModel(authUserId: String): TrainingDetailViewModel {
        val userRepository = FakeUserRepository()
        val testResultRepository = FakeTestResultRepository()
        val getTrainingDetailUseCase = GetTrainingDetailUseCase(trainingRepository)

        return TrainingDetailViewModel(
            getTrainingDetailUseCase = getTrainingDetailUseCase,
            completeTrainingUseCase = CompleteTrainingUseCase(
                trainingRepository = trainingRepository,
                testResultRepository = testResultRepository
            ),
            deleteTrainingUseCase = DeleteTrainingUseCase(trainingRepository),
            getCurrentUserUseCase = GetCurrentUserUseCase(
                authRepository = FakeAttachmentsAuthRepository(authUserId),
                userRepository = userRepository
            ),
            startTrainingSessionUseCase = StartTrainingSessionUseCase(trainingRepository),
            setExerciseCompletedUseCase = SetExerciseCompletedUseCase(trainingRepository),
            updateTrainingFeedbackUseCase = UpdateTrainingFeedbackUseCase(trainingRepository),
            duplicateTrainingUseCase = DuplicateTrainingUseCase(
                getTrainingDetailUseCase = getTrainingDetailUseCase,
                getUserByIdUseCase = GetUserByIdUseCase(userRepository),
                createTrainingUseCase = CreateTrainingUseCase(trainingRepository)
            ),
            addCommentUseCase = AddCommentUseCase(trainingRepository),
            addSessionMediaUseCase = AddSessionMediaUseCase(trainingRepository),
            deleteSessionMediaUseCase = DeleteSessionMediaUseCase(trainingRepository),
            trainingRepository = trainingRepository,
            userRepository = userRepository,
            oppositionRepository = FakeOppositionRepository(),
            testResultRepository = testResultRepository,
            trainingId = TRAINING_ID,
            isEditMode = false
        )
    }
}

private class FakeAttachmentsAuthRepository(private val currentUserId: String?) : AuthRepository {

    override suspend fun login(email: String, password: String): Result<User> =
        Result.error(UnsupportedOperationException("No usado en el test"), "No implementado")

    override suspend fun register(
        email: String,
        password: String,
        name: String,
        role: UserRole,
        acceptedLegal: Boolean,
        invitationCode: String?
    ): Result<User?> =
        Result.error(UnsupportedOperationException("No usado en el test"), "No implementado")

    override suspend fun logout(): Result<Unit> = Result.success(Unit)

    override suspend fun getCurrentUser(): Result<User?> = Result.success(null)

    override suspend fun getCurrentUserId(): String? = currentUserId

    override suspend fun isAuthenticated(): Boolean = currentUserId != null

    override suspend fun hasAcceptedLegalConsent(): Boolean = true

    override suspend fun acceptLegalConsent(): Result<Unit> = Result.success(Unit)

    override suspend fun resetPassword(email: String): Result<Unit> = Result.success(Unit)

    override suspend fun updatePassword(oldPassword: String, newPassword: String): Result<Unit> =
        Result.success(Unit)

    override suspend fun signInWithGoogle(): Result<User> =
        Result.error(UnsupportedOperationException("No usado en el test"), "No implementado")
}
