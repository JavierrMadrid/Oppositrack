package com.oppositrack.presentation.calls

import com.oppositrack.core.util.Result
import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeCallChecklistRepository
import com.oppositrack.data.repository.fake.FakeCallScoringRepository
import com.oppositrack.data.repository.fake.FakeNotificationRepository
import com.oppositrack.data.repository.fake.FakeOppositionCallRepository
import com.oppositrack.data.repository.fake.FakeOppositionRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.CallChecklistItem
import com.oppositrack.domain.model.ChecklistKind
import com.oppositrack.domain.model.NotificationType
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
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
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/**
 * P-16 · checklist de inscripción en el detalle de la convocatoria.
 *
 * Cubre la carga del checklist con el progreso del cliente, el toggle, el
 * editor del entrenador creador (conservación de ids, alta, borrado y orden),
 * la validación inline, los errores de carga/guardado y el recordatorio diario
 * best-effort. Usa fakes in-memory, sin red ni Supabase.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OppositionCallDetailChecklistViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private lateinit var userRepository: FakeUserRepository
    private lateinit var oppositionRepository: FakeOppositionRepository
    private lateinit var callRepository: FakeOppositionCallRepository
    private lateinit var scoringRepository: FakeCallScoringRepository
    private lateinit var checklistRepository: FakeCallChecklistRepository
    private lateinit var notificationRepository: FakeNotificationRepository

    private val today: LocalDate =
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date

    private var itemSeed = 0

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(dispatcher)
        userRepository = FakeUserRepository()
        oppositionRepository = FakeOppositionRepository()
        callRepository = FakeOppositionCallRepository()
        scoringRepository = FakeCallScoringRepository()
        checklistRepository = FakeCallChecklistRepository()
        notificationRepository = FakeNotificationRepository()

        userRepository.addUser(
            clientUser(oppositionId = oppositionRepository.oppositionId)
        )
        userRepository.addUser(trainerUser(TRAINER_ID))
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
    // LECTURA Y TOGGLE (CLIENTE)
    // =========================================================================

    @Test
    fun `client loads the checklist with own progress`() = runTest(dispatcher) {
        val callId = seedCall()
        val dni = seedItem(callId, "DNI en vigor", sortOrder = 0)
        seedItem(callId, "Tasa de inscripción", kind = ChecklistKind.FEE, sortOrder = 1)
        seedItem(callId, "Cita médica", sortOrder = 2)
        checklistRepository.seedDone(CLIENT_ID, dni, done = true)

        val viewModel = createViewModel(userId = CLIENT_ID)
        val state = awaitLoaded(viewModel)

        assertEquals(3, state.checklist.size)
        assertEquals(1, state.checklistDoneCount)
        assertEquals(3, state.checklistTotalCount)
        assertTrue(state.canToggleChecklist)
        assertFalse(state.canConfigureChecklist)
        assertTrue(state.checklist.first().done)
        assertNull(state.checklistError)
    }

    @Test
    fun `client toggles an item and the progress is persisted`() = runTest(dispatcher) {
        val callId = seedCall()
        val item = seedItem(callId, "DNI en vigor")

        val viewModel = createViewModel(userId = CLIENT_ID)
        awaitLoaded(viewModel)

        viewModel.onEvent(OppositionCallDetailEvent.ToggleChecklistItem(item.id))
        val done = awaitState(viewModel) {
            it.checklist.any { progress -> progress.item.id == item.id && progress.done }
        }
        assertNotNull(done.checklist.first { it.item.id == item.id }.doneAt)
        assertTrue(checklistRepository.getProgress(CLIENT_ID, item.id)?.done == true)

        viewModel.onEvent(OppositionCallDetailEvent.ToggleChecklistItem(item.id))
        val undone = awaitState(viewModel) {
            it.checklist.any { progress -> progress.item.id == item.id && !progress.done }
        }
        assertNull(undone.checklist.first { it.item.id == item.id }.doneAt)
        assertFalse(checklistRepository.getProgress(CLIENT_ID, item.id)?.done == true)
    }

    @Test
    fun `a toggle error shows a message without losing the list`() = runTest(dispatcher) {
        val callId = seedCall()
        val item = seedItem(callId, "DNI en vigor")

        val viewModel = createViewModel(userId = CLIENT_ID)
        awaitLoaded(viewModel)

        checklistRepository.failSetDone = IllegalStateException("sin conexión")
        viewModel.onEvent(OppositionCallDetailEvent.ToggleChecklistItem(item.id))

        val failed = awaitState(viewModel) { it.checklistActionError != null }
        assertTrue(failed.checklistActionError!!.contains("Error simulado"))
        assertFalse(failed.checklist.single().done)
        assertTrue(failed.togglingItemIds.isEmpty())

        viewModel.onEvent(OppositionCallDetailEvent.ClearMessages)
        assertNull(viewModel.state.value.checklistActionError)
    }

    @Test
    fun `a trainer cannot toggle checklist items`() = runTest(dispatcher) {
        val callId = seedCall()
        val item = seedItem(callId, "DNI en vigor")

        val viewModel = createViewModel(userId = TRAINER_ID)
        val loaded = awaitLoaded(viewModel)

        assertFalse(loaded.canToggleChecklist)
        viewModel.onEvent(OppositionCallDetailEvent.ToggleChecklistItem(item.id))

        assertTrue(viewModel.state.value.checklist.none { it.done })
        assertNull(checklistRepository.getProgress(TRAINER_ID, item.id))
    }

    @Test
    fun `a client cannot open the checklist editor`() = runTest(dispatcher) {
        val callId = seedCall()
        seedItem(callId, "DNI en vigor")

        val viewModel = createViewModel(userId = CLIENT_ID)
        val loaded = awaitLoaded(viewModel)
        assertFalse(loaded.canConfigureChecklist)

        viewModel.onEvent(OppositionCallDetailEvent.OpenChecklistEditor)

        assertFalse(viewModel.state.value.editingChecklist)
    }

    // =========================================================================
    // EDITOR DEL ENTRENADOR
    // =========================================================================

    @Test
    fun `saving keeps the ids of existing items and generates ids for new ones`() =
        runTest(dispatcher) {
            val callId = seedCall()
            val first = seedItem(callId, "DNI en vigor", sortOrder = 0)
            val second = seedItem(callId, "Tasa de inscripción", sortOrder = 1)
            checklistRepository.seedDone(CLIENT_ID, first, done = true)

            val viewModel = createViewModel(userId = TRAINER_ID)
            awaitLoaded(viewModel)

            viewModel.onEvent(OppositionCallDetailEvent.OpenChecklistEditor)
            assertTrue(viewModel.state.value.editingChecklist)

            // Editar el primero conservando su id real.
            viewModel.onEvent(OppositionCallDetailEvent.EditChecklistItem(0))
            assertEquals(first.id, viewModel.state.value.checklistForm?.itemId)
            viewModel.onEvent(
                OppositionCallDetailEvent.ChecklistTitleChanged("DNI en vigor (copia)")
            )
            viewModel.onEvent(OppositionCallDetailEvent.SaveChecklistItem)

            // Añadir uno nuevo: el id del formulario va vacío.
            viewModel.onEvent(OppositionCallDetailEvent.AddChecklistItem)
            assertEquals("", viewModel.state.value.checklistForm?.itemId)
            viewModel.onEvent(
                OppositionCallDetailEvent.ChecklistTitleChanged("Certificado médico")
            )
            viewModel.onEvent(OppositionCallDetailEvent.ChecklistKindChanged(ChecklistKind.OTHER))
            viewModel.onEvent(
                OppositionCallDetailEvent.ChecklistDueDateChanged(
                    today.plus(2, DateTimeUnit.DAY)
                )
            )
            viewModel.onEvent(OppositionCallDetailEvent.SaveChecklistItem)

            assertEquals(3, viewModel.state.value.checklistDraft.size)

            viewModel.onEvent(OppositionCallDetailEvent.SaveChecklist)
            val saved = awaitState(viewModel) { it.feedback != null }

            val stored = checklistRepository.getAllFor(callId)
            assertEquals(3, stored.size)
            assertEquals(
                setOf(first.id, second.id),
                stored.map { it.id }.filter { it != stored.last().id }.toSet()
            )
            assertTrue(stored.any { it.id == first.id && it.title == "DNI en vigor (copia)" })
            assertTrue(stored.any { it.id == second.id && it.title == "Tasa de inscripción" })
            assertTrue(stored.last().id.isNotEmpty())
            assertTrue(stored.last().id !in setOf(first.id, second.id))

            // El progreso del cliente sobre el item editado sigue ahí.
            assertTrue(checklistRepository.getProgress(CLIENT_ID, first.id)?.done == true)
            assertTrue(saved.checklist.any { it.item.id == first.id })
            assertFalse(saved.editingChecklist)
            assertEquals("Checklist guardado", saved.feedback)
        }

    @Test
    fun `deleting an item removes it and its progress on save`() = runTest(dispatcher) {
        val callId = seedCall()
        val kept = seedItem(callId, "DNI en vigor", sortOrder = 0)
        val removed = seedItem(callId, "Tasa de inscripción", sortOrder = 1)
        checklistRepository.seedDone(CLIENT_ID, removed, done = true)

        val viewModel = createViewModel(userId = TRAINER_ID)
        awaitLoaded(viewModel)

        viewModel.onEvent(OppositionCallDetailEvent.OpenChecklistEditor)
        viewModel.onEvent(OppositionCallDetailEvent.DeleteChecklistItem(1))
        assertEquals(1, viewModel.state.value.checklistDraft.size)

        viewModel.onEvent(OppositionCallDetailEvent.SaveChecklist)
        awaitState(viewModel) { it.feedback != null }

        val stored = checklistRepository.getAllFor(callId)
        assertEquals(listOf(kept.id), stored.map { it.id })
        assertNull(checklistRepository.getProgress(CLIENT_ID, removed.id))
        assertNull(checklistRepository.getProgress(CLIENT_ID, kept.id))
    }

    @Test
    fun `reordering the draft changes the saved sort order`() = runTest(dispatcher) {
        val callId = seedCall()
        val first = seedItem(callId, "DNI en vigor", sortOrder = 0)
        val second = seedItem(callId, "Tasa de inscripción", sortOrder = 1)

        val viewModel = createViewModel(userId = TRAINER_ID)
        awaitLoaded(viewModel)

        viewModel.onEvent(OppositionCallDetailEvent.OpenChecklistEditor)
        viewModel.onEvent(OppositionCallDetailEvent.MoveChecklistItem(index = 1, delta = -1))

        assertEquals(
            listOf(second.id, first.id),
            viewModel.state.value.checklistDraft.map { it.id }
        )

        viewModel.onEvent(OppositionCallDetailEvent.SaveChecklist)
        awaitState(viewModel) { it.feedback != null }

        val stored = checklistRepository.getAllFor(callId)
        assertEquals(listOf(second.id, first.id), stored.map { it.id })
        assertEquals(listOf(0, 1), stored.map { it.sortOrder })
    }

    @Test
    fun `the item form validates the title inline`() = runTest(dispatcher) {
        seedCall()
        val viewModel = createViewModel(userId = TRAINER_ID)
        awaitLoaded(viewModel)

        viewModel.onEvent(OppositionCallDetailEvent.OpenChecklistEditor)
        viewModel.onEvent(OppositionCallDetailEvent.AddChecklistItem)
        viewModel.onEvent(OppositionCallDetailEvent.SaveChecklistItem)

        val form = assertNotNull(viewModel.state.value.checklistForm)
        assertNotNull(form.errors.title)
        assertTrue(viewModel.state.value.checklistDraft.isEmpty())
    }

    @Test
    fun `the item form rejects a due date after the call date`() = runTest(dispatcher) {
        seedCall()
        val viewModel = createViewModel(userId = TRAINER_ID)
        awaitLoaded(viewModel)

        viewModel.onEvent(OppositionCallDetailEvent.OpenChecklistEditor)
        viewModel.onEvent(OppositionCallDetailEvent.AddChecklistItem)
        viewModel.onEvent(OppositionCallDetailEvent.ChecklistTitleChanged("Certificado"))
        viewModel.onEvent(
            OppositionCallDetailEvent.ChecklistDueDateChanged(LocalDate(2027, 6, 1))
        )
        viewModel.onEvent(OppositionCallDetailEvent.SaveChecklistItem)

        val form = assertNotNull(viewModel.state.value.checklistForm)
        assertNotNull(form.errors.dueDate)
        assertTrue(viewModel.state.value.checklistDraft.isEmpty())
    }

    @Test
    fun `a save error keeps the editor open with the draft`() = runTest(dispatcher) {
        val callId = seedCall()
        val viewModel = createViewModel(userId = TRAINER_ID)
        awaitLoaded(viewModel)

        viewModel.onEvent(OppositionCallDetailEvent.OpenChecklistEditor)
        viewModel.onEvent(OppositionCallDetailEvent.AddChecklistItem)
        viewModel.onEvent(OppositionCallDetailEvent.ChecklistTitleChanged("DNI en vigor"))
        viewModel.onEvent(OppositionCallDetailEvent.SaveChecklistItem)

        checklistRepository.failReplace = IllegalStateException("fallo de red")
        viewModel.onEvent(OppositionCallDetailEvent.SaveChecklist)

        val failed = awaitState(viewModel) { !it.isSavingChecklist && it.checklistSaveError != null }

        assertTrue(failed.editingChecklist)
        assertEquals(1, failed.checklistDraft.size)
        assertTrue(failed.checklistSaveError!!.contains("Error simulado"))
        assertTrue(checklistRepository.getAllFor(callId).isEmpty())
    }

    @Test
    fun `a checklist read error keeps the call visible and can be retried`() =
        runTest(dispatcher) {
            val callId = seedCall()
            seedItem(callId, "DNI en vigor")
            checklistRepository.failGet = IllegalStateException("sin conexión")

            val viewModel = createViewModel(userId = TRAINER_ID)
            val failed = awaitState(viewModel) { it.hasLoadedChecklist && !it.isLoading }

            assertNotNull(failed.call)
            assertNotNull(failed.checklistError)
            assertFalse(failed.canConfigureChecklist)

            checklistRepository.failGet = null
            viewModel.onEvent(OppositionCallDetailEvent.RetryChecklist)
            val retried = awaitState(viewModel) {
                it.hasLoadedChecklist && !it.isChecklistLoading && it.checklistError == null
            }

            assertEquals(1, retried.checklist.size)
            assertTrue(retried.canConfigureChecklist)
        }

    // =========================================================================
    // RECORDATORIO DIARIO
    // =========================================================================

    @Test
    fun `opening the detail triggers the reminder only once`() = runTest(dispatcher) {
        val callId = seedCall()
        seedItem(
            callId,
            "DNI en vigor",
            dueDate = today.plus(2, DateTimeUnit.DAY)
        )

        val viewModel = createViewModel(userId = CLIENT_ID)
        awaitLoaded(viewModel)

        // Equivale al LaunchedEffect de la pantalla al abrirse.
        viewModel.onEvent(OppositionCallDetailEvent.RequestChecklistReminder)
        awaitNotificationCount(1)

        val notifications = notificationRepository.getAll()
        assertEquals(NotificationType.CHECKLIST_REMINDER, notifications.single().type)
        assertEquals(callId, notifications.single().relatedEntityId)

        // Un segundo evento (recomposición, recarga...) no vuelve a recordar.
        viewModel.onEvent(OppositionCallDetailEvent.RequestChecklistReminder)
        withContext(Dispatchers.Default) { delay(20) }
        assertEquals(1, notificationRepository.getAll().size)
        assertTrue(viewModel.state.value.reminderRequested)
    }

    @Test
    fun `the reminder does nothing without opposition and keeps the screen usable`() =
        runTest(dispatcher) {
            val callId = seedCall()
            seedItem(callId, "DNI en vigor", dueDate = today.plus(1, DateTimeUnit.DAY))
            userRepository.addUser(clientUser(oppositionId = null))

            val viewModel = createViewModel(userId = CLIENT_ID)
            val loaded = awaitLoaded(viewModel)

            viewModel.onEvent(OppositionCallDetailEvent.RequestChecklistReminder)
            withContext(Dispatchers.Default) { delay(20) }

            assertTrue(notificationRepository.getAll().isEmpty())
            assertNotNull(loaded.call)
            assertNull(loaded.error)
            assertEquals(1, viewModel.state.value.checklist.size)
        }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun createViewModel(
        userId: String = CLIENT_ID,
        callId: String? = null
    ): OppositionCallDetailViewModel {
        val resolvedCallId = callId ?: callRepository.getAll().firstOrNull()?.id.orEmpty()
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

    private suspend fun seedCall(createdBy: String = TRAINER_ID): String {
        val result = callRepository.createCall(
            oppositionId = oppositionRepository.oppositionId,
            title = "Convocatoria 2027",
            callDate = LocalDate(2027, 3, 12),
            registrationStart = LocalDate(2027, 1, 10),
            registrationEnd = LocalDate(2027, 2, 10),
            sourceUrl = null,
            notes = null,
            createdBy = createdBy
        )
        return (result as Result.Success).data.id
    }

    private fun seedItem(
        callId: String,
        title: String,
        kind: ChecklistKind = ChecklistKind.DOCUMENT,
        dueDate: LocalDate? = null,
        isRequired: Boolean = true,
        sortOrder: Int = 0
    ): CallChecklistItem {
        val item = CallChecklistItem(
            id = "checklist-" + (++itemSeed),
            callId = callId,
            title = title,
            description = null,
            kind = kind,
            dueDate = dueDate,
            isRequired = isRequired,
            sortOrder = sortOrder
        )
        checklistRepository.seedItem(item)
        return item
    }

    private fun clientUser(oppositionId: String?): User = User(
        id = CLIENT_ID,
        email = "client@test.com",
        name = "Client",
        role = UserRole.CLIENT,
        subscriptionType = SubscriptionType.FREE,
        oppositionId = oppositionId,
        createdAt = NOW,
        updatedAt = NOW
    )

    private fun trainerUser(id: String): User = User(
        id = id,
        email = id + "@test.com",
        name = "Trainer",
        role = UserRole.TRAINER,
        subscriptionType = SubscriptionType.TRAINER_PRO,
        createdAt = NOW,
        updatedAt = NOW
    )

    private suspend fun awaitLoaded(
        viewModel: OppositionCallDetailViewModel
    ): OppositionCallDetailState = awaitState(viewModel) {
        !it.isLoading && it.hasLoadedScoring && it.hasLoadedChecklist
    }

    private suspend fun awaitNotificationCount(count: Int) {
        val deadline = TimeSource.Monotonic.markNow() + 5.seconds
        while (TimeSource.Monotonic.markNow() < deadline) {
            if (notificationRepository.getAll().size >= count) return
            withContext(Dispatchers.Default) { delay(2) }
        }
        throw AssertionError(
            "Timeout esperando $count notificaciones; hay " +
                notificationRepository.getAll().size
        )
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

    private companion object {
        const val CLIENT_ID = "fake-client-1"
        const val TRAINER_ID = "fake-trainer-1"
        val NOW: Instant = Instant.parse("2026-12-04T10:00:00Z")
    }
}
