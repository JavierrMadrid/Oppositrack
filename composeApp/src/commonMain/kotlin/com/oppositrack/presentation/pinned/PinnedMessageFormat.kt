package com.oppositrack.presentation.pinned

import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.domain.util.APP_TIME_ZONE
import com.oppositrack.presentation.util.formatExamDateShort
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * P-08 · formatos del mensaje fijado.
 *
 * [updatedAt] llega como instante UTC: se pasa a la zona de producto
 * (Europe/Madrid) antes de escribir el día, igual que la revisión semanal.
 */

/** "3 dic 2026": fecha legible del último cambio del mensaje fijado. */
fun formatPinnedDate(
    instant: Instant,
    zone: TimeZone = APP_TIME_ZONE
): String = formatExamDateShort(instant.toLocalDateTime(zone).date)

/** "Fijado por Test Trainer" o un texto neutro si la capa de datos no lo resolvió. */
fun pinnedAuthorLabel(message: PinnedMessage): String {
    val name = message.trainerName?.trim().orEmpty()
    return if (name.isEmpty()) "Fijado por tu entrenador" else "Fijado por $name"
}
