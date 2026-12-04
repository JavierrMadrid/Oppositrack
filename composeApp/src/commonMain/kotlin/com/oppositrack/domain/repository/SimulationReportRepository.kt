package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.SimulationPriority
import com.oppositrack.domain.model.SimulationReport

/**
 * Repositorio del informe post-simulacro y sus prioridades (P-15).
 *
 * La autorizacion real la impone RLS:
 * - el entrenador del cliente (personal o de grupo) lee y escribe;
 * - el cliente solo lee el informe y sus prioridades cuando esta SIGNED.
 *
 * Los casos de uso validan ademas la sesion, el rol y la propiedad del cliente.
 */
interface SimulationReportRepository {

    /** Informe del simulacro [simulationGroupId], con sus prioridades ordenadas. */
    suspend fun getForSimulation(simulationGroupId: String): Result<SimulationReport?>

    /**
     * Informe por id; null si no existe o no es visible para la sesion.
     *
     * Tiene implementacion por defecto para que un fake centrado en las cuatro
     * operaciones basicas siga compilando. El repositorio real y el fake de
     * tests la sobrescriben.
     */
    suspend fun getById(reportId: String): Result<SimulationReport?> =
        Result.success(null)

    /** Prioridad por id; null si no existe o no es visible para la sesion. */
    suspend fun getPriorityById(priorityId: String): Result<SimulationPriority?> =
        Result.success(null)

    /**
     * Crea el informe y sus prioridades. El id y los timestamps los genera la
     * base. Si falla la insercion de prioridades, el informe se elimina
     * (cascade) para no dejar un borrador a medias.
     */
    suspend fun create(report: SimulationReport): Result<SimulationReport>

    /**
     * Firma el informe: DRAFT -> SIGNED y guarda signed_at/signed_by. Si ya
     * estaba firmado devuelve el informe actual.
     */
    suspend fun sign(reportId: String): Result<SimulationReport>

    /**
     * Marca la prioridad como convertida en [trainingId]. Devuelve la prioridad
     * actualizada. No sobrescribe una conversion previa.
     */
    suspend fun markPriorityConverted(
        priorityId: String,
        trainingId: String
    ): Result<SimulationPriority>
}
