package com.oppositrack.presentation.training.detail

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeOppositionRepository
import com.oppositrack.data.repository.fake.FakeTestResultRepository
import com.oppositrack.data.repository.fake.FakeTrainingRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.Training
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
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * P-04 · Check-in de 3 toques en el detalle del entrenamiento.
 *
 * Cubre la inicialización del diálogo desde el entrenamiento, el guardado de
 * los tres valores y que editar solo el RPE conserva el check-in previo.
 *
 * Los casos de uso cambian a [Dispatchers.Default] (ver `ParamsUseCase`), así
 * que los tests esperan al estado con [awaitState] en lugar de depender solo
 * del reloj virtual.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TrainingDetailViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var trainingRepository: FakeTrainingRepository

    private companion object {
        const val TRAINING_ID = "fake-training-1"
        const val CLIENT_ID = "fake-client-1"
    }

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)
        trainingRepository = FakeTrainingRepository()
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initializes the feedback dialog from the stored training`() = runTest(dispatcher) {
        setStoredCheckIn(sleep = 4, pain = 2, energy = 5, rpe = 7, notes = "Piernas cargadas")

        val viewModel = createLoadedViewModel()
        viewModel.onEvent(TrainingDetailEvent.OpenFeedbackDialog)

        val state = viewModel.state.value
        assertTrue(state.showFeedbackDialog)
        assertEquals(7, state.feedbackRpe)
        assertEquals("Piernas cargadas", state.feedbackNotes)
        assertEquals(4, state.feedbackSleepQuality)
        assertEquals(2, state.feedbackPainLevel)
        assertEquals(5, state.feedbackEnergyLevel)
    }

    @Test
    fun `starts with an empty check-in when the training has no values`() = runTest(dispatcher) {
        val viewModel = createLoadedViewModel()
        viewModel.onEvent(TrainingDetailEvent.OpenFeedbackDialog)

        val state = viewModel.state.value
        assertNull(state.feedbackRpe)
        assertNull(state.feedbackSleepQuality)
        assertNull(state.feedbackPainLevel)
        assertNull(state.feedbackEnergyLevel)
    }

    @Test
    fun `saves the three check-in values and refreshes the state`() = runTest(dispatcher) {
        val viewModel = createLoadedViewModel()

        viewModel.onEvent(
            TrainingDetailEvent.SaveFeedback(
                rpe = 8,
                notes = "Buen entrenamiento",
                sleepQuality = 3,
                painLevel = 1,
                energyLevel = 4
            )
        )
        val state = awaitState(viewModel) { !it.isSavingFeedback }

        val stored = storedTraining()
        assertEquals(8, stored.rpe)
        assertEquals("Buen entrenamiento", stored.sessionNotes)
        assertEquals(3, stored.sleepQuality)
        assertEquals(1, stored.painLevel)
        assertEquals(4, stored.energyLevel)

        assertFalse(state.showFeedbackDialog)
        assertEquals(3, state.feedbackSleepQuality)
        assertEquals(1, state.feedbackPainLevel)
        assertEquals(4, state.feedbackEnergyLevel)
        assertEquals(3, state.training?.sleepQuality)
        assertNull(state.feedbackError)
    }

    @Test
    fun `editing only the rpe keeps the previous check-in`() = runTest(dispatcher) {
        setStoredCheckIn(sleep = 3, pain = 1, energy = 4, rpe = 5, notes = null)

        val viewModel = createLoadedViewModel()
        viewModel.onEvent(TrainingDetailEvent.OpenFeedbackDialog)

        // El diálogo devuelve el check-in con el que se inicializó.
        val state = viewModel.state.value
        viewModel.onEvent(
            TrainingDetailEvent.SaveFeedback(
                rpe = 9,
                notes = null,
                sleepQuality = state.feedbackSleepQuality,
                painLevel = state.feedbackPainLevel,
                energyLevel = state.feedbackEnergyLevel
            )
        )
        awaitState(viewModel) { !it.isSavingFeedback }

        val stored = storedTraining()
        assertEquals(9, stored.rpe)
        assertEquals(3, stored.sleepQuality)
        assertEquals(1, stored.painLevel)
        assertEquals(4, stored.energyLevel)
    }

    @Test
    fun `clearing the check-in sends nulls and clears the stored values`() = runTest(dispatcher) {
        setStoredCheckIn(sleep = 3, pain = 1, energy = 4, rpe = 5, notes = null)

        val viewModel = createLoadedViewModel()
        viewModel.onEvent(TrainingDetailEvent.OpenFeedbackDialog)
        viewModel.onEvent(
            TrainingDetailEvent.SaveFeedback(
                rpe = 5,
                notes = null,
                sleepQuality = null,
                painLevel = null,
                energyLevel = null
            )
        )
        awaitState(viewModel) { !it.isSavingFeedback }

        val stored = storedTraining()
        assertNull(stored.sleepQuality)
        assertNull(stored.painLevel)
        assertNull(stored.energyLevel)
    }

    // =========================================================================
    // P-06 · COMENTARIOS DE LA SESIÓN
    // =========================================================================

    @Test
    fun `adds a comment to the training and appends it without reloading`() = runTest(dispatcher) {
        val viewModel = createLoadedViewModel()
        val initialComments = viewModel.state.value.comments.size

        viewModel.onEvent(TrainingDetailEvent.UpdateCommentText("  Buen ritmo, cuida el calentamiento  "))
        viewModel.onEvent(TrainingDetailEvent.SendComment)

        val state = awaitState(viewModel) { !it.isSendingComment && it.comments.size > initialComments }

        assertEquals(initialComments + 1, state.comments.size)
        val added = state.comments.last()
        assertEquals(CLIENT_ID, added.authorId)
        assertEquals("Buen ritmo, cuida el calentamiento", added.content)
        assertEquals("", state.commentText)
        assertNull(state.commentError)
        assertEquals(initialComments + 1, trainingRepository.getCommentsForTraining(TRAINING_ID).size)
    }

    @Test
    fun `keeps the text and shows an error when the comment cannot be saved`() = runTest(dispatcher) {
        trainingRepository.failAddComment = true
        val viewModel = createLoadedViewModel()
        val initialComments = viewModel.state.value.comments.size

        viewModel.onEvent(TrainingDetailEvent.UpdateCommentText("Comentario que falla"))
        viewModel.onEvent(TrainingDetailEvent.SendComment)

        val state = awaitState(viewModel) { state -> !state.isSendingComment && state.commentError != null }

        assertEquals("Comentario que falla", state.commentText)
        assertEquals(initialComments, state.comments.size)
        assertEquals(
            "No se pudo publicar el comentario",
            state.commentError
        )
    }

    @Test
    fun `does not send an empty comment`() = runTest(dispatcher) {
        val viewModel = createLoadedViewModel()
        val initialComments = viewModel.state.value.comments.size

        viewModel.onEvent(TrainingDetailEvent.UpdateCommentText("   "))
        viewModel.onEvent(TrainingDetailEvent.SendComment)

        val state = viewModel.state.value
        assertEquals("Escribe un comentario antes de enviarlo", state.commentError)
        assertFalse(state.isSendingComment)
        assertEquals(initialComments, state.comments.size)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private suspend fun setStoredCheckIn(
        sleep: Int?,
        pain: Int?,
        energy: Int?,
        rpe: Int?,
        notes: String?
    ) {
        trainingRepository.updateTrainingFeedback(
            trainingId = TRAINING_ID,
            rpe = rpe,
            sessionNotes = notes,
            sleepQuality = sleep,
            painLevel = pain,
            energyLevel = energy
        )
    }

    private suspend fun storedTraining(): Training {
        val result = trainingRepository.getTrainingById(TRAINING_ID)
        assertIs<Result.Success<Training>>(result)
        return result.data
    }

    private suspend fun createLoadedViewModel(): TrainingDetailViewModel {
        val viewModel = createViewModel()
        awaitState(viewModel) { it.training != null && !it.isLoading }
        return viewModel
    }

    /**
     * Espera a que el ViewModel llegue al estado esperado. Los casos de uso
     * corren en [Dispatchers.Default], fuera del reloj virtual del test, así
     * que se alterna una espera real corta con la lectura del [StateFlow].
     */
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

    private fun createViewModel(): TrainingDetailViewModel {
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
                authRepository = FakeAuthRepository(CLIENT_ID),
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

/**
 * Solo se usa el ID de sesión: [GetCurrentUserUseCase] resuelve el perfil con
 * [FakeUserRepository].
 */
private class FakeAuthRepository(private val currentUserId: String?) : AuthRepository {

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