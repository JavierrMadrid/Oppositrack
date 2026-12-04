package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PlanStatus
import com.oppositrack.domain.model.PlanWeek
import com.oppositrack.domain.model.PlanWeekTemplate
import com.oppositrack.domain.model.TrainingBlock
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.repository.TrainingPlanRepository
import kotlin.time.Clock

/**
 * Fake in-memory de TrainingPlanRepository (P-09).
 *
 * Reproduce el contrato sin red: un plan activo por cliente, generacion de ids
 * al crear, reemplazo de plantillas, borrado solo de borradores, publicacion y
 * despublicacion. La autorizacion de RLS no se simula aqui; los casos de uso
 * validan la sesion y el cliente. [trainerNames] rellena trainerName como lo
 * haria la capa de datos.
 */
class FakeTrainingPlanRepository : TrainingPlanRepository {

    private val plans = mutableListOf<TrainingPlan>()
    private var nextPlanId = 1
    private var nextWeekId = 1
    private var nextTemplateId = 1

    /** Nombres que devolvera la capa de datos al resolver trainerName. */
    val trainerNames = mutableMapOf<String, String>()

    var failGet: Throwable? = null
    var failCreate: Throwable? = null
    var failUpdateWeek: Throwable? = null
    var failSetTemplates: Throwable? = null
    var failDelete: Throwable? = null
    var failPublish: Throwable? = null
    var failUnpublish: Throwable? = null
    var failGetPublished: Throwable? = null

    override suspend fun getActivePlan(clientId: String): Result<TrainingPlan?> {
        failGet?.let {
            return Result.error(it, "Error simulado al cargar el plan")
        }

        val plan = plans
            .filter {
                it.clientId == clientId &&
                    it.status in setOf(PlanStatus.DRAFT, PlanStatus.PUBLISHED)
            }
            .sortedByDescending { it.createdAt }
            .firstOrNull()

        return Result.success(plan?.sorted()?.withTrainerName())
    }

    override suspend fun createDraft(plan: TrainingPlan): Result<TrainingPlan> {
        failCreate?.let {
            return Result.error(it, "Error simulado al crear el plan")
        }

        // El indice unico parcial de la base impide un segundo plan activo.
        val active = plans.firstOrNull {
            it.clientId == plan.clientId &&
                it.status in setOf(PlanStatus.DRAFT, PlanStatus.PUBLISHED)
        }
        if (active != null) {
            return Result.error(
                IllegalStateException("Ya existe un plan activo para este cliente"),
                "Este cliente ya tiene un plan activo"
            )
        }

        val planId = "fake-plan-" + nextPlanId++
        val now = Clock.System.now()
        val weeks = plan.weeks
            .sortedBy { it.weekNumber }
            .map { week ->
                val weekId = "fake-week-" + nextWeekId++
                week.copy(
                    id = weekId,
                    planId = planId,
                    templates = week.templates.mapIndexed { index, template ->
                        template.copy(
                            id = "fake-plan-template-" + nextTemplateId++,
                            planWeekId = weekId,
                            sortOrder = index
                        )
                    }
                )
            }

        val created = plan.copy(
            id = planId,
            status = PlanStatus.DRAFT,
            weeks = weeks,
            createdAt = now,
            updatedAt = now
        )
        plans.add(created)
        return Result.success(created)
    }

    override suspend fun updateWeek(
        weekId: String,
        block: TrainingBlock,
        focus: String?,
        notes: String?
    ): Result<PlanWeek> {
        failUpdateWeek?.let {
            return Result.error(it, "Error simulado al actualizar la semana")
        }

        val planIndex = plans.indexOfFirst { plan -> plan.weeks.any { it.id == weekId } }
        if (planIndex == -1) {
            return Result.error(
                IllegalStateException("Not found"),
                "Semana no encontrada"
            )
        }

        val plan = plans[planIndex]
        val weekIndex = plan.weeks.indexOfFirst { it.id == weekId }
        val updatedWeek = plan.weeks[weekIndex].copy(
            block = block,
            focus = focus,
            notes = notes
        )
        val weeks = plan.weeks.toMutableList()
        weeks[weekIndex] = updatedWeek
        plans[planIndex] = plan.copy(weeks = weeks, updatedAt = Clock.System.now())
        return Result.success(updatedWeek)
    }

    override suspend fun setWeekTemplates(
        weekId: String,
        templateIds: List<String>
    ): Result<List<PlanWeekTemplate>> {
        failSetTemplates?.let {
            return Result.error(it, "Error simulado al actualizar las plantillas")
        }

        val planIndex = plans.indexOfFirst { plan -> plan.weeks.any { it.id == weekId } }
        if (planIndex == -1) {
            return Result.error(
                IllegalStateException("Not found"),
                "Semana no encontrada"
            )
        }

        val plan = plans[planIndex]
        val weekIndex = plan.weeks.indexOfFirst { it.id == weekId }
        val templates = templateIds.mapIndexed { index, templateId ->
            PlanWeekTemplate(
                id = "fake-plan-template-" + nextTemplateId++,
                planWeekId = weekId,
                templateId = templateId,
                sortOrder = index
            )
        }
        val weeks = plan.weeks.toMutableList()
        weeks[weekIndex] = plan.weeks[weekIndex].copy(templates = templates)
        plans[planIndex] = plan.copy(weeks = weeks, updatedAt = Clock.System.now())
        return Result.success(templates)
    }

    override suspend fun deleteDraft(planId: String): Result<Unit> {
        failDelete?.let {
            return Result.error(it, "Error simulado al borrar el plan")
        }

        val plan = plans.firstOrNull { it.id == planId }
            ?: return Result.error(
                IllegalStateException("Not found"),
                "Plan no encontrado"
            )
        if (plan.status != PlanStatus.DRAFT) {
            return Result.error(
                IllegalStateException("El plan no es un borrador"),
                "Solo se puede borrar un borrador"
            )
        }

        plans.remove(plan)
        return Result.success(Unit)
    }

    override suspend fun publish(planId: String): Result<TrainingPlan> {
        failPublish?.let {
            return Result.error(it, "Error simulado al publicar el plan")
        }
        return changeStatus(
            planId = planId,
            from = PlanStatus.DRAFT,
            to = PlanStatus.PUBLISHED,
            invalidStateMessage = "Solo se puede publicar un borrador"
        )
    }

    override suspend fun unpublish(planId: String): Result<TrainingPlan> {
        failUnpublish?.let {
            return Result.error(it, "Error simulado al despublicar el plan")
        }
        return changeStatus(
            planId = planId,
            from = PlanStatus.PUBLISHED,
            to = PlanStatus.DRAFT,
            invalidStateMessage = "Solo se puede despublicar un plan publicado"
        )
    }

    override suspend fun getPublishedPlanForClient(
        clientId: String
    ): Result<TrainingPlan?> {
        failGetPublished?.let {
            return Result.error(it, "Error simulado al cargar el plan publicado")
        }

        // Simula el filtro del repositorio y la RLS: el cliente solo ve
        // PUBLISHED, nunca un DRAFT.
        val plan = plans
            .filter { it.clientId == clientId && it.status == PlanStatus.PUBLISHED }
            .sortedByDescending { it.createdAt }
            .firstOrNull()

        return Result.success(plan?.sorted()?.withTrainerName())
    }

    private fun changeStatus(
        planId: String,
        from: PlanStatus,
        to: PlanStatus,
        invalidStateMessage: String
    ): Result<TrainingPlan> {
        val index = plans.indexOfFirst { it.id == planId }
        if (index == -1) {
            return Result.error(
                IllegalStateException("Not found"),
                "Plan no encontrado"
            )
        }

        val plan = plans[index]
        if (plan.status != from) {
            return Result.error(
                IllegalStateException(invalidStateMessage),
                invalidStateMessage
            )
        }

        val updated = plan.copy(
            status = to,
            updatedAt = Clock.System.now()
        )
        plans[index] = updated
        return Result.success(updated.withTrainerName())
    }

    // =========================================================================
    // HELPERS DE TEST
    // =========================================================================

    private fun TrainingPlan.sorted(): TrainingPlan =
        copy(weeks = weeks.sortedBy { it.weekNumber })

    private fun TrainingPlan.withTrainerName(): TrainingPlan =
        copy(trainerName = trainerNames[trainerId])

    fun seed(plan: TrainingPlan) {
        plans.add(plan)
    }

    fun getAll(): List<TrainingPlan> = plans.toList()

    fun findWeek(weekId: String): PlanWeek? =
        plans.flatMap { it.weeks }.firstOrNull { it.id == weekId }

    fun clear() {
        plans.clear()
        trainerNames.clear()
        nextPlanId = 1
        nextWeekId = 1
        nextTemplateId = 1
        failGet = null
        failCreate = null
        failUpdateWeek = null
        failSetTemplates = null
        failDelete = null
        failPublish = null
        failUnpublish = null
        failGetPublished = null
    }
}
