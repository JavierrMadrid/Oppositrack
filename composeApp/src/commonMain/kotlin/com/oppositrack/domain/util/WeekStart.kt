package com.oppositrack.domain.util

import kotlin.time.Clock
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.toLocalDateTime

/**
 * Zona horaria de referencia del producto (P-05). La semana se calcula sobre
 * la fecha local del usuario en España, no sobre UTC.
 */
val APP_TIME_ZONE: TimeZone = TimeZone.of("Europe/Madrid")

/**
 * Devuelve el lunes de la semana ISO que contiene [date].
 *
 * Lunes devuelve el mismo día; domingo, el lunes anterior. isoDayNumber usa
 * lunes = 1 y domingo = 7. Es una función pura: no depende del reloj ni de la
 * zona horaria. Reutilizable por dominio, datos y presentación.
 */
fun weekStartOf(date: LocalDate): LocalDate {
    val daysSinceMonday = date.dayOfWeek.isoDayNumber - DayOfWeek.MONDAY.isoDayNumber
    return LocalDate.fromEpochDays(date.toEpochDays() - daysSinceMonday)
}

/**
 * Lunes de la semana actual en [zone] (Europe/Madrid por defecto).
 *
 * La UI no necesita calcular zonas horarias: puede llamar a los casos de uso
 * sin [weekStart] y este se resuelve aquí. [clock] es inyectable para tests.
 */
fun currentWeekStart(
    clock: Clock = Clock.System,
    zone: TimeZone = APP_TIME_ZONE
): LocalDate = weekStartOf(clock.now().toLocalDateTime(zone).date)

/**
 * Lunes de la proxima semana en [zone] (Europe/Madrid por defecto).
 *
 * Si hoy es lunes devuelve el lunes siguiente, no el de hoy: es la fecha por
 * defecto para convertir una prioridad del informe en un entrenamiento (P-15).
 */
fun nextMonday(
    clock: Clock = Clock.System,
    zone: TimeZone = APP_TIME_ZONE
): LocalDate {
    val monday = weekStartOf(clock.now().toLocalDateTime(zone).date)
    return LocalDate.fromEpochDays(monday.toEpochDays() + 7)
}
