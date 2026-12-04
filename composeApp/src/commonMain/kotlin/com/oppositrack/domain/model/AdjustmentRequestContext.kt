package com.oppositrack.domain.model

import kotlin.time.Instant

/**
 * Resumen de la última marca de un cliente (P-11).
 *
 * [physicalTestName] y [unit] los resuelve el caso de uso con una consulta
 * batch al catálogo de pruebas; si la prueba ya no existe, no se construye el
 * resumen y el campo queda null.
 */
data class LastResultSummary(
    val physicalTestName: String,
    val value: Double,
    val unit: TestUnit,
    val passed: Boolean,
    val recordedDate: Instant
)

/**
 * Contexto que el entrenador ve junto a una solicitud de ajuste antes de
 * decidir (P-11). Todos los campos son opcionales o tienen un valor neutro:
 * la UI decide cómo explicar cada ausencia.
 *
 * - [adherencePercent]: entrenamientos COMPLETED / programados en los últimos
 *   14 días (excluye NOTE y CANCELLED). Null si no había programados.
 * - [averageRpe]: media de RPE de los COMPLETED de esos 14 días con RPE no
 *   nulo, redondeada a 1 decimal. Null si no hay datos.
 * - [lastResult]: última marca del cliente por fecha de registro.
 * - [daysToExam]: días hasta la fecha de examen del cliente en Europe/Madrid.
 *   Null sin fecha; puede ser negativo si ya pasó.
 * - [trainingTitle] / [trainingDate]: sesión ancla de la solicitud, si la hay.
 * - [completedTrainings14d] / [scheduledTrainings14d]: numerador y denominador
 *   de [adherencePercent], para que la UI pueda explicar el porcentaje.
 */
data class AdjustmentRequestContext(
    val adherencePercent: Int? = null,
    val averageRpe: Double? = null,
    val lastResult: LastResultSummary? = null,
    val daysToExam: Int? = null,
    val trainingTitle: String? = null,
    val trainingDate: Instant? = null,
    val completedTrainings14d: Int = 0,
    val scheduledTrainings14d: Int = 0
)

/**
 * Solicitud de ajuste con el contexto de progreso que necesita el entrenador
 * para responder sin salir de la cola (P-11).
 */
data class AdjustmentRequestWithContext(
    val request: AdjustmentRequest,
    val context: AdjustmentRequestContext
)
