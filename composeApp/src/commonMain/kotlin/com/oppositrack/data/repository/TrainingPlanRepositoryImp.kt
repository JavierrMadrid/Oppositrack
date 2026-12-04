package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PlanStatus
import com.oppositrack.domain.model.PlanWeek
import com.oppositrack.domain.model.PlanWeekTemplate
import com.oppositrack.domain.model.TrainingBlock
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.repository.TrainingPlanRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Implementacion Supabase (PostgREST) del plan de entrenamiento por semanas
 * (P-09).
 *
 * Tablas:
 *   - public.training_plans (cabecera y estado DRAFT/PUBLISHED/ARCHIVED)
 *   - public.plan_weeks (semanas y bloque de periodizacion)
 *   - public.plan_week_templates (plantillas de sesion por semana, en orden)
 *
 * RLS autoriza de verdad:
 *   - el entrenador autor lee y escribe su plan;
 *   - el cliente solo lee cuando el plan esta PUBLISHED (P-10);
 *   - semanas y plantillas se autorizan a traves del plan.
 *
 * createDraft no usa transaccion: inserta cabecera, semanas y plantillas y, si
 * falla un paso, intenta borrar la cabecera para que el cascade no deje un
 * borrador a medias.
 */
class TrainingPlanRepositoryImp : TrainingPlanRepository {

    private val postgrest = SupabaseClientProvider.client.postgrest

    override suspend fun getActivePlan(clientId: String): Result<TrainingPlan?> {
        return try {
            // El indice unico parcial garantiza como maximo un plan activo.
            val planRow = postgrest
                .from(PLANS_TABLE)
                .select {
                    filter {
                        eq("client_id", clientId)
                        isIn("status", ACTIVE_STATUSES)
                    }
                }
                .decodeSingleOrNull<TrainingPlanRow>()

            if (planRow == null) {
                Result.success(null)
            } else {
                Result.success(loadPlan(planRow))
            }
        } catch (e: Exception) {
            Result.error(e, "Error al cargar el plan de entrenamiento")
        }
    }

    override suspend fun createDraft(plan: TrainingPlan): Result<TrainingPlan> {
        var createdPlanId: String? = null
        return try {
            val planRow = postgrest
                .from(PLANS_TABLE)
                .insert(
                    TrainingPlanInsertDto(
                        clientId = plan.clientId,
                        trainerId = plan.trainerId,
                        name = plan.name,
                        examDate = plan.examDate.toString(),
                        startDate = plan.startDate.toString(),
                        totalWeeks = plan.totalWeeks,
                        // Un plan generado nace siempre en borrador.
                        status = PlanStatus.DRAFT.name
                    )
                ) {
                    select()
                }
                .decodeSingle<TrainingPlanRow>()
            createdPlanId = planRow.id

            val weeks = plan.weeks.sortedBy { it.weekNumber }
            val weekRows = if (weeks.isEmpty()) {
                emptyList()
            } else {
                postgrest
                    .from(WEEKS_TABLE)
                    .insert(
                        weeks.map { week ->
                            PlanWeekInsertDto(
                                planId = planRow.id,
                                weekNumber = week.weekNumber,
                                weekStart = week.weekStart.toString(),
                                blockType = week.block.name,
                                focus = week.focus,
                                notes = week.notes
                            )
                        }
                    ) {
                        select()
                    }
                    .decodeList<PlanWeekRow>()
            }

            val weekIdByNumber = weekRows.associate { it.weekNumber to it.id }
            val templateInserts = weeks.flatMap { week ->
                val weekId = weekIdByNumber[week.weekNumber] ?: return@flatMap emptyList()
                week.templates.mapIndexed { index, template ->
                    PlanWeekTemplateInsertDto(
                        planWeekId = weekId,
                        templateId = template.templateId,
                        sortOrder = index
                    )
                }
            }

            val templateRows = if (templateInserts.isEmpty()) {
                emptyList()
            } else {
                postgrest
                    .from(TEMPLATES_TABLE)
                    .insert(templateInserts) {
                        select()
                    }
                    .decodeList<PlanWeekTemplateRow>()
            }

            Result.success(assemble(planRow, weekRows, templateRows))
        } catch (e: Exception) {
            // Limpieza best-effort: el cascade borra semanas y plantillas.
            createdPlanId?.let { planId ->
                runCatching {
                    postgrest.from(PLANS_TABLE).delete { filter { eq("id", planId) } }
                }
            }
            Result.error(e, "Error al crear el borrador del plan")
        }
    }

    override suspend fun updateWeek(
        weekId: String,
        block: TrainingBlock,
        focus: String?,
        notes: String?
    ): Result<PlanWeek> {
        return try {
            // focus y notes se envian siempre, incluidos null, para que el
            // entrenador pueda vaciarlos. updated_at lo refresca el trigger.
            val row = postgrest
                .from(WEEKS_TABLE)
                .update(
                    PlanWeekUpdateDto(
                        blockType = block.name,
                        focus = focus,
                        notes = notes
                    )
                ) {
                    filter { eq("id", weekId) }
                    select()
                }
                .decodeSingle<PlanWeekRow>()

            val templates = loadTemplatesForWeeks(listOf(weekId))[weekId].orEmpty()
            Result.success(row.toDomain(templates))
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar la semana del plan")
        }
    }

    override suspend fun setWeekTemplates(
        weekId: String,
        templateIds: List<String>
    ): Result<List<PlanWeekTemplate>> {
        return try {
            postgrest
                .from(TEMPLATES_TABLE)
                .delete { filter { eq("plan_week_id", weekId) } }

            if (templateIds.isEmpty()) {
                Result.success(emptyList())
            } else {
                val rows = postgrest
                    .from(TEMPLATES_TABLE)
                    .insert(
                        templateIds.mapIndexed { index, templateId ->
                            PlanWeekTemplateInsertDto(
                                planWeekId = weekId,
                                templateId = templateId,
                                sortOrder = index
                            )
                        }
                    ) {
                        select()
                    }
                    .decodeList<PlanWeekTemplateRow>()

                Result.success(
                    rows.sortedBy { it.sortOrder }.map { it.toDomain() }
                )
            }
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar las plantillas de la semana")
        }
    }

    override suspend fun deleteDraft(planId: String): Result<Unit> {
        return try {
            val existing = postgrest
                .from(PLANS_TABLE)
                .select {
                    filter { eq("id", planId) }
                }
                .decodeSingleOrNull<TrainingPlanStatusRow>()

            when {
                existing == null -> Result.error(
                    IllegalStateException("Plan no encontrado"),
                    "Plan no encontrado"
                )

                existing.status != PlanStatus.DRAFT.name -> Result.error(
                    IllegalStateException("El plan no es un borrador"),
                    "Solo se puede borrar un borrador"
                )

                else -> {
                    postgrest
                        .from(PLANS_TABLE)
                        .delete { filter { eq("id", planId) } }
                    Result.success(Unit)
                }
            }
        } catch (e: Exception) {
            Result.error(e, "Error al borrar el borrador del plan")
        }
    }

    // =========================================================================
    // INTERNOS
    // =========================================================================

    private suspend fun loadPlan(planRow: TrainingPlanRow): TrainingPlan {
        val weekRows = postgrest
            .from(WEEKS_TABLE)
            .select {
                filter { eq("plan_id", planRow.id) }
                order("week_number", Order.ASCENDING)
            }
            .decodeList<PlanWeekRow>()

        val weekIds = weekRows.map { it.id }
        val templatesByWeek = loadTemplatesForWeeks(weekIds)
        val weeks = weekRows
            .sortedBy { it.weekNumber }
            .map { row -> row.toDomain(templatesByWeek[row.id].orEmpty()) }
        return planRow.toDomain(weeks)
    }

    /**
     * Plantillas de varias semanas en una sola consulta. Un fallo no oculta el
     * plan: se devuelven semanas sin plantillas para que el entrenador pueda
     * reasignarlas.
     */
    private suspend fun loadTemplatesForWeeks(
        weekIds: List<String>
    ): Map<String, List<PlanWeekTemplate>> {
        if (weekIds.isEmpty()) return emptyMap()
        return try {
            postgrest
                .from(TEMPLATES_TABLE)
                .select {
                    filter { isIn("plan_week_id", weekIds) }
                    order("sort_order", Order.ASCENDING)
                }
                .decodeList<PlanWeekTemplateRow>()
                .groupBy { it.planWeekId }
                .mapValues { (_, rows) ->
                    rows.sortedBy { it.sortOrder }.map { it.toDomain() }
                }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun assemble(
        planRow: TrainingPlanRow,
        weekRows: List<PlanWeekRow>,
        templateRows: List<PlanWeekTemplateRow>
    ): TrainingPlan {
        val templatesByWeek = templateRows
            .groupBy { it.planWeekId }
            .mapValues { (_, rows) ->
                rows.sortedBy { it.sortOrder }.map { it.toDomain() }
            }

        val weeks = weekRows
            .sortedBy { it.weekNumber }
            .map { row -> row.toDomain(templatesByWeek[row.id].orEmpty()) }

        return planRow.toDomain(weeks)
    }

    private companion object {
        const val PLANS_TABLE = "training_plans"
        const val WEEKS_TABLE = "plan_weeks"
        const val TEMPLATES_TABLE = "plan_week_templates"

        val ACTIVE_STATUSES = listOf(PlanStatus.DRAFT.name, PlanStatus.PUBLISHED.name)
    }

    // =========================================================================
    // DTOs (solo capa de datos)
    // =========================================================================

    @Serializable
    private data class TrainingPlanRow(
        @SerialName("id") val id: String,
        @SerialName("client_id") val clientId: String,
        @SerialName("trainer_id") val trainerId: String,
        @SerialName("name") val name: String,
        @SerialName("exam_date") val examDate: String,
        @SerialName("start_date") val startDate: String,
        @SerialName("total_weeks") val totalWeeks: Int,
        @SerialName("status") val status: String,
        @SerialName("created_at") val createdAt: String,
        @SerialName("updated_at") val updatedAt: String
    ) {
        fun toDomain(weeks: List<PlanWeek>): TrainingPlan = TrainingPlan(
            id = id,
            clientId = clientId,
            trainerId = trainerId,
            name = name,
            examDate = LocalDate.parse(examDate),
            startDate = LocalDate.parse(startDate),
            totalWeeks = totalWeeks,
            status = PlanStatus.entries.first { it.name == status },
            weeks = weeks,
            createdAt = Instant.parse(createdAt),
            updatedAt = Instant.parse(updatedAt)
        )
    }

    @Serializable
    private data class TrainingPlanInsertDto(
        @SerialName("client_id") val clientId: String,
        @SerialName("trainer_id") val trainerId: String,
        @SerialName("name") val name: String,
        @SerialName("exam_date") val examDate: String,
        @SerialName("start_date") val startDate: String,
        @SerialName("total_weeks") val totalWeeks: Int,
        @SerialName("status") val status: String
    )

    @Serializable
    private data class TrainingPlanStatusRow(
        @SerialName("id") val id: String,
        @SerialName("status") val status: String
    )

    @Serializable
    private data class PlanWeekRow(
        @SerialName("id") val id: String,
        @SerialName("plan_id") val planId: String,
        @SerialName("week_number") val weekNumber: Int,
        @SerialName("week_start") val weekStart: String,
        @SerialName("block_type") val blockType: String,
        @SerialName("focus") val focus: String? = null,
        @SerialName("notes") val notes: String? = null
    ) {
        fun toDomain(templates: List<PlanWeekTemplate>): PlanWeek = PlanWeek(
            id = id,
            planId = planId,
            weekNumber = weekNumber,
            weekStart = LocalDate.parse(weekStart),
            block = TrainingBlock.entries.first { it.name == blockType },
            focus = focus,
            notes = notes,
            templates = templates
        )
    }

    @Serializable
    private data class PlanWeekInsertDto(
        @SerialName("plan_id") val planId: String,
        @SerialName("week_number") val weekNumber: Int,
        @SerialName("week_start") val weekStart: String,
        @SerialName("block_type") val blockType: String,
        // Sin defaults a proposito: se envia null explicito en el insert.
        @SerialName("focus") val focus: String?,
        @SerialName("notes") val notes: String?
    )

    @Serializable
    private data class PlanWeekUpdateDto(
        @SerialName("block_type") val blockType: String,
        @SerialName("focus") val focus: String?,
        @SerialName("notes") val notes: String?
    )

    @Serializable
    private data class PlanWeekTemplateRow(
        @SerialName("id") val id: String,
        @SerialName("plan_week_id") val planWeekId: String,
        @SerialName("template_id") val templateId: String? = null,
        @SerialName("sort_order") val sortOrder: Int
    ) {
        fun toDomain(): PlanWeekTemplate = PlanWeekTemplate(
            id = id,
            planWeekId = planWeekId,
            templateId = templateId,
            sortOrder = sortOrder
        )
    }

    @Serializable
    private data class PlanWeekTemplateInsertDto(
        @SerialName("plan_week_id") val planWeekId: String,
        // Se envia null explicito si la plantilla desaparecio.
        @SerialName("template_id") val templateId: String?,
        @SerialName("sort_order") val sortOrder: Int
    )
}
