package com.oppositrack.domain.usecase.simulation

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.SimulationReport
import com.oppositrack.domain.repository.SimulationReportRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * P-15 · Lee el informe post-simulacro de un simulacro.
 *
 * Devuelve null si todavía no existe. La visibilidad la impone RLS: el
 * entrenador del cliente ve borradores y firmados; el cliente solo ve el
 * informe cuando está SIGNED. Este caso de uso solo exige sesión y un id de
 * simulacro válido para dar un mensaje claro antes de la consulta.
 */
class GetSimulationReportUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val simulationReportRepository: SimulationReportRepository
) : ParamsUseCase<GetSimulationReportUseCase.Params, SimulationReport?>() {

    data class Params(val simulationGroupId: String)

    override suspend fun execute(params: Params): Result<SimulationReport?> {
        val groupId = params.simulationGroupId.trim()
        if (groupId.isEmpty()) {
            return invalid("El simulacro no es válido")
        }

        val session = getCurrentUserUseCase()
        if (session is Result.Error) {
            return Result.error(
                session.exception,
                session.message ?: "No se pudo cargar el informe: inicia sesión de nuevo"
            )
        }
        if ((session as Result.Success).data == null) {
            return invalid("No se pudo cargar el informe: inicia sesión de nuevo")
        }

        return simulationReportRepository.getForSimulation(groupId)
    }

    private fun invalid(message: String): Result<SimulationReport?> =
        Result.error(IllegalArgumentException(message), message)
}
