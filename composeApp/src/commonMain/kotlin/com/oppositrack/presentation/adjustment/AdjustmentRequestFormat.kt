package com.oppositrack.presentation.adjustment

import com.oppositrack.domain.model.AdjustmentStatus
import com.oppositrack.domain.util.APP_TIME_ZONE
import com.oppositrack.presentation.util.formatExamDateShort
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * P-07 · formato de fechas y estados de las solicitudes de ajuste.
 *
 * Se mantiene fuera de los composables para poder probarlo sin Compose. Las
 * fechas se pintan en la zona del producto (Europe/Madrid), igual que el resto
 * de la app.
 */
fun formatAdjustmentDateTime(
    instant: Instant,
    zone: TimeZone = APP_TIME_ZONE
): String {
    val local = instant.toLocalDateTime(zone)
    val hour = local.hour.toString().padStart(2, '0')
    val minute = local.minute.toString().padStart(2, '0')
    return "${formatExamDateShort(local.date)} · $hour:$minute"
}

/** Texto de estado que ve el cliente en su historial. */
fun AdjustmentStatus.label(): String = when (this) {
    AdjustmentStatus.PENDING -> "Pendiente"
    AdjustmentStatus.RESOLVED -> "Resuelta"
    AdjustmentStatus.DISMISSED -> "Descartada"
    AdjustmentStatus.CANCELLED -> "Cancelada"
}
