package com.oppositrack.presentation.calls

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeCallChecklistRepository
import com.oppositrack.data.repository.fake.FakeCallScoringRepository
import com.oppositrack.data.repository.fake.FakeNotificationRepository
import com.oppositrack.data.repository.fake.FakeOppositionCallRepository
import com.oppositrack.data.repository.fake.FakeOppositionRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.CallScore
import com.oppositrack.domain.model.ScoreGender
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.call.CreateChecklistReminderUseCase
import com.oppositrack.domain.usecase.call.GetCallChecklistUseCase
import com.oppositrack.domain.usecase.call.GetCallScoringUseCase
import com.oppositrack.domain.usecase.call.SaveCallChecklistUseCase
import com.oppositrack.domain.usecase.call.SaveCallScoringUseCase
import com.oppositrack.domain.usecase.call.ToggleChecklistItemUseCase
import com.oppositrack.domain.usecase.opposition.GetPhysicalTestsForOppositionUseCase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate

/**
 * P-13 · detalle de convocatoria y editor de baremo.
 *
 * Cubre la carga del detalle y del baremo, el rol cliente en solo lectura, el
 * alta/edición/borrado de bandas y el guardado con éxito, duplicado y error
 * del caso de uso. Usa fakes in-memory, sin red ni Supabase.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OppositionCallDetailViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private lateinit var userRepository: FakeUserRepository
    private lateinit var oppositionRepository: FakeOppositionRepository
    private lateinit var callRepository: FakeOppositionCallRepository
    private lateinit var scoringRepository: FakeCallScoringRepository
    private lateinit var checklistRepository: FakeCallChecklistRepository
    private lateinit var notificationRepository: FakeNotificationRepository

    private var scoreSeed = 0

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)
        userRepository = FakeUserRepository()
        oppositionRepository = FakeOppositionRepository()
        callRepository = FakeOppositionCallRepository()
        scoringRepository = FakeCallScoringRepository()
        checklistRepository = FakeCallChecklistRepository()
        notificationRepository = FakeNotificationRepository()
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        userRepository.clear()
        oppositionRepository.clear()
        callRepository.clear()
        scoringRepository.clear()
        checklistRepository.clear()
        notificationRepository.clear()
    }

    // =========================================================================
    // CARGA
    // =========================================================================

    @Test
    fun `loads the call, its tests and the scoring for the creator`() = runTest(dispatcher) {
        val callId = seedCall()
        val testId = firstTestId()
        scoringRepository.seed(
            score(callId = callId, testId = testId, cut = 45.0, coefficient = 0.5)
        )

        val viewModel = createViewModel()
        val state = awaitLoaded(viewModel)

        assertEquals("Convocatoria 2027", state.call?.title)
        assertTrue(state.isTrainer)
        assertTrue(state.isOwner)
        assertTrue(state.canConfigureScoring)
        assertEquals(3, state.tests.size)
        assertEquals(1, state.scores.size)
        assertEquals(1, state.groupedScores.size)
        assertEquals(testId, state.groupedScores.single().testId)
        assertNull(state.error)
        assertNull(state.scoringError)
    }

    @Test
    fun `a client sees the detail and scoring but cannot open the editor`() = runTest(dispatcher) {
        val callId = seedCall()
        scoringRepository.seed(score(callId = callId, testId = firstTestId()))

        val viewModel = createViewModel(userId = "fake-client-1")
        val state = awaitLoaded(viewModel)

        assertFalse(state.isTrainer)
        assertFalse(state.isOwner)
        assertFalse(state.canConfigureScoring)
        assertEquals(1, state.scores.size)

        viewModel.onEvent(OppositionCallDetailEvent.OpenScoringEditor)

        assertFalse(viewModel.state.value.editingScoring)
    }

    @Test
    fun `a missing call is reported as not found`() = runTest(dispatcher) {
        val viewModel = createViewModel(callId = "missing-call")
        val state = awaitState(viewModel) { !it.isLoading }

        assertTrue(state.notFound)
        assertNull(state.call)
    }

    @Test
    fun `a scoring read error keeps the call visible and can be retried`() = runTest(dispatcher) {
        val callId = seedCall()
        scoringRepository.seed(score(callId = callId, testId = firstTestId()))
        scoringRepository.failGet = IllegalStateException("sin conexión")

        val viewModel = createViewModel()
        val failed = awaitState(viewModel) { !it.isLoading && it.hasLoadedScoring }

        assertNotNull(failed.call)
        assertNotNull(failed.scoringError)
        assertFalse(failed.canConfigureScoring)

        scoringRepository.failGet = null
        viewModel.onEvent(OppositionCallDetailEvent.RetryScoring)
        val retried = awaitState(viewModel) {
            it.hasLoadedScoring && !it.isScoringLoading && it.scoringError == null
        }

        assertEquals(1, retried.scores.size)
        assertTrue(retried.canConfigureScoring)
    }

    // =========================================================================
    // ALTA / EDICIÓN / BORRADO DE BANDAS
    // =========================================================================

    @Test
    fun `adds a band and saves the complete scoring`() = runTest(dispatcher) {
        val callId = seedCall()
        val viewModel = createViewModel()
        awaitLoaded(viewModel)

        viewModel.onEvent(OppositionCallDetailEvent.OpenScoringEditor)
        viewModel.onEvent(OppositionCallDetailEvent.AddBand)
        viewModel.onEvent(OppositionCallDetailEvent.BandGenderChanged(ScoreGender.FEMALE))
        viewModel.onEvent(OppositionCallDetailEvent.BandAgeMinChanged("18"))
        viewModel.onEvent(OppositionCallDetailEvent.BandAgeMaxChanged("29"))
        viewModel.onEvent(OppositionCallDetailEvent.BandCutValueChanged("45,5"))
        viewModel.onEvent(OppositionCallDetailEvent.BandCoefficientChanged("0,5"))
        viewModel.onEvent(OppositionCallDetailEvent.BandMaxPointsChanged("10"))
        viewModel.onEvent(OppositionCallDetailEvent.BandSourceChanged("  BOE  "))
        viewModel.onEvent(OppositionCallDetailEvent.SaveBand)

        val drafted = viewModel.state.value
        assertNull(drafted.form)
        assertEquals(1, drafted.draftScores.size)
        assertEquals(45.5, drafted.draftScores.single().cutValue)

        viewModel.onEvent(OppositionCallDetailEvent.SaveScoring)
        val saved = awaitState(viewModel) {
            !it.isSaving && !it.editingScoring && it.feedback != null
        }

        val stored = scoringRepository.getAllFor(callId)
        assertEquals(1, stored.size)
        assertEquals(ScoreGender.FEMALE, stored.single().gender)
        assertEquals(18, stored.single().ageMin)
        assertEquals(29, stored.single().ageMax)
        assertEquals(45.5, stored.single().cutValue)
        assertEquals(0.5, stored.single().coefficient)
        assertEquals(10.0, stored.single().maxPoints)
        assertEquals("BOE", stored.single().source)
        assertEquals(1, saved.scores.size)
        assertEquals("Baremo guardado", saved.feedback)
    }

    @Test
    fun `rejects a duplicate band inline without saving`() = runTest(dispatcher) {
        val callId = seedCall()
        val viewModel = createViewModel()
        awaitLoaded(viewModel)

        viewModel.onEvent(OppositionCallDetailEvent.OpenScoringEditor)
        addMinimalBand(viewModel)
        viewModel.onEvent(OppositionCallDetailEvent.AddBand)
        viewModel.onEvent(OppositionCallDetailEvent.SaveBand)

        val state = viewModel.state.value
        assertEquals(1, state.draftScores.size)
        val form = assertNotNull(state.form)
        assertNotNull(form.errors.duplicate)
        assertEquals(0, scoringRepository.getAllFor(callId).size)
    }

    @Test
    fun `validates ages and the cut inline`() = runTest(dispatcher) {
        seedCall()
        val viewModel = createViewModel()
        awaitLoaded(viewModel)

        viewModel.onEvent(OppositionCallDetailEvent.OpenScoringEditor)
        viewModel.onEvent(OppositionCallDetailEvent.AddBand)
        viewModel.onEvent(OppositionCallDetailEvent.BandAgeMinChanged("30"))
        viewModel.onEvent(OppositionCallDetailEvent.BandAgeMaxChanged("20"))
        viewModel.onEvent(OppositionCallDetailEvent.BandCutValueChanged(""))
        viewModel.onEvent(OppositionCallDetailEvent.BandCoefficientChanged(""))
        viewModel.onEvent(OppositionCallDetailEvent.SaveBand)

        val form = assertNotNull(viewModel.state.value.form)
        assertNotNull(form.errors.ageMax)
        assertNotNull(form.errors.cutValue)
        assertNotNull(form.errors.coefficient)
        assertTrue(viewModel.state.value.draftScores.isEmpty())
    }

    @Test
    fun `edits an existing band keeping its id`() = runTest(dispatcher) {
        val callId = seedCall()
        scoringRepository.seed(score(callId = callId, testId = firstTestId(), cut = 40.0))
        val viewModel = createViewModel()
        val loaded = awaitLoaded(viewModel)
        val originalId = loaded.scores.single().id

        viewModel.onEvent(OppositionCallDetailEvent.OpenScoringEditor)
        viewModel.onEvent(OppositionCallDetailEvent.EditBand(0))
        viewModel.onEvent(OppositionCallDetailEvent.BandCutValueChanged("50"))
        viewModel.onEvent(OppositionCallDetailEvent.SaveBand)

        val drafted = viewModel.state.value.draftScores.single()
        assertEquals(50.0, drafted.cutValue)
        assertEquals(originalId, drafted.id)
    }

    @Test
    fun `deletes a band from the draft before saving`() = runTest(dispatcher) {
        val callId = seedCall()
        val testId = firstTestId()
        scoringRepository.seed(score(callId = callId, testId = testId, cut = 40.0))
        scoringRepository.seed(
            score(
                callId = callId,
                testId = testId,
                gender = ScoreGender.MALE,
                cut = 42.0
            )
        )
        val viewModel = createViewModel()
        val loaded = awaitLoaded(viewModel)
        assertEquals(2, loaded.scores.size)

        viewModel.onEvent(OppositionCallDetailEvent.OpenScoringEditor)
        viewModel.onEvent(OppositionCallDetailEvent.DeleteBand(0))

        assertEquals(1, viewModel.state.value.draftScores.size)
        assertEquals(2, scoringRepository.getAllFor(callId).size)

        viewModel.onEvent(OppositionCallDetailEvent.SaveScoring)
        awaitState(viewModel) { !it.isSaving && !it.editingScoring }
        assertEquals(1, scoringRepository.getAllFor(callId).size)
    }

    @Test
    fun `a save error keeps the editor open with the draft`() = runTest(dispatcher) {
        val callId = seedCall()
        val viewModel = createViewModel()
        awaitLoaded(viewModel)

        viewModel.onEvent(OppositionCallDetailEvent.OpenScoringEditor)
        addMinimalBand(viewModel)
        scoringRepository.failReplace = IllegalStateException("fallo de red")

        viewModel.onEvent(OppositionCallDetailEvent.SaveScoring)
        val state = awaitState(viewModel) { !it.isSaving && it.saveError != null }

        assertTrue(state.editingScoring)
        assertEquals(1, state.draftScores.size)
        assertTrue(state.saveError!!.contains("Error simulado"))
        assertEquals(0, scoringRepository.getAllFor(callId).size)
    }

    // =========================================================================
    // SIN PRUEBAS
    // =========================================================================

    @Test
    fun `an opposition without tests blocks adding bands`() = runTest(dispatcher) {
        oppositionRepository.clear()
        seedCall()
        val viewModel = createViewModel()
        val loaded = awaitLoaded(viewModel)

        assertFalse(loaded.hasTests)

        viewModel.onEvent(OppositionCallDetailEvent.OpenScoringEditor)
        viewModel.onEvent(OppositionCallDetailEvent.AddBand)

        assertTrue(viewModel.state.value.editingScoring)
        assertNull(viewModel.state.value.form)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun createViewModel(
        callId: String? = null,
        userId: String = "fake-trainer-1"
    ): OppositionCallDetailViewModel {
        val resolvedCallId = callId ?: run {
            val call = callRepository.getAll().firstOrNull()
            call?.id.orEmpty()
        }
        val getCurrentUser = GetCurrentUserUseCase(
            authRepository = FakeAuthRepository(userId),
            userRepository = userRepository
        )
        return OppositionCallDetailViewModel(
            callId = resolvedCallId,
            getCurrentUserUseCase = getCurrentUser,
            oppositionCallRepository = callRepository,
            getPhysicalTestsForOppositionUseCase =
                GetPhysicalTestsForOppositionUseCase(oppositionRepository),
            getCallScoringUseCase = GetCallScoringUseCase(
                getCurrentUserUseCase = getCurrentUser,
                callScoringRepository = scoringRepository
            ),
            saveCallScoringUseCase = SaveCallScoringUseCase(
                getCurrentUserUseCase = getCurrentUser,
                oppositionCallRepository = callRepository,
                oppositionRepository = oppositionRepository,
                callScoringRepository = scoringRepository
            ),
            getCallChecklistUseCase = GetCallChecklistUseCase(
                getCurrentUserUseCase = getCurrentUser,
                callChecklistRepository = checklistRepository
            ),
            saveCallChecklistUseCase = SaveCallChecklistUseCase(
                getCurrentUserUseCase = getCurrentUser,
                oppositionCallRepository = callRepository,
                callChecklistRepository = checklistRepository
            ),
            toggleChecklistItemUseCase = ToggleChecklistItemUseCase(
                getCurrentUserUseCase = getCurrentUser,
                callChecklistRepository = checklistRepository
            ),
            createChecklistReminderUseCase = CreateChecklistReminderUseCase(
                getCurrentUserUseCase = getCurrentUser,
                oppositionCallRepository = callRepository,
                callChecklistRepository = checklistRepository,
                notificationRepository = notificationRepository
            )
        )
    }

    private suspend fun seedCall(createdBy: String = "fake-trainer-1"): String {
        val result = callRepository.createCall(
            oppositionId = oppositionRepository.oppositionId,
            title = "Convocatoria 2027",
            callDate = LocalDate(2027, 3, 12),
            registrationStart = LocalDate(2027, 1, 10),
            registrationEnd = LocalDate(2027, 2, 10),
            sourceUrl = "https://www.boe.es",
            notes = "Pruebas en el polideportivo municipal",
            createdBy = createdBy
        )
        return (result as Result.Success).data.id
    }

    private fun firstTestId(): String =
        oppositionRepository.getAllPhysicalTests().first().id

    private fun score(
        callId: String,
        testId: String,
        gender: ScoreGender = ScoreGender.ALL,
        ageMin: Int? = null,
        ageMax: Int? = null,
        cut: Double = 45.0,
        coefficient: Double = 0.5
    ): CallScore {
        val now = Clock.System.now()
        return CallScore(
            id = "seed-score-${scoreSeed++}",
            callId = callId,
            physicalTestId = testId,
            gender = gender,
            ageMin = ageMin,
            ageMax = ageMax,
            cutValue = cut,
            coefficient = coefficient,
            maxPoints = 10.0,
            source = "BOE",
            sourceDate = LocalDate(2026, 12, 1),
            createdAt = now,
            updatedAt = now
        )
    }

    private fun addMinimalBand(viewModel: OppositionCallDetailViewModel) {
        viewModel.onEvent(OppositionCallDetailEvent.AddBand)
        viewModel.onEvent(OppositionCallDetailEvent.BandCutValueChanged("40"))
        viewModel.onEvent(OppositionCallDetailEvent.BandCoefficientChanged("0,5"))
        viewModel.onEvent(OppositionCallDetailEvent.SaveBand)
    }

    private suspend fun awaitLoaded(
        viewModel: OppositionCallDetailViewModel
    ): OppositionCallDetailState = awaitState(viewModel) {
        !it.isLoading && it.hasLoadedScoring && it.hasLoadedChecklist
    }

    private suspend fun awaitState(
        viewModel: OppositionCallDetailViewModel,
        predicate: (OppositionCallDetailState) -> Boolean
    ): OppositionCallDetailState {
        val deadline = TimeSource.Monotonic.markNow() + 5.seconds
        while (TimeSource.Monotonic.markNow() < deadline) {
            val state = viewModel.state.value
            if (predicate(state)) return state
            withContext(Dispatchers.Default) { delay(2) }
        }
        throw AssertionError("Timeout esperando el estado del detalle: " + viewModel.state.value)
    }
}
