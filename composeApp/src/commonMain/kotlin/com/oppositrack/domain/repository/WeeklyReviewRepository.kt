package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.WeeklyReview
import kotlinx.datetime.LocalDate

/**
 * Repositorio del estado de revisión semanal (P-05).
 *
 * Hay una fila por cliente y semana ISO. La autorización real la impone RLS:
 * el cliente solo lee lo suyo y solo su entrenador puede marcar o desmarcar.
 */
interface WeeklyReviewRepository {

    /**
     * Devuelve la revisión de [clientId] para la semana que empieza en
     * [weekStart] (lunes), o null si esa semana no se ha revisado.
     */
    suspend fun getReview(clientId: String, weekStart: LocalDate): Result<WeeklyReview?>

    /**
     * Marca la semana como revisada. Es idempotente: si ya existe la fila de
     * (clientId, weekStart), actualiza reviewed_at y notes en vez de duplicar.
     */
    suspend fun markReviewed(
        clientId: String,
        trainerId: String,
        weekStart: LocalDate,
        notes: String? = null
    ): Result<WeeklyReview>

    /**
     * Elimina la marca de revisión de (clientId, weekStart), si existe.
     */
    suspend fun unmarkReviewed(clientId: String, weekStart: LocalDate): Result<Unit>
}
