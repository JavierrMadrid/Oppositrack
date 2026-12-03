package com.oppositrack.presentation.chat

import com.oppositrack.domain.model.ChatMessage
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

/**
 * Tests puros del formato del chat (F-16): hora, separador de día y agrupación.
 * No dependen del reloj del sistema ni del idioma del dispositivo.
 */
class ChatFormattingTest {

    private val utc = TimeZone.UTC
    private val madrid = TimeZone.of("Europe/Madrid")

    private fun message(
        id: String,
        content: String,
        createdAt: Instant,
        senderId: String = "trainer-1",
        readAt: Instant? = null,
        trainerId: String = "trainer-1",
        clientId: String = "client-1"
    ) = ChatMessage(
        id = id,
        trainerId = trainerId,
        clientId = clientId,
        senderId = senderId,
        content = content,
        createdAt = createdAt,
        readAt = readAt
    )

    // =========================================================================
    // HORA
    // =========================================================================

    @Test
    fun `formatChatTime pads hours and minutes`() {
        val instant = Instant.parse("2026-03-12T09:05:00Z")

        assertEquals("09:05", formatChatTime(instant, utc))
    }

    @Test
    fun `formatChatTime uses midnight as 00`() {
        val instant = Instant.parse("2026-03-12T00:00:00Z")

        assertEquals("00:00", formatChatTime(instant, utc))
    }

    @Test
    fun `formatChatTime converts to the given zone`() {
        val instant = Instant.parse("2026-01-15T09:30:00Z")

        // Madrid en enero está en UTC+1.
        assertEquals("10:30", formatChatTime(instant, madrid))
    }

    @Test
    fun `formatChatTime respects summer time`() {
        val instant = Instant.parse("2026-07-15T09:30:00Z")

        // Madrid en julio está en UTC+2.
        assertEquals("11:30", formatChatTime(instant, madrid))
    }

    // =========================================================================
    // SEPARADOR DE DÍA
    // =========================================================================

    @Test
    fun `dayLabel returns Hoy for the same day`() {
        val now = Instant.parse("2026-03-12T18:00:00Z")
        val message = Instant.parse("2026-03-12T08:15:00Z")

        assertEquals("Hoy", dayLabel(message, now, utc))
    }

    @Test
    fun `dayLabel returns Ayer for the previous day`() {
        val now = Instant.parse("2026-03-12T18:00:00Z")
        val message = Instant.parse("2026-03-11T23:59:00Z")

        assertEquals("Ayer", dayLabel(message, now, utc))
    }

    @Test
    fun `dayLabel returns short date for older messages`() {
        val now = Instant.parse("2026-03-15T10:00:00Z")
        val message = Instant.parse("2026-03-12T08:15:00Z")

        assertEquals("12 mar", dayLabel(message, now, utc))
    }

    @Test
    fun `dayLabel adds the year when it differs from the current one`() {
        val now = Instant.parse("2026-03-15T10:00:00Z")
        val message = Instant.parse("2025-12-31T20:00:00Z")

        assertEquals("31 dic 2025", dayLabel(message, now, utc))
    }

    @Test
    fun `dayLabel compares days in the requested zone`() {
        // 23:30 UTC del día 11 es ya día 12 en Madrid (UTC+1 en marzo).
        val now = Instant.parse("2026-03-12T18:00:00Z")
        val message = Instant.parse("2026-03-11T23:30:00Z")

        assertEquals("Hoy", dayLabel(message, now, madrid))
        assertEquals("Ayer", dayLabel(message, now, utc))
    }

    @Test
    fun `dayLabel handles the new year boundary`() {
        val now = Instant.parse("2027-01-01T10:00:00Z")
        val message = Instant.parse("2026-12-31T10:00:00Z")

        assertEquals("Ayer", dayLabel(message, now, utc))
    }

    // =========================================================================
    // AGRUPACIÓN POR DÍA
    // =========================================================================

    @Test
    fun `groupChatMessagesByDay keeps chronological groups`() {
        val now = Instant.parse("2026-03-12T18:00:00Z")
        val messages = listOf(
            message("m1", "Hola", Instant.parse("2026-03-10T09:00:00Z")),
            message("m2", "¿Qué tal?", Instant.parse("2026-03-10T09:05:00Z")),
            message("m3", "Bien", Instant.parse("2026-03-11T20:00:00Z")),
            message("m4", "Hoy", Instant.parse("2026-03-12T08:00:00Z"))
        )

        val groups = groupChatMessagesByDay(messages, now, utc)

        assertEquals(3, groups.size)
        assertEquals("10 mar", groups[0].label)
        assertEquals(listOf("m1", "m2"), groups[0].messages.map { it.id })
        assertEquals("Ayer", groups[1].label)
        assertEquals(listOf("m3"), groups[1].messages.map { it.id })
        assertEquals("Hoy", groups[2].label)
        assertEquals(listOf("m4"), groups[2].messages.map { it.id })
    }

    @Test
    fun `groupChatMessagesByDay returns empty for an empty thread`() {
        val now = Instant.parse("2026-03-12T18:00:00Z")

        assertEquals(emptyList(), groupChatMessagesByDay(emptyList(), now, utc))
    }

    @Test
    fun `groupChatMessagesByDay groups by zone day, not UTC`() {
        val now = Instant.parse("2026-03-12T18:00:00Z")
        val messages = listOf(
            message("m1", "23:30", Instant.parse("2026-03-11T23:30:00Z")),
            message("m2", "00:30", Instant.parse("2026-03-12T00:30:00Z"))
        )

        // En Madrid ambos caen en el día 12.
        val groupsMadrid = groupChatMessagesByDay(messages, now, madrid)
        assertEquals(1, groupsMadrid.size)
        assertEquals(2, groupsMadrid.first().messages.size)
    }

    // =========================================================================
    // MENSAJES PROPIOS
    // =========================================================================

    @Test
    fun `isMine depends on the sender`() {
        val incoming = message(
            id = "m1",
            content = "Hola",
            createdAt = Instant.parse("2026-03-12T08:00:00Z"),
            senderId = "client-1"
        )
        val outgoing = message(
            id = "m2",
            content = "Buenas",
            createdAt = Instant.parse("2026-03-12T08:01:00Z"),
            senderId = "trainer-1"
        )

        assertEquals(false, incoming.isMine("trainer-1"))
        assertEquals(true, outgoing.isMine("trainer-1"))
    }
}
