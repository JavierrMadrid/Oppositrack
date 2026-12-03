package com.oppositrack.domain.usecase.call

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.OppositionCall
import com.oppositrack.domain.repository.OppositionCallRepository
import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * Carga las próximas convocatorias de una oposición (F-05).
 *
 * [Params.from] es opcional: si se omite se usa la fecha local de hoy, de modo
 * que la pantalla no repite el cálculo de zona horaria.
 */
class GetUpcomingOppositionCallsUseCase(
    private val repository: OppositionCallRepository
) : ParamsUseCase<GetUpcomingOppositionCallsUseCase.Params, List<OppositionCall>>() {

    data class Params(
        val oppositionId: String,
        val from: LocalDate? = null
    )

    override suspend fun execute(params: Params): Result<List<OppositionCall>> {
        if (params.oppositionId.isBlank()) {
            return Result.error(
                IllegalArgumentException("oppositionId vacío"),
                "No se pudieron cargar las convocatorias: oposición no válida"
            )
        }

        val from = params.from
            ?: Clock.System.now()
                .toLocalDateTime(TimeZone.currentSystemDefault())
                .date

        return repository.getUpcomingCalls(
            oppositionId = params.oppositionId,
            from = from
        )
    }
}
