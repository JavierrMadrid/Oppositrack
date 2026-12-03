package com.oppositrack.presentation.util

import com.oppositrack.domain.util.APP_TIME_ZONE
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * P-06 · fecha legible de un comentario.
 *
 * El instante llega en UTC y se pinta en la zona del producto (Europe/Madrid)
 * para que coincida con el día y la hora que ve el usuario: "3 dic 2026 · 18:30".
 */
fun formatCommentDate(
    createdAt: Instant,
    zone: TimeZone = APP_TIME_ZONE
): String {
    val local = createdAt.toLocalDateTime(zone)
    val hour = local.hour.toString().padStart(2, '0')
    val minute = local.minute.toString().padStart(2, '0')
    return "${formatExamDateShort(local.date)} · $hour:$minute"
}
