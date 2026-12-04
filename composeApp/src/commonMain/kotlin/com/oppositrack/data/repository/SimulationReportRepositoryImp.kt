package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.SimulationPriority
import com.oppositrack.domain.model.SimulationReport
import com.oppositrack.domain.model.SimulationReportStatus
import com.oppositrack.domain.repository.SimulationReportRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Implementacion Supabase (PostgREST) del informe post-simulacro (P-15).
 *
 * Tablas:
 *   - public.simulation_reports (cabecera y estado DRAFT/SIGNED)
 *   - public.simulation_priorities (prioridades ordenadas del informe)
 *
 * RLS:
 *   - SELECT: entrenador del cliente (personal o de grupo) y, cuando el
 *     informe esta SIGNED, el propio cliente.
 *   - INSERT/UPDATE/DELETE: solo el entrenador del cliente.
 *
 * create no usa transaccion: inserta la cabecera y luego las prioridades; si
 * falla el segundo paso borra la cabecera para que el cascade no deje un
 * informe a medias.
 */
class SimulationReportRepositoryImp : SimulationReportRepository {

    private val postgrest = SupabaseClientProvider.client.postgrest

    override suspend fun getForSimulation(
        simulationGroupId: String
    ): Result<SimulationReport?> {
        if (simulationGroupId.isBlank()) return Result.success(null)
        return try {
            val row = postgrest
                .from(TABLE)
                .select { filter { eq("simulation_group_id", simulationGroupId) } }
                .decodeSingleOrNull<SimulationReportRow>()

            Result.success(row?.let { assemble(it) })
        } catch (e: Exception) {
            Result.error(e, "Error al cargar el informe del simulacro")
        }
    }

    override suspend fun getById(reportId: String): Result<SimulationReport?> {
        if (reportId.isBlank()) return Result.success(null)
        return try {
            val row = postgrest
                .from(TABLE)
                .select { filter { eq("id", reportId) } }
                .decodeSingleOrNull<SimulationReportRow>()

            Result.success(row?.let { assemble(it) })
        } catch (e: Exception) {
            Result.error(e, "Error al cargar el informe")
        }
    }

    override suspend fun getPriorityById(
        priorityId: String
    ): Result<SimulationPriority?> {
        if (priorityId.isBlank()) return Result.success(null)
        return try {
            val row = postgrest
                .from(PRIORITIES_TABLE)
                .select { filter { eq("id", priorityId) } }
                .decodeSingleOrNull<SimulationPriorityRow>()

            Result.success(row?.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al cargar la prioridad del informe")
        }
    }

    override suspend fun create(report: SimulationReport): Result<SimulationReport> {
        var createdReportId: String? = null
        return try {
            val reportRow = postgrest
                .from(TABLE)
                .insert(
                    SimulationReportInsertDto(
                        simulationGroupId = report.simulationGroupId,
                        clientId = report.clientId,
                        trainerId = report.trainerId,
                        callId = report.callId,
                        status = report.status.name
                    )
                ) {
                    select()
                }
                .decodeSingle<SimulationReportRow>()
            createdReportId = reportRow.id

            val priorities = insertPriorities(reportRow.id, report.priorities)
            Result.success(reportRow.toDomain(priorities))
        } catch (e: Exception) {
            // Limpieza best-effort: el cascade borra las prioridades.
            createdReportId?.let { reportId ->
                runCatching {
                    postgrest.from(TABLE).delete { filter { eq("id", reportId) } }
                }
            }
            Result.error(e, "Error al crear el informe del simulacro")
        }
    }

    override suspend fun sign(reportId: String): Result<SimulationReport> {
        val signerId = SupabaseClientProvider.client.auth
            .currentSessionOrNull()?.user?.id
            ?: return Result.error(
                IllegalStateException("No session"),
                "No se pudo firmar el informe: inicia sesión de nuevo"
            )

        return try {
            val now = Clock.System.now().toString()
            val updated = postgrest
                .from(TABLE)
                .update(
                    SimulationReportSignDto(
                        status = SimulationReportStatus.SIGNED.name,
                        signedAt = now,
                        signedBy = signerId
                    )
                ) {
                    filter {
                        eq("id", reportId)
                        eq("status", SimulationReportStatus.DRAFT.name)
                    }
                    select()
                }
                .decodeSingleOrNull<SimulationReportRow>()

            if (updated != null) {
                Result.success(assemble(updated))
            } else {
                // Ya estaba firmado (o la sesion no puede verlo): se devuelve
                // el estado actual sin duplicar la firma.
                getById(reportId).flatMap { report ->
                    if (report != null) {
                        Result.success(report)
                    } else {
                        Result.error(
                            IllegalStateException("Report not found"),
                            "No se encontró el informe para firmar"
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Result.error(e, "Error al firmar el informe del simulacro")
        }
    }

    override suspend fun markPriorityConverted(
        priorityId: String,
        trainingId: String
    ): Result<SimulationPriority> {
        return try {
            val row = postgrest
                .from(PRIORITIES_TABLE)
                .update(
                    SimulationPriorityConvertedDto(convertedTrainingId = trainingId)
                ) {
                    filter {
                        eq("id", priorityId)
                        // No sobrescribe otra conversion ya guardada.
                        filter(
                            column = "converted_training_id",
                            operator = FilterOperator.IS,
                            value = "null"
                        )
                    }
                    select()
                }
                .decodeSingleOrNull<SimulationPriorityRow>()

            if (row != null) {
                Result.success(row.toDomain())
            } else {
                // Si otro proceso ya la convirtio al mismo entrenamiento, el
                // resultado es idempotente; si fue a otro, es un error.
                getPriorityById(priorityId).flatMap { existing ->
                    when {
                        existing == null -> Result.error(
                            IllegalStateException("Priority not found"),
                            "No se encontró la prioridad"
                        )
                        existing.convertedTrainingId == trainingId ->
                            Result.success(existing)
                        else -> Result.error(
                            IllegalStateException("Priority already converted"),
                            "La prioridad ya se convirtió en otro entrenamiento"
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Result.error(e, "Error al marcar la prioridad como convertida")
        }
    }

    // =========================================================================
    // INTERNOS
    // =========================================================================

    private suspend fun assemble(row: SimulationReportRow): SimulationReport =
        row.toDomain(loadPriorities(row.id))

    private suspend fun loadPriorities(reportId: String): List<SimulationPriority> {
        val rows = postgrest
            .from(PRIORITIES_TABLE)
            .select {
                filter { eq("report_id", reportId) }
                order(column = "sort_order", order = Order.ASCENDING)
            }
            .decodeList<SimulationPriorityRow>()

        return rows.map { it.toDomain() }.sortedBy { it.sortOrder }
    }

    private suspend fun insertPriorities(
        reportId: String,
        priorities: List<SimulationPriority>
    ): List<SimulationPriority> {
        if (priorities.isEmpty()) return emptyList()

        val rows = postgrest
            .from(PRIORITIES_TABLE)
            .insert(
                priorities.mapIndexed { index, priority ->
                    SimulationPriorityInsertDto(
                        reportId = reportId,
                        physicalTestId = priority.physicalTestId,
                        title = priority.title,
                        reason = priority.reason,
                        suggestedAction = priority.suggestedAction,
                        targetValue = priority.targetValue,
                        sortOrder = priority.sortOrder.takeIf { it >= 0 } ?: index
                    )
                }
            ) {
                select()
            }
            .decodeList<SimulationPriorityRow>()

        return rows.map { it.toDomain() }.sortedBy { it.sortOrder }
    }

    private companion object {
        const val TABLE = "simulation_reports"
        const val PRIORITIES_TABLE = "simulation_priorities"
    }

    // =========================================================================
    // DTOs (solo capa de datos)
    // =========================================================================

    @Serializable
    private data class SimulationReportRow(
        @SerialName("id") val id: String,
        @SerialName("simulation_group_id") val simulationGroupId: String,
        @SerialName("client_id") val clientId: String,
        @SerialName("trainer_id") val trainerId: String,
        @SerialName("call_id") val callId: String? = null,
        @SerialName("status") val status: String,
        @SerialName("created_at") val createdAt: String,
        @SerialName("signed_at") val signedAt: String? = null,
        @SerialName("signed_by") val signedBy: String? = null
    ) {
        fun toDomain(priorities: List<SimulationPriority>): SimulationReport =
            SimulationReport(
                id = id,
                simulationGroupId = simulationGroupId,
                clientId = clientId,
                trainerId = trainerId,
                callId = callId,
                status = SimulationReportStatus.entries
                    .firstOrNull { it.name == status }
                    ?: SimulationReportStatus.DRAFT,
                priorities = priorities,
                createdAt = Instant.parse(createdAt),
                signedAt = signedAt?.let { runCatching { Instant.parse(it) }.getOrNull() },
                signedBy = signedBy
            )
    }

    @Serializable
    private data class SimulationReportInsertDto(
        @SerialName("simulation_group_id") val simulationGroupId: String,
        @SerialName("client_id") val clientId: String,
        @SerialName("trainer_id") val trainerId: String,
        @SerialName("call_id") val callId: String? = null,
        @SerialName("status") val status: String = SimulationReportStatus.DRAFT.name
    )

    @Serializable
    private data class SimulationReportSignDto(
        @SerialName("status") val status: String,
        @SerialName("signed_at") val signedAt: String,
        @SerialName("signed_by") val signedBy: String
    )

    @Serializable
    private data class SimulationPriorityRow(
        @SerialName("id") val id: String,
        @SerialName("report_id") val reportId: String,
        @SerialName("physical_test_id") val physicalTestId: String,
        @SerialName("title") val title: String,
        @SerialName("reason") val reason: String,
        @SerialName("suggested_action") val suggestedAction: String,
        @SerialName("target_value") val targetValue: Double? = null,
        @SerialName("sort_order") val sortOrder: Int,
        @SerialName("converted_training_id") val convertedTrainingId: String? = null
    ) {
        fun toDomain(): SimulationPriority = SimulationPriority(
            id = id,
            reportId = reportId,
            physicalTestId = physicalTestId,
            title = title,
            reason = reason,
            suggestedAction = suggestedAction,
            targetValue = targetValue,
            sortOrder = sortOrder,
            convertedTrainingId = convertedTrainingId
        )
    }

    @Serializable
    private data class SimulationPriorityInsertDto(
        @SerialName("report_id") val reportId: String,
        @SerialName("physical_test_id") val physicalTestId: String,
        @SerialName("title") val title: String,
        @SerialName("reason") val reason: String,
        @SerialName("suggested_action") val suggestedAction: String,
        @SerialName("target_value") val targetValue: Double? = null,
        @SerialName("sort_order") val sortOrder: Int
    )

    @Serializable
    private data class SimulationPriorityConvertedDto(
        @SerialName("converted_training_id") val convertedTrainingId: String
    )
}
