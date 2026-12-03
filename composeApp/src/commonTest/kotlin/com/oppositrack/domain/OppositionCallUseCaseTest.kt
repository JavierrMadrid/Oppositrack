package com.oppositrack.domain

import com.oppositrack.data.repository.fake.FakeOppositionCallRepository
import com.oppositrack.domain.usecase.call.CreateOppositionCallUseCase
import com.oppositrack.domain.usecase.call.DeleteOppositionCallUseCase
import com.oppositrack.domain.usecase.call.GetUpcomingOppositionCallsUseCase
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests de validación de los casos de uso del calendario de convocatorias
 * (F-05). Usan el fake in-memory: sin red ni Supabase.
 */
class OppositionCallUseCaseTest {

    private lateinit var repository: FakeOppositionCallRepository

    @BeforeTest
    fun setup() {
        repository = FakeOppositionCallRepository()
    }

    @AfterTest
    fun teardown() {
        repository.clear()
    }

    private fun createUseCase() = CreateOppositionCallUseCase(repository)

    private fun validParams(
        title: String = "Convocatoria 2027",
        callDate: LocalDate = LocalDate(2027, 3, 15),
        registrationStart: LocalDate? = LocalDate(2027, 1, 10),
        registrationEnd: LocalDate? = LocalDate(2027, 1, 31),
        sourceUrl: String? = "https://www.boe.es/convocatoria",
        notes: String? = "Requiere título",
        oppositionId: String = "opp-1",
        createdBy: String = "trainer-1"
    ) = CreateOppositionCallUseCase.Params(
        oppositionId = oppositionId,
        title = title,
        callDate = callDate,
        registrationStart = registrationStart,
        registrationEnd = registrationEnd,
        sourceUrl = sourceUrl,
        notes = notes,
        createdBy = createdBy
    )

    // =========================================================================
    // CREATE
    // =========================================================================

    @Test
    fun `CreateOppositionCallUseCase creates a valid call`() = runBlocking {
        val result = createUseCase()(validParams())

        assertTrue(result.isSuccess)
        val call = result.getOrNull()!!
        assertEquals("opp-1", call.oppositionId)
        assertEquals("Convocatoria 2027", call.title)
        assertEquals(LocalDate(2027, 3, 15), call.callDate)
        assertEquals(LocalDate(2027, 1, 10), call.registrationStart)
        assertEquals(LocalDate(2027, 1, 31), call.registrationEnd)
        assertEquals("trainer-1", call.createdBy)
        assertEquals(1, repository.getAll().size)
    }

    @Test
    fun `CreateOppositionCallUseCase trims the title and notes`() = runBlocking {
        val result = createUseCase()(
            validParams(title = "  Convocatoria 2027  ", notes = "  Notas  ")
        )

        assertTrue(result.isSuccess)
        assertEquals("Convocatoria 2027", result.getOrNull()!!.title)
        assertEquals("Notas", result.getOrNull()!!.notes)
    }

    @Test
    fun `CreateOppositionCallUseCase rejects a blank oppositionId`() = runBlocking {
        val result = createUseCase()(validParams(oppositionId = "   "))

        assertTrue(result.isError)
        assertTrue(repository.getAll().isEmpty())
    }

    @Test
    fun `CreateOppositionCallUseCase rejects a blank createdBy`() = runBlocking {
        val result = createUseCase()(validParams(createdBy = "   "))

        assertTrue(result.isError)
        assertTrue(repository.getAll().isEmpty())
    }

    @Test
    fun `CreateOppositionCallUseCase rejects a blank title`() = runBlocking {
        val result = createUseCase()(validParams(title = "   "))

        assertTrue(result.isError)
        assertTrue(repository.getAll().isEmpty())
    }

    @Test
    fun `CreateOppositionCallUseCase rejects a title longer than 120 characters`() = runBlocking {
        val result = createUseCase()(validParams(title = "a".repeat(121)))

        assertTrue(result.isError)
        assertTrue(repository.getAll().isEmpty())
    }

    @Test
    fun `CreateOppositionCallUseCase accepts a title of exactly 120 characters`() = runBlocking {
        val result = createUseCase()(validParams(title = "a".repeat(120)))

        assertTrue(result.isSuccess)
        assertEquals(120, result.getOrNull()!!.title.length)
    }

    @Test
    fun `CreateOppositionCallUseCase rejects registrationEnd before registrationStart`() = runBlocking {
        val result = createUseCase()(
            validParams(
                registrationStart = LocalDate(2027, 2, 1),
                registrationEnd = LocalDate(2027, 1, 31)
            )
        )

        assertTrue(result.isError)
        assertTrue(repository.getAll().isEmpty())
    }

    @Test
    fun `CreateOppositionCallUseCase accepts equal registration dates`() = runBlocking {
        val result = createUseCase()(
            validParams(
                registrationStart = LocalDate(2027, 2, 1),
                registrationEnd = LocalDate(2027, 2, 1)
            )
        )

        assertTrue(result.isSuccess)
    }

    @Test
    fun `CreateOppositionCallUseCase allows unknown registration dates`() = runBlocking {
        val result = createUseCase()(
            validParams(registrationStart = null, registrationEnd = null)
        )

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull()!!.registrationStart)
        assertNull(result.getOrNull()!!.registrationEnd)
    }

    @Test
    fun `CreateOppositionCallUseCase rejects a non-http sourceUrl`() = runBlocking {
        val result = createUseCase()(validParams(sourceUrl = "ftp://example.com/file"))

        assertTrue(result.isError)
        assertTrue(repository.getAll().isEmpty())
    }

    @Test
    fun `CreateOppositionCallUseCase rejects a sourceUrl without scheme`() = runBlocking {
        val result = createUseCase()(validParams(sourceUrl = "www.boe.es/convocatoria"))

        assertTrue(result.isError)
        assertTrue(repository.getAll().isEmpty())
    }

    @Test
    fun `CreateOppositionCallUseCase accepts an http sourceUrl`() = runBlocking {
        val result = createUseCase()(
            validParams(sourceUrl = "http://www.boe.es/convocatoria")
        )

        assertTrue(result.isSuccess)
        assertEquals("http://www.boe.es/convocatoria", result.getOrNull()!!.sourceUrl)
    }

    @Test
    fun `CreateOppositionCallUseCase turns a blank sourceUrl into null`() = runBlocking {
        val result = createUseCase()(validParams(sourceUrl = "   "))

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull()!!.sourceUrl)
    }

    // =========================================================================
    // GET UPCOMING
    // =========================================================================

    @Test
    fun `GetUpcomingOppositionCallsUseCase filters by opposition and from`() = runBlocking {
        createUseCase()(validParams(title = "Pasada", callDate = LocalDate(2026, 1, 1)))
        createUseCase()(validParams(title = "Futura", callDate = LocalDate(2027, 3, 15)))
        createUseCase()(validParams(title = "Otra oposición", callDate = LocalDate(2027, 4, 1), oppositionId = "opp-2"))

        val result = GetUpcomingOppositionCallsUseCase(repository)(
            GetUpcomingOppositionCallsUseCase.Params(
                oppositionId = "opp-1",
                from = LocalDate(2026, 6, 1)
            )
        )

        assertTrue(result.isSuccess)
        val calls = result.getOrNull()!!
        assertEquals(1, calls.size)
        assertEquals("Futura", calls.first().title)
    }

    @Test
    fun `GetUpcomingOppositionCallsUseCase sorts by call date ascending`() = runBlocking {
        createUseCase()(validParams(title = "Segunda", callDate = LocalDate(2027, 5, 1)))
        createUseCase()(validParams(title = "Primera", callDate = LocalDate(2027, 2, 1)))
        createUseCase()(validParams(title = "Tercera", callDate = LocalDate(2027, 9, 1)))

        val calls = GetUpcomingOppositionCallsUseCase(repository)(
            GetUpcomingOppositionCallsUseCase.Params("opp-1", LocalDate(2027, 1, 1))
        ).getOrNull()!!

        assertEquals(listOf("Primera", "Segunda", "Tercera"), calls.map { it.title })
    }

    @Test
    fun `GetUpcomingOppositionCallsUseCase uses today when from is omitted`() = runBlocking {
        // Fechas fijas a ambos lados de cualquier "hoy" razonable: el test no
        // depende de la zona horaria ni del reloj de la máquina.
        createUseCase()(validParams(title = "Muy pasada", callDate = LocalDate(2000, 1, 1)))
        createUseCase()(validParams(title = "Muy futura", callDate = LocalDate(2999, 1, 1)))

        val calls = GetUpcomingOppositionCallsUseCase(repository)(
            GetUpcomingOppositionCallsUseCase.Params("opp-1")
        ).getOrNull()!!

        assertEquals(listOf("Muy futura"), calls.map { it.title })
    }

    @Test
    fun `GetUpcomingOppositionCallsUseCase rejects a blank oppositionId`() = runBlocking {
        val result = GetUpcomingOppositionCallsUseCase(repository)(
            GetUpcomingOppositionCallsUseCase.Params("")
        )

        assertTrue(result.isError)
    }

    // =========================================================================
    // DELETE
    // =========================================================================

    @Test
    fun `DeleteOppositionCallUseCase deletes an existing call`() = runBlocking {
        val created = createUseCase()(validParams()).getOrNull()!!

        val result = DeleteOppositionCallUseCase(repository)(
            DeleteOppositionCallUseCase.Params(created.id)
        )

        assertTrue(result.isSuccess)
        assertTrue(repository.getAll().isEmpty())
    }

    @Test
    fun `DeleteOppositionCallUseCase rejects a blank callId`() = runBlocking {
        val result = DeleteOppositionCallUseCase(repository)(
            DeleteOppositionCallUseCase.Params("   ")
        )

        assertTrue(result.isError)
    }
}
