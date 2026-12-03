package com.oppositrack.presentation.chat

import com.oppositrack.domain.model.ChatMessage
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * Utilidades de presentación del chat (F-16).
 *
 * Se mantienen como funciones puras, sin Compose ni ViewModel, para poder
 * probarlas con instantes y zonas fijas (sin depender del reloj del sistema).
 */

/**
 * Hora del mensaje en formato 24 h `HH:mm` dentro de [zone].
 */
fun formatChatTime(
    instant: Instant,
    zone: TimeZone = TimeZone.currentSystemDefault()
): String {
    val time = instant.toLocalDateTime(zone)
    val hour = time.hour.toString().padStart(2, '0')
    val minute = time.minute.toString().padStart(2, '0')
    return "$hour:$minute"
}

/**
 * Etiqueta del separador de día: "Hoy", "Ayer" o fecha corta ("12 mar").
 *
 * Cuando el año difiere del año actual se añade para no confundir hilos
 * antiguos: "31 dic 2025".
 */
fun dayLabel(
    instant: Instant,
    now: Instant,
    zone: TimeZone = TimeZone.currentSystemDefault()
): String {
    val date = instant.toLocalDateTime(zone).date
    val today = now.toLocalDateTime(zone).date

    return when (date) {
        today -> "Hoy"
        today.minus(1, DateTimeUnit.DAY) -> "Ayer"
        else -> {
            val label = "${date.day} ${monthShortName(date.month)}"
            if (date.year != today.year) "$label ${date.year}" else label
        }
    }
}

/**
 * Agrupa los mensajes por día conservando el orden cronológico ascendente del
 * hilo. Cada grupo incluye la etiqueta ya resuelta ("Hoy", "Ayer", ...).
 */
fun groupChatMessagesByDay(
    messages: List<ChatMessage>,
    now: Instant,
    zone: TimeZone = TimeZone.currentSystemDefault()
): List<ChatDayGroup> {
    val byDay = LinkedHashMap<LocalDate, MutableList<ChatMessage>>()
    messages.forEach { message ->
        val date = message.createdAt.toLocalDateTime(zone).date
        byDay.getOrPut(date) { mutableListOf() }.add(message)
    }

    return byDay.map { (date, dayMessages) ->
        ChatDayGroup(
            date = date,
            label = dayLabel(dayMessages.first().createdAt, now, zone),
            messages = dayMessages
        )
    }
}

/**
 * Mensajes de un mismo día con su etiqueta de cabecera.
 */
data class ChatDayGroup(
    val date: LocalDate,
    val label: String,
    val messages: List<ChatMessage>
)

/** Abreviatura de mes en minúsculas, como se escribe en español. */
private fun monthShortName(month: Month): String = when (month) {
    Month.JANUARY -> "ene"
    Month.FEBRUARY -> "feb"
    Month.MARCH -> "mar"
    Month.APRIL -> "abr"
    Month.MAY -> "may"
    Month.JUNE -> "jun"
    Month.JULY -> "jul"
    Month.AUGUST -> "ago"
    Month.SEPTEMBER -> "sep"
    Month.OCTOBER -> "oct"
    Month.NOVEMBER -> "nov"
    Month.DECEMBER -> "dic"
}
