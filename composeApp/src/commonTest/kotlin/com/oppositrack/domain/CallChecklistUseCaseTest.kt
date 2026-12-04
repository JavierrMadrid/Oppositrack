package com.oppositrack.domain

import com.oppositrack.data.repository.fake.FakeAuthRepository
import com.oppositrack.data.repository.fake.FakeCallChecklistRepository
import com.oppositrack.data.repository.fake.FakeNotificationRepository
import com.oppositrack.data.repository.fake.FakeOppositionCallRepository
import com.oppositrack.data.repository.fake.FakeUserRepository
import com.oppositrack.domain.model.CallChecklistItem
import com.oppositrack.domain.model.ChecklistKind
import com.oppositrack.domain.model.NotificationType
import com.oppositrack.domain.model.OppositionCall
import com.oppositrack.domain.model.SubscriptionType
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.call.CreateChecklistReminderUseCase
import com.oppositrack.domain.usecase.call.GetCallChecklistUseCase
import com.oppositrack.domain.usecase.call.SaveCallChecklistUseCase
import com.oppositrack.domain.usecase.call.ToggleChecklistItemUseCase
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
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/**
 * Tests de dominio del checklist de inscripcion (P-16) con fakes in-memory:
 * sin red ni Supabase. La autorizacion real de RLS no es testeable aqui; se
 * validan la sesion, la autoria de la convocatoria, las reglas de guardado, el
 * toggle del cliente y el recordatorio diario con dedupe.
 */
class CallChecklistUseCaseTest {

    private lateinit var callRepository: FakeOppositionCallRepository
    private lateinit var checklistRepository: FakeCallChecklistRepository
    private lateinit var notificationRepository: FakeNotificationRepository
    private lateinit var userRepository: FakeUserRepository

    private val today: LocalDate =
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date

    @BeforeTest
    fun setup() {
        callRepository = FakeOppositionCallRepository()
        checklistRepository = FakeCallChecklistRepository()
        notificationRepository = FakeNotificationRepository()
        userRepository = FakeUserRepository()
        userRepository.addUser(clientUser(OPPOSITION_ID))
        userRepository.addUser(trainerUser(TRAINER_ID))
        userRepository.addUser(trainerUser(OTHER_TRAINER_ID))
    }

    @AfterTest
    fun teardown() {
        callRepository.clear()
        checklistRepository.clear()
        notificationRepository.clear()
        userRepository.clear()
    }

    // =========================================================================
    // GUARDAR / REEMPLAZAR
    // =========================================================================

    @Test
    fun saveStoresTheChecklistInOrder() = runBlocking {
        val call = seedCall()

        val result = saveUseCase()(
            SaveCallChecklistUseCase.Params(
                callId = call.id,
                items = listOf(
                    item(
                        title = "  DNI en vigor  ",
                        description = "  Copia y original  ",
                        kind = ChecklistKind.DOCUMENT,
                        dueDate = today.plus(2, DateTimeUnit.DAY),
                        isRequired = true
                    ),
                    item(title = "Tasa de inscripcion", kind = ChecklistKind.FEE, isRequired = false)
                )
            )
        )

        assertTrue(result.isSuccess)
        val saved = result.getOrNull()!!
        assertEquals(2, saved.size)
        assertEquals("DNI en vigor", saved[0].title)
        assertEquals("Copia y original", saved[0].description)
        assertEquals(ChecklistKind.DOCUMENT, saved[0].kind)
        assertEquals(0, saved[0].sortOrder)
        assertEquals("Tasa de inscripcion", saved[1].title)
        assertEquals(1, saved[1].sortOrder)
        assertEquals(call.id, saved[0].callId)
        assertTrue(saved[0].id.isNotEmpty())
        assertEquals(2, checklistRepository.getAllFor(call.id).size)
    }

    @Test
    fun saveReplacesThePreviousChecklist() = runBlocking {
        val call = seedCall()
        checklistRepository.seedItem(
            item(id = "viejo", callId = call.id, title = "Item anterior", sortOrder = 0)
        )

        val result = saveUseCase()(
            SaveCallChecklistUseCase.Params(
                callId = call.id,
                items = listOf(item(title = "Nuevo documento", kind = ChecklistKind.DOCUMENT))
            )
        )

        assertTrue(result.isSuccess)
        assertEquals(1, checklistRepository.getAllFor(call.id).size)
        assertEquals("Nuevo documento", checklistRepository.getAllFor(call.id).first().title)
    }

    @Test
    fun saveKeepsProgressWhenEditingAnotherItem() = runBlocking {
        val call = seedCall()
        val saved = saveUseCase()(
            SaveCallChecklistUseCase.Params(
                callId = call.id,
                items = listOf(
                    item(title = "DNI", kind = ChecklistKind.DOCUMENT),
                    item(title = "Tasa", kind = ChecklistKind.FEE)
                )
            )
        ).getOrNull()!!
        checklistRepository.actingClientId = CLIENT_ID
        assertTrue(
            toggleUseCase()(ToggleChecklistItemUseCase.Params(saved[0].id, done = true)).isSuccess
        )

        val result = saveUseCase()(
            SaveCallChecklistUseCase.Params(
                callId = call.id,
                items = listOf(
                    saved[0].copy(title = "DNI actualizado"),
                    saved[1].copy(title = "Tasa actualizada")
                )
            )
        )

        assertTrue(result.isSuccess)
        val savedAgain = result.getOrNull()!!
        assertEquals(saved[0].id, savedAgain.first { it.sortOrder == 0 }.id)
        assertEquals(saved[1].id, savedAgain.first { it.sortOrder == 1 }.id)

        val progress = getUseCase()(GetCallChecklistUseCase.Params(call.id)).getOrNull()!!
        val first = progress.first { it.item.id == saved[0].id }
        assertTrue(first.done)
        assertNotNull(first.doneAt)
        assertEquals("Tasa actualizada", progress.first { it.item.id == saved[1].id }.item.title)
        Unit
    }

    @Test
    fun saveRemovesProgressOnlyForDeletedItems() = runBlocking {
        val call = seedCall()
        val saved = saveUseCase()(
            SaveCallChecklistUseCase.Params(
                callId = call.id,
                items = listOf(
                    item(title = "DNI", kind = ChecklistKind.DOCUMENT),
                    item(title = "Tasa", kind = ChecklistKind.FEE)
                )
            )
        ).getOrNull()!!
        checklistRepository.actingClientId = CLIENT_ID
        toggleUseCase()(ToggleChecklistItemUseCase.Params(saved[0].id, done = true))
        toggleUseCase()(ToggleChecklistItemUseCase.Params(saved[1].id, done = true))

        val result = saveUseCase()(
            SaveCallChecklistUseCase.Params(
                callId = call.id,
                items = listOf(saved[0].copy(title = "DNI actualizado"))
            )
        )

        assertTrue(result.isSuccess)
        val progress = getUseCase()(GetCallChecklistUseCase.Params(call.id)).getOrNull()!!
        assertEquals(1, progress.size)
        assertEquals(saved[0].id, progress.single().item.id)
        assertTrue(progress.single().done)
        assertNull(checklistRepository.getProgress(CLIENT_ID, saved[1].id))
        assertEquals(1, checklistRepository.getAllFor(call.id).size)
    }

    @Test
    fun saveAcceptsAnEmptyChecklistAndClearsTheCall() = runBlocking {
        val call = seedCall()
        checklistRepository.seedItem(item(id = "uno", callId = call.id, title = "Documento"))

        val result = saveUseCase()(
            SaveCallChecklistUseCase.Params(callId = call.id, items = emptyList())
        )

        assertTrue(result.isSuccess)
        assertTrue(result.getOrNull()!!.isEmpty())
        assertTrue(checklistRepository.getAllFor(call.id).isEmpty())
    }

    @Test
    fun saveRejectsAClientSession() = runBlocking {
        val call = seedCall()

        val result = saveUseCase(sessionUserId = CLIENT_ID)(
            SaveCallChecklistUseCase.Params(call.id, listOf(item(title = "Documento")))
        )

        assertTrue(result.isError)
        assertTrue(checklistRepository.getAllFor(call.id).isEmpty())
    }

    @Test
    fun saveRejectsAMissingSession() = runBlocking {
        val call = seedCall()

        val result = saveUseCase(sessionUserId = null)(
            SaveCallChecklistUseCase.Params(call.id, listOf(item(title = "Documento")))
        )

        assertTrue(result.isError)
        assertTrue(checklistRepository.getAllFor(call.id).isEmpty())
    }

    @Test
    fun saveRejectsATrainerWhoDidNotCreateTheCall() = runBlocking {
        val call = seedCall()

        val result = saveUseCase(sessionUserId = OTHER_TRAINER_ID)(
            SaveCallChecklistUseCase.Params(call.id, listOf(item(title = "Documento")))
        )

        assertTrue(result.isError)
        assertTrue(checklistRepository.getAllFor(call.id).isEmpty())
    }

    @Test
    fun saveRejectsAnUnknownCall() = runBlocking {
        val result = saveUseCase()(
            SaveCallChecklistUseCase.Params("missing-call", listOf(item(title = "Documento")))
        )

        assertTrue(result.isError)
    }

    @Test
    fun saveRejectsABlankCallId() = runBlocking {
        val result = saveUseCase()(
            SaveCallChecklistUseCase.Params("   ", listOf(item(title = "Documento")))
        )

        assertTrue(result.isError)
    }

    @Test
    fun saveRejectsMoreThanThirtyItems() = runBlocking {
        val call = seedCall()

        val result = saveUseCase()(
            SaveCallChecklistUseCase.Params(
                call.id,
                List(SaveCallChecklistUseCase.MAX_ITEMS + 1) { item(title = "Documento " + it) }
            )
        )

        assertTrue(result.isError)
        assertTrue(checklistRepository.getAllFor(call.id).isEmpty())
    }

    @Test
    fun saveRejectsABlankTitle() = runBlocking {
        val call = seedCall()

        val result = saveUseCase()(
            SaveCallChecklistUseCase.Params(call.id, listOf(item(title = "   ")))
        )

        assertTrue(result.isError)
        assertTrue(checklistRepository.getAllFor(call.id).isEmpty())
    }

    @Test
    fun saveRejectsATooLongTitle() = runBlocking {
        val call = seedCall()

        val result = saveUseCase()(
            SaveCallChecklistUseCase.Params(
                call.id,
                listOf(item(title = "a".repeat(SaveCallChecklistUseCase.MAX_TITLE_LENGTH + 1)))
            )
        )

        assertTrue(result.isError)
    }

    @Test
    fun saveRejectsATooLongDescription() = runBlocking {
        val call = seedCall()

        val result = saveUseCase()(
            SaveCallChecklistUseCase.Params(
                call.id,
                listOf(
                    item(
                        title = "Documento",
                        description = "a".repeat(SaveCallChecklistUseCase.MAX_DESCRIPTION_LENGTH + 1)
                    )
                )
            )
        )

        assertTrue(result.isError)
    }

    @Test
    fun saveRejectsADueDateAfterTheCallDate() = runBlocking {
        val call = seedCall()

        val result = saveUseCase()(
            SaveCallChecklistUseCase.Params(
                call.id,
                listOf(
                    item(
                        title = "Documento",
                        dueDate = call.callDate.plus(1, DateTimeUnit.DAY)
                    )
                )
            )
        )

        assertTrue(result.isError)
        assertTrue(checklistRepository.getAllFor(call.id).isEmpty())
    }

    @Test
    fun savePropagatesRepositoryErrors() = runBlocking {
        val call = seedCall()
        checklistRepository.failReplace = IllegalStateException("fallo simulado")

        val result = saveUseCase()(
            SaveCallChecklistUseCase.Params(call.id, listOf(item(title = "Documento")))
        )

        assertTrue(result.isError)
    }

    // =========================================================================
    // LEER
    // =========================================================================

    @Test
    fun getReturnsItemsWithTheClientProgress() = runBlocking {
        val call = seedCall()
        val pending = item(id = "pendiente", callId = call.id, title = "DNI", sortOrder = 0)
        val done = item(id = "hecho", callId = call.id, title = "Tasa", sortOrder = 1)
        checklistRepository.seedItem(pending)
        checklistRepository.seedItem(done)
        checklistRepository.seedDone(CLIENT_ID, done)

        val result = getUseCase(sessionUserId = CLIENT_ID)(
            GetCallChecklistUseCase.Params(call.id)
        )

        assertTrue(result.isSuccess)
        val progress = result.getOrNull()!!
        assertEquals(2, progress.size)
        assertFalse(progress.first { it.item.id == pending.id }.done)
        val completed = progress.first { it.item.id == done.id }
        assertTrue(completed.done)
        assertNotNull(completed.doneAt)
        Unit
    }

    @Test
    fun getRejectsAMissingSession() = runBlocking {
        val call = seedCall()

        assertTrue(
            getUseCase(sessionUserId = null)(GetCallChecklistUseCase.Params(call.id)).isError
        )
    }

    @Test
    fun getRejectsABlankCallId() = runBlocking {
        assertTrue(
            getUseCase()(GetCallChecklistUseCase.Params("   ")).isError
        )
    }

    // =========================================================================
    // TOGGLE
    // =========================================================================

    @Test
    fun toggleMarksAndUnmarksTheItem() = runBlocking {
        val call = seedCall()
        val document = item(id = "dni", callId = call.id, title = "DNI")
        checklistRepository.seedItem(document)
        checklistRepository.actingClientId = CLIENT_ID

        val mark = toggleUseCase(sessionUserId = CLIENT_ID)(
            ToggleChecklistItemUseCase.Params(itemId = document.id, done = true)
        )

        assertTrue(mark.isSuccess)
        val completed = checklistRepository.getProgress(CLIENT_ID, document.id)
        assertNotNull(completed)
        assertTrue(completed.done)
        assertNotNull(completed.doneAt)

        val unmark = toggleUseCase(sessionUserId = CLIENT_ID)(
            ToggleChecklistItemUseCase.Params(itemId = document.id, done = false)
        )

        assertTrue(unmark.isSuccess)
        val pending = checklistRepository.getProgress(CLIENT_ID, document.id)
        assertNotNull(pending)
        assertFalse(pending.done)
        assertNull(pending.doneAt)
    }

    @Test
    fun toggleRejectsATrainerSession() = runBlocking {
        val call = seedCall()
        val document = item(id = "dni", callId = call.id, title = "DNI")
        checklistRepository.seedItem(document)

        val result = toggleUseCase(sessionUserId = TRAINER_ID)(
            ToggleChecklistItemUseCase.Params(itemId = document.id, done = true)
        )

        assertTrue(result.isError)
        assertNull(checklistRepository.getProgress(TRAINER_ID, document.id))
    }

    @Test
    fun toggleRejectsAMissingSession() = runBlocking {
        val call = seedCall()
        val document = item(id = "dni", callId = call.id, title = "DNI")
        checklistRepository.seedItem(document)

        val result = toggleUseCase(sessionUserId = null)(
            ToggleChecklistItemUseCase.Params(itemId = document.id, done = true)
        )

        assertTrue(result.isError)
    }

    @Test
    fun toggleRejectsABlankItemId() = runBlocking {
        assertTrue(
            toggleUseCase()(ToggleChecklistItemUseCase.Params(itemId = "   ", done = true)).isError
        )
    }

    @Test
    fun togglePropagatesRepositoryErrors() = runBlocking {
        val call = seedCall()
        val document = item(id = "dni", callId = call.id, title = "DNI")
        checklistRepository.seedItem(document)
        checklistRepository.failSetDone = IllegalStateException("fallo simulado")

        val result = toggleUseCase(sessionUserId = CLIENT_ID)(
            ToggleChecklistItemUseCase.Params(itemId = document.id, done = true)
        )

        assertTrue(result.isError)
    }

    // =========================================================================
    // RECORDATORIO
    // =========================================================================

    @Test
    fun reminderCreatesANotificationForARequiredItemDueSoon() = runBlocking {
        val call = seedCall()
        checklistRepository.seedItem(
            item(
                id = "dni",
                callId = call.id,
                title = "DNI",
                dueDate = today.plus(2, DateTimeUnit.DAY),
                isRequired = true
            )
        )

        val result = reminderUseCase(sessionUserId = CLIENT_ID)()

        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrNull())
        val sent = notificationRepository.getAll().single()
        assertEquals(CLIENT_ID, sent.userId)
        assertEquals(NotificationType.CHECKLIST_REMINDER, sent.type)
        assertEquals(call.id, sent.relatedEntityId)
        assertTrue(sent.message.contains("1 item pendiente"))
    }

    @Test
    fun reminderSkipsItemsOutsideTheThreeDayWindow() = runBlocking {
        val call = seedCall()
        checklistRepository.seedItem(
            item(
                id = "tasa",
                callId = call.id,
                title = "Tasa",
                dueDate = today.plus(4, DateTimeUnit.DAY),
                isRequired = true
            )
        )

        val result = reminderUseCase(sessionUserId = CLIENT_ID)()

        assertTrue(result.isSuccess)
        assertEquals(0, result.getOrNull())
        assertTrue(notificationRepository.getAll().isEmpty())
    }

    @Test
    fun reminderCountsOverdueItems() = runBlocking {
        val call = seedCall()
        checklistRepository.seedItem(
            item(
                id = "vencido",
                callId = call.id,
                title = "Documento vencido",
                dueDate = today.plus(-1, DateTimeUnit.DAY),
                isRequired = true
            )
        )

        val result = reminderUseCase(sessionUserId = CLIENT_ID)()

        assertEquals(1, result.getOrNull())
        assertEquals(1, notificationRepository.getAll().size)
    }

    @Test
    fun reminderSkipsCompletedItems() = runBlocking {
        val call = seedCall()
        val document = item(
            id = "dni",
            callId = call.id,
            title = "DNI",
            dueDate = today.plus(1, DateTimeUnit.DAY),
            isRequired = true
        )
        checklistRepository.seedItem(document)
        checklistRepository.seedDone(CLIENT_ID, document)

        val result = reminderUseCase(sessionUserId = CLIENT_ID)()

        assertEquals(0, result.getOrNull())
        assertTrue(notificationRepository.getAll().isEmpty())
    }

    @Test
    fun reminderSkipsOptionalItems() = runBlocking {
        val call = seedCall()
        checklistRepository.seedItem(
            item(
                id = "opcional",
                callId = call.id,
                title = "Documento opcional",
                dueDate = today.plus(1, DateTimeUnit.DAY),
                isRequired = false
            )
        )

        val result = reminderUseCase(sessionUserId = CLIENT_ID)()

        assertEquals(0, result.getOrNull())
        assertTrue(notificationRepository.getAll().isEmpty())
    }

    @Test
    fun reminderWithoutPendingItemsDoesNothing() = runBlocking {
        val call = seedCall()
        checklistRepository.seedItem(
            item(id = "sin-fecha", callId = call.id, title = "Sin plazo")
        )

        val result = reminderUseCase(sessionUserId = CLIENT_ID)()

        assertEquals(0, result.getOrNull())
        assertTrue(notificationRepository.getAll().isEmpty())
    }

    @Test
    fun reminderIsDeduplicatedOncePerDay() = runBlocking {
        val call = seedCall()
        checklistRepository.seedItem(
            item(
                id = "dni",
                callId = call.id,
                title = "DNI",
                dueDate = today.plus(2, DateTimeUnit.DAY)
            )
        )

        val first = reminderUseCase(sessionUserId = CLIENT_ID)()
        val second = reminderUseCase(sessionUserId = CLIENT_ID)()

        assertEquals(1, first.getOrNull())
        assertEquals(0, second.getOrNull())
        assertEquals(1, notificationRepository.getAll().size)
    }

    @Test
    fun reminderIsNotDeduplicatedAgainstAPreviousDay() = runBlocking {
        val call = seedCall()
        checklistRepository.seedItem(
            item(
                id = "dni",
                callId = call.id,
                title = "DNI",
                dueDate = today.plus(2, DateTimeUnit.DAY)
            )
        )
        notificationRepository.seed(
            FakeNotificationRepository.SentNotification(
                userId = CLIENT_ID,
                type = NotificationType.CHECKLIST_REMINDER,
                title = "Checklist de inscripcion",
                message = "Recordatorio de ayer",
                relatedEntityId = call.id,
                createdAt = Clock.System.now() - 1.days
            )
        )

        val result = reminderUseCase(sessionUserId = CLIENT_ID)()

        assertEquals(1, result.getOrNull())
        assertEquals(2, notificationRepository.getAll().size)
    }

    @Test
    fun reminderWithoutOppositionDoesNothing() = runBlocking {
        userRepository.addUser(clientUser(oppositionId = null))

        val result = reminderUseCase(sessionUserId = CLIENT_ID)()

        assertEquals(0, result.getOrNull())
        assertTrue(notificationRepository.getAll().isEmpty())
    }

    @Test
    fun reminderRejectsATrainerSession() = runBlocking {
        val result = reminderUseCase(sessionUserId = TRAINER_ID)()

        assertTrue(result.isError)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun currentUser(userId: String?): GetCurrentUserUseCase =
        GetCurrentUserUseCase(
            authRepository = FakeAuthRepository(userId),
            userRepository = userRepository
        )

    private fun saveUseCase(
        sessionUserId: String? = TRAINER_ID
    ): SaveCallChecklistUseCase = SaveCallChecklistUseCase(
        getCurrentUserUseCase = currentUser(sessionUserId),
        oppositionCallRepository = callRepository,
        callChecklistRepository = checklistRepository
    )

    private fun getUseCase(
        sessionUserId: String? = CLIENT_ID
    ): GetCallChecklistUseCase = GetCallChecklistUseCase(
        getCurrentUserUseCase = currentUser(sessionUserId),
        callChecklistRepository = checklistRepository
    )

    private fun toggleUseCase(
        sessionUserId: String? = CLIENT_ID
    ): ToggleChecklistItemUseCase = ToggleChecklistItemUseCase(
        getCurrentUserUseCase = currentUser(sessionUserId),
        callChecklistRepository = checklistRepository
    )

    private fun reminderUseCase(
        sessionUserId: String? = CLIENT_ID
    ): CreateChecklistReminderUseCase = CreateChecklistReminderUseCase(
        getCurrentUserUseCase = currentUser(sessionUserId),
        oppositionCallRepository = callRepository,
        callChecklistRepository = checklistRepository,
        notificationRepository = notificationRepository
    )

    private suspend fun seedCall(createdBy: String = TRAINER_ID): OppositionCall {
        val result = callRepository.createCall(
            oppositionId = OPPOSITION_ID,
            title = "Convocatoria de prueba",
            callDate = today.plus(30, DateTimeUnit.DAY),
            registrationStart = null,
            registrationEnd = null,
            sourceUrl = null,
            notes = null,
            createdBy = createdBy
        )
        return result.getOrNull()!!
    }

    private fun item(
        id: String = "",
        callId: String = "",
        title: String,
        description: String? = null,
        kind: ChecklistKind = ChecklistKind.DOCUMENT,
        dueDate: LocalDate? = null,
        isRequired: Boolean = true,
        sortOrder: Int = 0
    ): CallChecklistItem = CallChecklistItem(
        id = id,
        callId = callId,
        title = title,
        description = description,
        kind = kind,
        dueDate = dueDate,
        isRequired = isRequired,
        sortOrder = sortOrder
    )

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
        name = id,
        role = UserRole.TRAINER,
        subscriptionType = SubscriptionType.TRAINER_PRO,
        createdAt = NOW,
        updatedAt = NOW
    )

    private companion object {
        const val OPPOSITION_ID = "fake-opposition-1"
        const val TRAINER_ID = "fake-trainer-1"
        const val OTHER_TRAINER_ID = "otro-entrenador"
        const val CLIENT_ID = "fake-client-1"
        val NOW: Instant = Instant.parse("2026-12-04T10:00:00Z")
    }
}
