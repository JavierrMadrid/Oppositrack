package com.oppositrack.presentation.training.detail

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Pure helpers for the training detail screen. Kept out of the composables so
 * they can be unit tested without Compose.
 */

/**
 * Formats a session/rest duration as M:SS or H:MM:SS.
 *
 * Examples: 0 -> 0:00, 65 -> 1:05, 3723 -> 1:02:03.
 */
fun formatSessionElapsed(seconds: Long): String {
    val safeSeconds = seconds.coerceAtLeast(0L)
    val hours = safeSeconds / 3600
    val minutes = (safeSeconds % 3600) / 60
    val secs = safeSeconds % 60
    val paddedSeconds = secs.toString().padStart(2, '0')

    return if (hours > 0) {
        val paddedMinutes = minutes.toString().padStart(2, '0')
        "$hours:$paddedMinutes:$paddedSeconds"
    } else {
        "$minutes:$paddedSeconds"
    }
}

/**
 * Fraction (0f..1f) of completed exercises, safe with an empty list and with
 * values coming from a stale state.
 */
fun sessionProgress(completed: Int, total: Int): Float {
    if (total <= 0) return 0f
    val safeCompleted = completed.coerceIn(0, total)
    return safeCompleted.toFloat() / total.toFloat()
}

/**
 * Human label for an RPE value ("Suave / Moderado / Duro").
 * Returns null when no effort was registered.
 */
fun rpeLabel(rpe: Int?): String? = when (rpe) {
    null -> null
    in 1..3 -> "Suave"
    in 4..6 -> "Moderado"
    in 7..10 -> "Duro"
    else -> null
}

/**
 * Combines the chosen calendar date with the hour/minute/second of the
 * original training, both interpreted in the device zone. This keeps the
 * duplicated training at the same time of day the user is used to.
 */
fun combineDateWithSourceTime(
    date: LocalDate,
    sourceDate: Instant,
    zone: TimeZone = TimeZone.currentSystemDefault()
): Instant {
    val sourceLocal = sourceDate.toLocalDateTime(zone)
    return date
        .atTime(sourceLocal.hour, sourceLocal.minute, sourceLocal.second)
        .toInstant(zone)
}

/**
 * Default date proposed when duplicating: today, or the day after the
 * original training when that training is still in the future.
 */
fun defaultDuplicateDate(
    sourceDate: Instant?,
    now: Instant = Clock.System.now(),
    zone: TimeZone = TimeZone.currentSystemDefault()
): LocalDate {
    val today = now.toLocalDateTime(zone).date
    val source = sourceDate ?: return today
    val sourceDay = source.toLocalDateTime(zone).date
    return if (sourceDay > today) sourceDay.plus(1, DateTimeUnit.DAY) else today
}
