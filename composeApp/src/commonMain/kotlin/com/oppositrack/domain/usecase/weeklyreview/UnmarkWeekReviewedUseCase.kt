package com.oppositrack.domain.usecase.weeklyreview

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.WeeklyReviewRepository
import com.oppositrack.domain.util.currentWeekStart
import com.oppositrack.domain.util.weekStartOf
import kotlinx.datetime.LocalDate

/**
 * Desmarca la semana de un cliente como revisada (P-05).
 *
 * [Params.weekStart] es opcional y se normaliza al lunes ISO; por defecto se
 * usa la semana actual en Europe/Madrid. RLS solo permite borrar al entrenador
 * autor de la revisión.
 */
class UnmarkWeekReviewedUseCase(
    private val weeklyReviewRepository: WeeklyReviewRepository
) : ParamsUseCase<UnmarkWeekReviewedUseCase.Params, Unit>() {

    data class Params(
        val clientId: String,
        val weekStart: LocalDate = currentWeekStart()
    )

    override suspend fun execute(params: Params): Result<Unit> {
        if (params.clientId.isBlank()) {
            return Result.error(
                IllegalArgumentException("clientId vacío"),
                "No se pudo desmarcar la semana como revisada: cliente no válido"
            )
        }

        return weeklyReviewRepository.unmarkReviewed(
            clientId = params.clientId,
            weekStart = weekStartOf(params.weekStart)
        )
    }
}
