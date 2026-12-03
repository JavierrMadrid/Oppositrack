package com.oppositrack.presentation.calls

import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

/**
 * Utilidades puras de presentación del calendario de convocatorias (F-05).
 *
 * Se mantienen sin Compose ni dependencias del reloj del sistema para poder
 * probarlas con fechas fijas.
 */

/** Estado del plazo de inscripción de una convocatoria. */
enum class RegistrationStatus {
    /** El plazo está abierto hoy. */
    OPEN,

    /** El plazo aún no ha empezado. */
    UPCOMING,

    /** El plazo ya ha terminado. */
    CLOSED,

    /** No se ha publicado ningún plazo de inscripción. */
    NOT_ANNOUNCED
}

/**
 * Días que faltan entre [from] y [target].
 *
 * Positivo si [target] está en el futuro, 0 si es el mismo día y negativo si
 * ya ha pasado.
 */
fun daysUntil(from: LocalDate, target: LocalDate): Int =
    (target.toEpochDays() - from.toEpochDays()).toInt()

/**
 * Texto con los días restantes respetando singular y plural.
 *
 * Ejemplos: "Faltan 21 días", "Falta 1 día", "Es hoy", "Pasó ayer",
 * "Pasó hace 4 días".
 */
fun daysRemainingLabel(days: Int): String = when {
    days > 1 -> "Faltan $days días"
    days == 1 -> "Falta 1 día"
    days == 0 -> "Es hoy"
    days == -1 -> "Pasó ayer"
    else -> "Pasó hace ${-days} días"
}

/**
 * Fecha completa en castellano: "12 de marzo de 2027".
 *
 * Se escribe a mano porque el proyecto no incluye un formateador
 * multiplataforma de fechas y los nombres de mes son estables.
 */
fun formatCallDateLong(date: LocalDate): String =
    "${date.day} de ${monthName(date.month)} de ${date.year}"

/**
 * Fecha corta en castellano: "12 mar 2027".
 */
fun formatCallDateShort(date: LocalDate): String =
    "${date.day} ${monthShortName(date.month)} ${date.year}"

/**
 * Rango de inscripción legible según los datos disponibles.
 *
 * - Inicio y fin: "Inscripción del 1 feb 2027 al 15 feb 2027"
 * - Solo inicio: "Inscripción desde el 1 feb 2027"
 * - Solo fin: "Inscripción hasta el 15 feb 2027"
 * - Ninguno: "Sin plazo de inscripción publicado"
 */
fun formatRegistrationRange(
    start: LocalDate?,
    end: LocalDate?
): String = when {
    start != null && end != null ->
        "Inscripción del ${formatCallDateShort(start)} al ${formatCallDateShort(end)}"
    start != null -> "Inscripción desde el ${formatCallDateShort(start)}"
    end != null -> "Inscripción hasta el ${formatCallDateShort(end)}"
    else -> "Sin plazo de inscripción publicado"
}

/**
 * Calcula el estado del plazo de inscripción para [today].
 *
 * Si las fechas vienen invertidas (fin anterior al inicio) se considera que
 * no hay plazo publicado: es un dato incoherente y no debe mostrarse como
 * abierto.
 */
fun registrationStatus(
    today: LocalDate,
    start: LocalDate?,
    end: LocalDate?
): RegistrationStatus {
    if (start == null && end == null) return RegistrationStatus.NOT_ANNOUNCED
    if (start != null && end != null && end < start) return RegistrationStatus.NOT_ANNOUNCED

    if (start != null && today < start) return RegistrationStatus.UPCOMING
    if (end != null && today > end) return RegistrationStatus.CLOSED
    return RegistrationStatus.OPEN
}

/** Etiqueta visible del estado de inscripción. */
fun registrationStatusLabel(status: RegistrationStatus): String = when (status) {
    RegistrationStatus.OPEN -> "Inscripción abierta"
    RegistrationStatus.UPCOMING -> "Inscripción próximamente"
    RegistrationStatus.CLOSED -> "Inscripción cerrada"
    RegistrationStatus.NOT_ANNOUNCED -> "Sin plazo publicado"
}

/** True cuando la convocatoria ya ha pasado respecto a [today]. */
fun isPastCall(today: LocalDate, callDate: LocalDate): Boolean = callDate < today

private fun monthName(month: Month): String = when (month) {
    Month.JANUARY -> "enero"
    Month.FEBRUARY -> "febrero"
    Month.MARCH -> "marzo"
    Month.APRIL -> "abril"
    Month.MAY -> "mayo"
    Month.JUNE -> "junio"
    Month.JULY -> "julio"
    Month.AUGUST -> "agosto"
    Month.SEPTEMBER -> "septiembre"
    Month.OCTOBER -> "octubre"
    Month.NOVEMBER -> "noviembre"
    Month.DECEMBER -> "diciembre"
}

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
