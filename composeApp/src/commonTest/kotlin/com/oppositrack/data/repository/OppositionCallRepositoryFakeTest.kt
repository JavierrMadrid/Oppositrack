package com.oppositrack.data.repository

import com.oppositrack.data.repository.fake.FakeOppositionCallRepository
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tests del contrato de FakeOppositionCallRepository (F-05).
 */
class OppositionCallRepositoryFakeTest {

    private lateinit var repository: FakeOppositionCallRepository

    @BeforeTest
    fun setup() {
        repository = FakeOppositionCallRepository()
    }

    @AfterTest
    fun teardown() {
        repository.clear()
    }

    private suspend fun create(
        oppositionId: String = "opp-1",
        title: String = "Convocatoria",
        callDate: LocalDate = LocalDate(2027, 3, 15)
    ) = repository.createCall(
        oppositionId = oppositionId,
        title = title,
        callDate = callDate,
        registrationStart = null,
        registrationEnd = null,
        sourceUrl = null,
        notes = null,
        createdBy = "trainer-1"
    ).getOrNull()!!

    @Test
    fun `createCall stores the call with a generated id`() = runBlocking {
        val call = create()

        assertEquals("fake-call-1", call.id)
        assertEquals("opp-1", call.oppositionId)
        assertEquals("trainer-1", call.createdBy)
        assertEquals(1, repository.getAll().size)
    }

    @Test
    fun `getUpcomingCalls returns only calls of the requested opposition`() = runBlocking {
        create(oppositionId = "opp-1", title = "Propia")
        create(oppositionId = "opp-2", title = "Ajena")

        val calls = repository.getUpcomingCalls("opp-1", LocalDate(2027, 1, 1)).getOrNull()!!

        assertEquals(1, calls.size)
        assertEquals("Propia", calls.first().title)
    }

    @Test
    fun `getUpcomingCalls excludes calls before from and includes the boundary`() = runBlocking {
        create(title = "Pasada", callDate = LocalDate(2026, 12, 31))
        create(title = "Frontera", callDate = LocalDate(2027, 1, 1))
        create(title = "Futura", callDate = LocalDate(2027, 2, 1))

        val calls = repository.getUpcomingCalls("opp-1", LocalDate(2027, 1, 1)).getOrNull()!!

        assertEquals(listOf("Frontera", "Futura"), calls.map { it.title })
    }

    @Test
    fun `getUpcomingCalls sorts by call date ascending`() = runBlocking {
        create(title = "Tercera", callDate = LocalDate(2027, 9, 1))
        create(title = "Primera", callDate = LocalDate(2027, 2, 1))
        create(title = "Segunda", callDate = LocalDate(2027, 5, 1))

        val calls = repository.getUpcomingCalls("opp-1", LocalDate(2027, 1, 1)).getOrNull()!!

        assertEquals(listOf("Primera", "Segunda", "Tercera"), calls.map { it.title })
    }

    @Test
    fun `getUpcomingCalls returns an empty list when there are no matches`() = runBlocking {
        create(oppositionId = "opp-1")

        val calls = repository.getUpcomingCalls("opp-9", LocalDate(2027, 1, 1)).getOrNull()!!

        assertTrue(calls.isEmpty())
    }

    @Test
    fun `deleteCall removes only the requested call`() = runBlocking {
        val first = create(title = "Primera")
        create(title = "Segunda")

        val result = repository.deleteCall(first.id)

        assertTrue(result.isSuccess)
        val remaining = repository.getAll()
        assertEquals(1, remaining.size)
        assertEquals("Segunda", remaining.first().title)
    }

    @Test
    fun `deleteCall is a no-op for an unknown id`() = runBlocking {
        create()

        val result = repository.deleteCall("unknown-call")

        assertTrue(result.isSuccess)
        assertEquals(1, repository.getAll().size)
    }

    @Test
    fun `clear removes every call and resets ids`() = runBlocking {
        create()
        create()

        repository.clear()

        assertTrue(repository.getAll().isEmpty())
        assertEquals("fake-call-1", create().id)
    }
}
