package com.oppositrack.domain.usecase.simulation

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.SimulationReport
import com.oppositrack.domain.repository.SimulationReportRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * P-15 · Firma el informe post-simulacro (DRAFT -> SIGNED).
 *
 * Solo el entrenador autor puede firmarlo. Si ya estaba firmado devuelve el
 * informe actual sin volver a escribir: firmar dos veces es idempotente.
 * La firma guarda signed_at y signed_by en la capa de datos.
 */
class SignSimulationReportUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val simulationReportRepository: SimulationReportRepository
) : ParamsUseCase<SignSimulationReportUseCase.Params, SimulationReport>() {

    data class Params(val reportId: String)

    override suspend fun execute(params: Params): Result<SimulationReport> {
        val reportId = params.reportId.trim()
        if (reportId.isEmpty()) {
            return invalid("El informe no es válido")
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo firmar el informe: inicia sesión de nuevo"
            )
        } ?: return invalid("No se pudo firmar el informe: inicia sesión de nuevo")

        if (!user.isTrainer) {
            return invalid("Solo un entrenador puede firmar el informe")
        }

        val report = when (
            val reportResult = simulationReportRepository.getById(reportId)
        ) {
            is Result.Success -> reportResult.data
                ?: return invalid("No se encontró el informe")
            is Result.Error -> return Result.error(
                reportResult.exception,
                reportResult.message ?: "No se pudo cargar el informe"
            )
        }

        if (report.trainerId != user.id) {
            return invalid("Solo el entrenador autor puede firmar el informe")
        }

        if (report.isSigned) {
            return Result.success(report)
        }

        return simulationReportRepository.sign(reportId)
    }

    private fun invalid(message: String): Result<SimulationReport> =
        Result.error(IllegalArgumentException(message), message)
}
