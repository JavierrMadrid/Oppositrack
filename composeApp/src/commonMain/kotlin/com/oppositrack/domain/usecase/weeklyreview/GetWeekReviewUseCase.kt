package com.oppositrack.domain.usecase.weeklyreview

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.WeeklyReview
import com.oppositrack.domain.repository.WeeklyReviewRepository
import com.oppositrack.domain.util.currentWeekStart
import com.oppositrack.domain.util.weekStartOf
import kotlinx.datetime.LocalDate

/**
 * Lee la revisión semanal de un cliente (P-05).
 *
 * Devuelve null si esa semana todavía no se ha revisado. [Params.weekStart] es
 * opcional, puede ser cualquier día de la semana y se normaliza al lunes ISO;
 * por defecto se usa la semana actual en Europe/Madrid.
 */
class GetWeekReviewUseCase(
    private val weeklyReviewRepository: WeeklyReviewRepository
) : ParamsUseCase<GetWeekReviewUseCase.Params, WeeklyReview?>() {

    data class Params(
        val clientId: String,
        val weekStart: LocalDate = currentWeekStart()
    )

    override suspend fun execute(params: Params): Result<WeeklyReview?> {
        if (params.clientId.isBlank()) {
            return Result.error(
                IllegalArgumentException("clientId vacío"),
                "No se pudo cargar la revisión de la semana: cliente no válido"
            )
        }

        return weeklyReviewRepository.getReview(
            clientId = params.clientId,
            weekStart = weekStartOf(params.weekStart)
        )
    }
}
