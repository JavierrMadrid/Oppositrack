package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PlanWeek
import com.oppositrack.domain.model.PlanWeekTemplate
import com.oppositrack.domain.model.TrainingBlock
import com.oppositrack.domain.model.TrainingPlan

/**
 * Repositorio del plan de entrenamiento por semanas (P-09).
 *
 * La autorizacion real la impone RLS: el entrenador autor lee y escribe su
 * plan, y el cliente solo puede leerlo cuando esta PUBLISHED (P-10). Las
 * semanas y sus plantillas se autorizan a traves del plan.
 *
 * Un cliente tiene como maximo un plan activo (DRAFT o PUBLISHED). [createDraft]
 * inserta plan, semanas y plantillas en orden; [deleteDraft] solo borra
 * borradores.
 */
interface TrainingPlanRepository {

    /**
     * Plan activo de [clientId] con sus semanas y plantillas ordenadas, o null
     * si el cliente aun no tiene plan. "Activo" excluye ARCHIVED.
     *
     * Lo usan tanto el entrenador (borrador editable) como el cliente
     * (publicado, P-10).
     */
    suspend fun getActivePlan(clientId: String): Result<TrainingPlan?>

    /**
     * Crea un plan completo en DRAFT: cabecera, semanas y plantillas de cada
     * semana, respetando [TrainingPlan.weeks] y [PlanWeek.templates].
     *
     * Los identificadores de plan, semana y plantilla los genera la base; los
     * que traiga el borrador se ignoran. Si algo falla a mitad, se intenta
     * borrar el plan creado para no dejar un borrador parcial.
     */
    suspend fun createDraft(plan: TrainingPlan): Result<TrainingPlan>

    /**
     * Actualiza el bloque, el foco y las notas de una semana. Un valor null en
     * [focus] o [notes] los limpia. Devuelve la semana con sus plantillas.
     */
    suspend fun updateWeek(
        weekId: String,
        block: TrainingBlock,
        focus: String? = null,
        notes: String? = null
    ): Result<PlanWeek>

    /**
     * Reemplaza las plantillas de una semana por [templateIds], en ese orden.
     * Lista vacia deja la semana sin plantillas.
     */
    suspend fun setWeekTemplates(
        weekId: String,
        templateIds: List<String>
    ): Result<List<PlanWeekTemplate>>

    /**
     * Borra un plan en DRAFT. Un plan PUBLISHED o ARCHIVED no se borra por esta
     * via: devuelve error para que la UI explique que primero debe archivarse o
     * despublicarse (P-10).
     */
    suspend fun deleteDraft(planId: String): Result<Unit>

    /**
     * Publica un plan en DRAFT (P-10): cambia el estado a PUBLISHED, refresca
     * updated_at y devuelve el plan completo con semanas, plantillas y
     * [TrainingPlan.trainerName]. Un plan que no existe o que no esta en DRAFT
     * devuelve error; RLS limita el update al entrenador autor.
     */
    suspend fun publish(planId: String): Result<TrainingPlan>

    /**
     * Despublica un plan en PUBLISHED (P-10): vuelve a DRAFT para poder
     * editarlo, refresca updated_at y devuelve el plan completo. Un plan que no
     * existe o que no esta en PUBLISHED devuelve error.
     */
    suspend fun unpublish(planId: String): Result<TrainingPlan>

    /**
     * Plan PUBLISHED de [clientId] con semanas, plantillas y
     * [TrainingPlan.trainerName] resuelto desde profiles (P-10), o null si el
     * cliente no tiene plan publicado. Filtra explicitamente por PUBLISHED: un
     * DRAFT nunca se devuelve aunque la sesion sea el entrenador.
     */
    suspend fun getPublishedPlanForClient(clientId: String): Result<TrainingPlan?>
}
