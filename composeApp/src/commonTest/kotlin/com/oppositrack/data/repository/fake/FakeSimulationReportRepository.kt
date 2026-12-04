package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.SimulationPriority
import com.oppositrack.domain.model.SimulationReport
import com.oppositrack.domain.model.SimulationReportStatus
import com.oppositrack.domain.repository.SimulationReportRepository
import kotlin.time.Clock

/**
 * Fake in-memory de [SimulationReportRepository] (P-15).
 *
 * No simula RLS: los casos de uso validan sesión, rol y autoría. Reproduce la
 * idempotencia de un informe por simulacro, la firma y la conversión de
 * prioridades para poder testear el flujo completo sin red.
 */
class FakeSimulationReportRepository : SimulationReportRepository {

    private val reports = mutableListOf<SimulationReport>()
    private var nextReportId = 1
    private var nextPriorityId = 1

    var failGet: Throwable? = null
    var failGetById: Throwable? = null
    var failGetPriority: Throwable? = null
    var failCreate: Throwable? = null
    var failSign: Throwable? = null
    var failMarkConverted: Throwable? = null

    var createCalls = 0
        private set
    var signCalls = 0
        private set
    var markConvertedCalls = 0
        private set

    override suspend fun getForSimulation(
        simulationGroupId: String
    ): Result<SimulationReport?> {
        failGet?.let {
            return Result.error(it, "Error simulado al cargar el informe")
        }
        return Result.success(reports.firstOrNull { it.simulationGroupId == simulationGroupId })
    }

    override suspend fun getById(reportId: String): Result<SimulationReport?> {
        failGetById?.let {
            return Result.error(it, "Error simulado al cargar el informe")
        }
        return Result.success(reports.firstOrNull { it.id == reportId })
    }

    override suspend fun getPriorityById(
        priorityId: String
    ): Result<SimulationPriority?> {
        failGetPriority?.let {
            return Result.error(it, "Error simulado al cargar la prioridad")
        }
        return Result.success(
            reports.asSequence()
                .flatMap { it.priorities.asSequence() }
                .firstOrNull { it.id == priorityId }
        )
    }

    override suspend fun create(report: SimulationReport): Result<SimulationReport> {
        createCalls++
        failCreate?.let {
            return Result.error(it, "Error simulado al crear el informe")
        }

        if (reports.any { it.simulationGroupId == report.simulationGroupId }) {
            return Result.error(
                IllegalStateException("Report already exists"),
                "El simulacro ya tiene un informe"
            )
        }

        val reportId = "fake-report-" + nextReportId++
        val priorities = report.priorities.map { priority ->
            priority.copy(
                id = "fake-priority-" + nextPriorityId++,
                reportId = reportId
            )
        }
        val created = report.copy(
            id = reportId,
            priorities = priorities,
            createdAt = Clock.System.now()
        )
        reports.add(created)
        return Result.success(created)
    }

    override suspend fun sign(reportId: String): Result<SimulationReport> {
        signCalls++
        failSign?.let {
            return Result.error(it, "Error simulado al firmar el informe")
        }

        val index = reports.indexOfFirst { it.id == reportId }
        if (index == -1) {
            return Result.error(
                IllegalStateException("Report not found"),
                "No se encontró el informe para firmar"
            )
        }

        val existing = reports[index]
        if (existing.isSigned) return Result.success(existing)

        val signed = existing.copy(
            status = SimulationReportStatus.SIGNED,
            signedAt = Clock.System.now(),
            signedBy = existing.trainerId
        )
        reports[index] = signed
        return Result.success(signed)
    }

    override suspend fun markPriorityConverted(
        priorityId: String,
        trainingId: String
    ): Result<SimulationPriority> {
        markConvertedCalls++
        failMarkConverted?.let {
            return Result.error(it, "Error simulado al marcar la prioridad")
        }

        reports.indices.forEach { reportIndex ->
            val report = reports[reportIndex]
            val priorityIndex = report.priorities.indexOfFirst { it.id == priorityId }
            if (priorityIndex != -1) {
                val priority = report.priorities[priorityIndex]
                if (priority.convertedTrainingId != null) {
                    return if (priority.convertedTrainingId == trainingId) {
                        Result.success(priority)
                    } else {
                        Result.error(
                            IllegalStateException("Priority already converted"),
                            "La prioridad ya se convirtió en otro entrenamiento"
                        )
                    }
                }

                val updated = priority.copy(convertedTrainingId = trainingId)
                val priorities = report.priorities.toMutableList()
                priorities[priorityIndex] = updated
                reports[reportIndex] = report.copy(priorities = priorities)
                return Result.success(updated)
            }
        }

        return Result.error(
            IllegalStateException("Priority not found"),
            "No se encontró la prioridad"
        )
    }

    // =========================================================================
    // HELPERS DE TEST
    // =========================================================================

    fun seed(report: SimulationReport) {
        val reportId = report.id.ifBlank { "fake-report-" + nextReportId++ }
        val priorities = report.priorities.map { priority ->
            priority.copy(
                id = priority.id.ifBlank { "fake-priority-" + nextPriorityId++ },
                reportId = reportId
            )
        }
        reports.add(report.copy(id = reportId, priorities = priorities))
    }

    fun getAllReports(): List<SimulationReport> = reports.toList()

    fun getPriorities(reportId: String): List<SimulationPriority> =
        reports.firstOrNull { it.id == reportId }?.priorities.orEmpty()

    fun clear() {
        reports.clear()
        nextReportId = 1
        nextPriorityId = 1
        failGet = null
        failGetById = null
        failGetPriority = null
        failCreate = null
        failSign = null
        failMarkConverted = null
        createCalls = 0
        signCalls = 0
        markConvertedCalls = 0
    }
}
