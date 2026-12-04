package com.oppositrack.presentation.adjustment

import com.oppositrack.domain.model.AdjustmentRequestContext
import com.oppositrack.domain.model.AdjustmentStatus
import com.oppositrack.domain.model.LastResultSummary
import com.oppositrack.domain.util.APP_TIME_ZONE
import com.oppositrack.presentation.stats.formatStatValue
import com.oppositrack.presentation.util.formatExamDateShort
import kotlin.math.roundToInt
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

// =============================================================================
// P-11 · CONTEXTO DEL CLIENTE
// =============================================================================

/**
 * "Adherencia 67% (2/3)": porcentaje y entrenamientos completados sobre los
 * programados en los últimos 14 días.
 */
fun formatAdjustmentAdherence(percent: Int, completed: Int, scheduled: Int): String =
    "Adherencia $percent% ($completed/$scheduled)"

/**
 * "RPE medio 7.5": siempre con un decimal, porque el dominio ya redondea a uno
 * y así dos semanas con 7 y 8 no se leen como un empate exacto.
 */
fun formatAdjustmentAverageRpe(value: Double): String {
    val tenths = (value * 10).roundToInt()
    val whole = tenths / 10
    val decimal = (tenths % 10 + 10) % 10
    return "RPE medio $whole.$decimal"
}

/**
 * Cuenta atrás del examen: "Examen hoy", "Examen en 101 días" o
 * "Examen hace 4 días" si la fecha ya pasó. Singular y plural explícitos.
 */
fun formatAdjustmentExamCountdown(days: Int): String = when {
    days == 0 -> "Examen hoy"
    days == 1 -> "Examen en 1 día"
    days > 1 -> "Examen en $days días"
    days == -1 -> "Examen hace 1 día"
    else -> "Examen hace ${-days} días"
}

/** "45 reps · Apto": valor con unidad y resultado de la última marca. */
fun formatAdjustmentResultValue(result: LastResultSummary): String {
    val verdict = if (result.passed) "Apto" else "No apto"
    return formatStatValue(result.value, result.unit) + " · " + verdict
}

/** Fecha de la última marca, sin hora: "2 dic 2026". */
fun formatAdjustmentResultDate(
    result: LastResultSummary,
    zone: TimeZone = APP_TIME_ZONE
): String = formatExamDateShort(result.recordedDate.toLocalDateTime(zone).date)

/**
 * ¿Hay algo que enseñar del contexto? Evita pintar una caja vacía cuando el
 * cliente no tiene datos de progreso ni sesión ancla resoluble.
 */
fun AdjustmentRequestContext.hasVisibleContext(): Boolean =
    adherencePercent != null ||
        averageRpe != null ||
        lastResult != null ||
        daysToExam != null ||
        trainingTitle != null

/**
 * Resumen compacto del diálogo: no incluye la sesión ancla, así que solo
 * cuenta como visible si hay algún dato de progreso. Evita una caja vacía
 * cuando lo único que existe es el título de la sesión.
 */
fun AdjustmentRequestContext.hasCompactContext(): Boolean =
    adherencePercent != null ||
        averageRpe != null ||
        lastResult != null ||
        daysToExam != null

/** Texto de estado que ve el cliente en su historial. */
fun AdjustmentStatus.label(): String = when (this) {
    AdjustmentStatus.PENDING -> "Pendiente"
    AdjustmentStatus.RESOLVED -> "Resuelta"
    AdjustmentStatus.DISMISSED -> "Descartada"
    AdjustmentStatus.CANCELLED -> "Cancelada"
}
