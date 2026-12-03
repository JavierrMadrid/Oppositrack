package com.oppositrack.presentation.home

import kotlinx.datetime.LocalDate

/**
 * Días que faltan para el examen (F-01).
 *
 * Positivo si el examen aún no ha llegado, 0 si es hoy y negativo si ya pasó.
 * Es una función pura para poder probarla sin depender del reloj del sistema.
 */
fun daysUntilExam(today: LocalDate, examDate: LocalDate): Int =
    (examDate.toEpochDays() - today.toEpochDays()).toInt()

/**
 * Texto de la cuenta atrás respetando singular y plural.
 *
 * Ejemplos: "Quedan 84 días", "Queda 1 día", "Es hoy", "Hace 3 días".
 */
fun examCountdownLabel(days: Int): String = when {
    days > 1 -> "Quedan $days días"
    days == 1 -> "Queda 1 día"
    days == 0 -> "Es hoy"
    days == -1 -> "Hace 1 día"
    else -> "Hace ${-days} días"
}
