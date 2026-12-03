package com.oppositrack.domain.usecase.weeklyreview

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.WeeklyReview
import com.oppositrack.domain.repository.WeeklyReviewRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.util.currentWeekStart
import com.oppositrack.domain.util.weekStartOf
import kotlinx.datetime.LocalDate

/**
 * Marca la semana de un cliente como revisada por el entrenador actual (P-05).
 *
 * El entrenador se resuelve con sesión ([GetCurrentUserUseCase]); la UI no lo
 * pasa. [Params.weekStart] es opcional y puede ser cualquier día de la semana:
 * el caso de uso lo normaliza al lunes ISO. Si se omite, se usa la semana
 * actual en Europe/Madrid.
 *
 * La autorización real la impone RLS: solo el entrenador del cliente puede
 * insertar o actualizar la fila.
 */
class MarkWeekReviewedUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val weeklyReviewRepository: WeeklyReviewRepository
) : ParamsUseCase<MarkWeekReviewedUseCase.Params, WeeklyReview>() {

    data class Params(
        val clientId: String,
        val weekStart: LocalDate = currentWeekStart(),
        val notes: String? = null
    )

    override suspend fun execute(params: Params): Result<WeeklyReview> {
        if (params.clientId.isBlank()) {
            return Result.error(
                IllegalArgumentException("clientId vacío"),
                "No se pudo marcar la semana como revisada: cliente no válido"
            )
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo marcar la semana como revisada: inicia sesión de nuevo"
            )
        } ?: return Result.error(
            IllegalStateException("Sin sesión"),
            "No se pudo marcar la semana como revisada: inicia sesión de nuevo"
        )

        if (!user.isTrainer) {
            return Result.error(
                IllegalArgumentException("El usuario actual no es entrenador"),
                "Solo un entrenador puede marcar la semana como revisada"
            )
        }

        if (user.id == params.clientId) {
            return Result.error(
                IllegalArgumentException("Un entrenador no puede revisar su propia semana"),
                "No puedes marcar tu propia semana como revisada"
            )
        }

        val notes = params.notes?.trim()?.takeIf { it.isNotEmpty() }

        return weeklyReviewRepository.markReviewed(
            clientId = params.clientId,
            trainerId = user.id,
            weekStart = weekStartOf(params.weekStart),
            notes = notes
        )
    }
}
