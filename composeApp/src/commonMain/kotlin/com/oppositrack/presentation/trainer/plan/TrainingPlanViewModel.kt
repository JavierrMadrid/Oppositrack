package com.oppositrack.presentation.trainer.plan

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PlanWeek
import com.oppositrack.domain.model.TrainingBlock
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.model.TrainingTemplate
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.plan.DeletePlanDraftUseCase
import com.oppositrack.domain.usecase.plan.GetActivePlanUseCase
import com.oppositrack.domain.usecase.plan.PublishPlanUseCase
import com.oppositrack.domain.usecase.plan.SetWeekTemplatesUseCase
import com.oppositrack.domain.usecase.plan.UnpublishPlanUseCase
import com.oppositrack.domain.usecase.plan.UpdatePlanWeekUseCase
import com.oppositrack.domain.usecase.template.GetTrainerTemplatesUseCase

/**
 * P-09/P-10 · editor del plan de entrenamiento de un cliente (vista entrenador).
 *
 * Carga el plan activo, las plantillas del entrenador y permite:
 *  - cambiar bloque, foco y notas de cada semana con guardado independiente;
 *  - reemplazar las plantillas de una semana (máximo 7, sin duplicados);
 *  - publicar el borrador para que el cliente lo vea, y despublicarlo para
 *    volver a editarlo (P-10);
 *  - eliminar el borrador con confirmación.
 *
 * Un plan PUBLISHED es de solo lectura en esta pantalla: la UI deshabilita la
 * edición y este ViewModel ignora cualquier intento de guardar o abrir el
 * selector de plantillas, de modo que el cliente nunca ve cambios a medias.
 */
class TrainingPlanViewModel(
    private val clientId: String,
    private val getActivePlanUseCase: GetActivePlanUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getTrainerTemplatesUseCase: GetTrainerTemplatesUseCase,
    private val updatePlanWeekUseCase: UpdatePlanWeekUseCase,
    private val setWeekTemplatesUseCase: SetWeekTemplatesUseCase,
    private val deletePlanDraftUseCase: DeletePlanDraftUseCase,
    // P-10 · publicar deja el plan visible al cliente y lo bloquea para editar
    private val publishPlanUseCase: PublishPlanUseCase,
    private val unpublishPlanUseCase: UnpublishPlanUseCase
) : BaseViewModel<TrainingPlanState, TrainingPlanEvent>() {

    override fun initialState() = TrainingPlanState(clientId = clientId)

    init {
        load()
    }

    override fun onEvent(event: TrainingPlanEvent) {
        when (event) {
            TrainingPlanEvent.Refresh -> load()
            TrainingPlanEvent.RefreshTemplates -> loadTemplates()
            is TrainingPlanEvent.EditFocus -> updateDraft(event.weekId) {
                copy(focus = event.value)
            }
            is TrainingPlanEvent.EditNotes -> updateDraft(event.weekId) {
                copy(notes = event.value)
            }
            is TrainingPlanEvent.SelectBlock -> updateDraft(event.weekId) {
                copy(block = event.block)
            }
            is TrainingPlanEvent.SaveWeek -> saveWeek(event.weekId)
            is TrainingPlanEvent.OpenTemplatePicker -> openTemplatePicker(event.weekId)
            TrainingPlanEvent.DismissTemplatePicker -> {
                if (!state.value.isSavingTemplates) {
                    updateState {
                        copy(
                            pickerWeekId = null,
                            pickerSelection = emptyList(),
                            pickerError = null
                        )
                    }
                }
            }
            is TrainingPlanEvent.ToggleTemplate -> toggleTemplate(event.templateId)
            TrainingPlanEvent.ConfirmTemplates -> confirmTemplates()
            TrainingPlanEvent.RequestDeletePlan -> updateState {
                copy(showDeleteDialog = true, deleteError = null)
            }
            TrainingPlanEvent.DismissDeletePlan -> {
                if (!state.value.isDeleting) {
                    updateState { copy(showDeleteDialog = false) }
                }
            }
            TrainingPlanEvent.ConfirmDeletePlan -> confirmDelete()

            // P-10 · publicar / despublicar con confirmación
            TrainingPlanEvent.RequestPublish -> updateState {
                copy(pendingStatusChange = PlanStatusAction.PUBLISH, statusChangeError = null)
            }
            TrainingPlanEvent.RequestUnpublish -> updateState {
                copy(pendingStatusChange = PlanStatusAction.UNPUBLISH, statusChangeError = null)
            }
            TrainingPlanEvent.DismissStatusChange -> {
                if (!state.value.isChangingStatus) {
                    updateState {
                        copy(pendingStatusChange = null, statusChangeError = null)
                    }
                }
            }
            TrainingPlanEvent.ConfirmStatusChange -> confirmStatusChange()

            TrainingPlanEvent.FeedbackShown -> updateState {
                copy(feedbackMessage = null)
            }
        }
    }

    // =========================================================================
    // CARGA
    // =========================================================================

    private fun load() {
        updateState { copy(isLoading = true, error = null) }

        launch {
            val user = when (val userResult = getCurrentUserUseCase()) {
                is Result.Error -> {
                    updateState {
                        copy(
                            isLoading = false,
                            error = userResult.message ?: LOAD_ERROR
                        )
                    }
                    return@launch
                }
                is Result.Success -> userResult.data
            }

            if (user == null) {
                updateState { copy(isLoading = false, error = SESSION_ERROR) }
                return@launch
            }

            when (val planResult = getActivePlanUseCase(GetActivePlanUseCase.Params(clientId))) {
                is Result.Error -> updateState {
                    copy(
                        isLoading = false,
                        error = planResult.message ?: LOAD_ERROR
                    )
                }

                is Result.Success -> {
                    val plan = planResult.data
                    val drafts = plan?.weeks.orEmpty()
                        .associate { week -> week.id to PlanWeekDraft.from(week) }

                    updateState {
                        copy(
                            plan = plan,
                            weekDrafts = drafts,
                            isLoading = false,
                            error = null,
                            savingWeekIds = emptySet(),
                            weekErrors = emptyMap(),
                            // Se marca ya para que la UI no confunda "plan
                            // cargado" con "plantillas cargadas".
                            isLoadingTemplates = plan != null
                        )
                    }

                    if (plan != null) {
                        loadTemplates(trainerId = user.id)
                    }
                }
            }
        }
    }

    /**
     * Las plantillas del entrenador alimentan el selector. Un fallo aquí no
     * oculta el plan: se puede seguir editando bloques y textos, y el selector
     * ofrece reintentar.
     */
    private fun loadTemplates(trainerId: String? = null) {
        val resolvedTrainerId = trainerId ?: run {
            val plan = state.value.plan
            if (plan != null) plan.trainerId else null
        } ?: return

        updateState { copy(isLoadingTemplates = true, templatesError = null) }

        launch {
            when (val result = getTrainerTemplatesUseCase(resolvedTrainerId)) {
                is Result.Success -> updateState {
                    copy(templates = result.data, isLoadingTemplates = false, templatesError = null)
                }
                is Result.Error -> updateState {
                    copy(
                        isLoadingTemplates = false,
                        templatesError = result.message ?: TEMPLATES_ERROR
                    )
                }
            }
        }
    }

    // =========================================================================
    // EDICIÓN SEMANAL
    // =========================================================================

    private fun updateDraft(weekId: String, transform: PlanWeekDraft.() -> PlanWeekDraft) {
        // Un plan publicado no se edita hasta despublicarlo (P-10).
        if (state.value.isReadOnly) return
        val draft = state.value.weekDrafts[weekId] ?: return
        updateState {
            copy(
                weekDrafts = weekDrafts + (weekId to draft.transform()),
                weekErrors = weekErrors - weekId
            )
        }
    }

    private fun saveWeek(weekId: String) {
        val current = state.value
        if (current.isReadOnly) return
        if (weekId in current.savingWeekIds) return

        val week = current.plan?.weeks?.firstOrNull { it.id == weekId } ?: return
        val draft = current.weekDrafts[weekId] ?: return

        updateState {
            copy(
                savingWeekIds = savingWeekIds + weekId,
                weekErrors = weekErrors - weekId
            )
        }

        launch {
            when (
                val result = updatePlanWeekUseCase(
                    UpdatePlanWeekUseCase.Params(
                        weekId = weekId,
                        block = draft.block,
                        focus = draft.focus,
                        notes = draft.notes
                    )
                )
            ) {
                is Result.Success -> {
                    val updated = result.data
                    updateState {
                        val plan = plan
                        copy(
                            plan = plan?.replaceWeek(updated),
                            weekDrafts = weekDrafts + (
                                weekId to PlanWeekDraft.from(updated)
                                ),
                            savingWeekIds = savingWeekIds - weekId,
                            weekErrors = weekErrors - weekId,
                            feedbackMessage = "Semana ${week.weekNumber} guardada"
                        )
                    }
                }

                is Result.Error -> updateState {
                    copy(
                        savingWeekIds = savingWeekIds - weekId,
                        weekErrors = weekErrors + (
                            weekId to (result.message ?: SAVE_WEEK_ERROR)
                            )
                    )
                }
            }
        }
    }

    // =========================================================================
    // PLANTILLAS DE LA SEMANA
    // =========================================================================

    private fun openTemplatePicker(weekId: String) {
        if (state.value.isReadOnly) return
        val week = state.value.plan?.weeks?.firstOrNull { it.id == weekId } ?: return

        updateState {
            copy(
                pickerWeekId = weekId,
                pickerSelection = week.templates.mapNotNull { it.templateId },
                pickerError = null
            )
        }

        if (state.value.templates.isEmpty() &&
            state.value.templatesError == null &&
            !state.value.isLoadingTemplates
        ) {
            loadTemplates(trainerId = state.value.plan?.trainerId)
        }
    }

    private fun toggleTemplate(templateId: String) {
        val current = state.value
        if (current.isSavingTemplates) return

        if (templateId in current.pickerSelection) {
            updateState {
                copy(
                    pickerSelection = pickerSelection - templateId,
                    pickerError = null
                )
            }
            return
        }

        if (current.pickerSelection.size >= SetWeekTemplatesUseCase.MAX_TEMPLATES_PER_WEEK) {
            updateState {
                copy(
                    pickerError = "Puedes elegir como máximo " +
                        "${SetWeekTemplatesUseCase.MAX_TEMPLATES_PER_WEEK} plantillas por semana"
                )
            }
            return
        }

        updateState {
            copy(pickerSelection = pickerSelection + templateId, pickerError = null)
        }
    }

    private fun confirmTemplates() {
        val current = state.value
        if (current.isReadOnly) return
        val weekId = current.pickerWeekId ?: return
        val week = current.plan?.weeks?.firstOrNull { it.id == weekId } ?: return
        if (current.isSavingTemplates) return

        updateState { copy(isSavingTemplates = true, pickerError = null) }

        launch {
            when (
                val result = setWeekTemplatesUseCase(
                    SetWeekTemplatesUseCase.Params(
                        weekId = weekId,
                        templateIds = current.pickerSelection
                    )
                )
            ) {
                is Result.Success -> {
                    val templates = result.data
                    updateState {
                        val plan = plan
                        copy(
                            plan = plan?.replaceWeek(
                                week.copy(templates = templates)
                            ),
                            isSavingTemplates = false,
                            pickerWeekId = null,
                            pickerSelection = emptyList(),
                            pickerError = null,
                            feedbackMessage =
                                "Plantillas de la semana ${week.weekNumber} actualizadas"
                        )
                    }
                }

                is Result.Error -> updateState {
                    copy(
                        isSavingTemplates = false,
                        pickerError = result.message ?: SAVE_TEMPLATES_ERROR
                    )
                }
            }
        }
    }

    // =========================================================================
    // BORRADO
    // =========================================================================

    private fun confirmDelete() {
        val plan = state.value.plan ?: return
        if (state.value.isDeleting) return

        updateState { copy(isDeleting = true, deleteError = null) }

        launch {
            when (val result = deletePlanDraftUseCase(
                DeletePlanDraftUseCase.Params(planId = plan.id)
            )) {
                is Result.Success -> updateState {
                    copy(
                        isDeleting = false,
                        showDeleteDialog = false,
                        plan = null,
                        weekDrafts = emptyMap(),
                        planDeleted = true
                    )
                }

                is Result.Error -> updateState {
                    copy(
                        isDeleting = false,
                        deleteError = result.message ?: DELETE_ERROR
                    )
                }
            }
        }
    }

    // =========================================================================
    // P-10 · PUBLICAR / DESPUBLICAR
    // =========================================================================

    /**
     * Aplica el cambio de estado pendiente. El plan que devuelve el caso de uso
     * ya trae semanas, plantillas y trainerName resueltos, así que se sustituye
     * entero y no hace falta recargar. Un error mantiene el diálogo abierto
     * para que el entrenador pueda reintentar sin perder el contexto.
     */
    private fun confirmStatusChange() {
        val current = state.value
        val plan = current.plan ?: return
        val target = current.pendingStatusChange ?: return
        if (current.isChangingStatus) return

        updateState { copy(isChangingStatus = true, statusChangeError = null) }

        launch {
            val result = when (target) {
                PlanStatusAction.PUBLISH ->
                    publishPlanUseCase(PublishPlanUseCase.Params(planId = plan.id))
                PlanStatusAction.UNPUBLISH ->
                    unpublishPlanUseCase(UnpublishPlanUseCase.Params(planId = plan.id))
            }

            when (result) {
                is Result.Success -> {
                    val updated = result.data
                    updateState {
                        copy(
                            plan = updated,
                            weekDrafts = updated.weeks.associate { week ->
                                week.id to PlanWeekDraft.from(week)
                            },
                            isChangingStatus = false,
                            pendingStatusChange = null,
                            statusChangeError = null,
                            feedbackMessage = when (target) {
                                PlanStatusAction.PUBLISH ->
                                    "Plan publicado. El cliente ya puede verlo"
                                PlanStatusAction.UNPUBLISH ->
                                    "Plan despublicado. Vuelve a ser un borrador"
                            }
                        )
                    }
                }

                is Result.Error -> updateState {
                    copy(
                        isChangingStatus = false,
                        statusChangeError = result.message ?: STATUS_CHANGE_ERROR
                    )
                }
            }
        }
    }

    private fun TrainingPlan.replaceWeek(week: PlanWeek): TrainingPlan =
        copy(weeks = weeks.map { if (it.id == week.id) week else it })

    private companion object {
        const val LOAD_ERROR = "No se pudo cargar el plan. Inténtalo de nuevo"
        const val SESSION_ERROR = "No se pudo cargar el plan: inicia sesión de nuevo"
        const val TEMPLATES_ERROR = "No se pudieron cargar tus plantillas"
        const val SAVE_WEEK_ERROR = "No se pudo guardar la semana. Inténtalo de nuevo"
        const val SAVE_TEMPLATES_ERROR =
            "No se pudieron guardar las plantillas. Inténtalo de nuevo"
        const val DELETE_ERROR = "No se pudo eliminar el borrador. Inténtalo de nuevo"
        const val STATUS_CHANGE_ERROR =
            "No se pudo cambiar el estado del plan. Inténtalo de nuevo"
    }
}

/** Borrador editable de una semana, independiente de lo guardado en el plan. */
data class PlanWeekDraft(
    val block: TrainingBlock,
    val focus: String = "",
    val notes: String = ""
) {
    companion object {
        fun from(week: PlanWeek): PlanWeekDraft = PlanWeekDraft(
            block = week.block,
            focus = week.focus.orEmpty(),
            notes = week.notes.orEmpty()
        )
    }
}

data class TrainingPlanState(
    val clientId: String,
    val plan: TrainingPlan? = null,
    val templates: List<TrainingTemplate> = emptyList(),
    val weekDrafts: Map<String, PlanWeekDraft> = emptyMap(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val savingWeekIds: Set<String> = emptySet(),
    val weekErrors: Map<String, String> = emptyMap(),
    val isLoadingTemplates: Boolean = false,
    val templatesError: String? = null,
    val pickerWeekId: String? = null,
    val pickerSelection: List<String> = emptyList(),
    val isSavingTemplates: Boolean = false,
    val pickerError: String? = null,
    val showDeleteDialog: Boolean = false,
    val isDeleting: Boolean = false,
    val deleteError: String? = null,
    /** Plan eliminado: la pantalla vuelve a la ficha del cliente. */
    val planDeleted: Boolean = false,
    // P-10 · cambio de estado del plan (publicar / despublicar)
    val pendingStatusChange: PlanStatusAction? = null,
    val isChangingStatus: Boolean = false,
    val statusChangeError: String? = null,
    val feedbackMessage: String? = null
) : UiState {

    val isDraft: Boolean get() = plan?.isDraft == true

    val isPublished: Boolean get() = plan?.isPublished == true

    /** Un plan publicado es de solo lectura hasta despublicarlo. */
    val isReadOnly: Boolean get() = isPublished

    val pickerWeek: PlanWeek?
        get() = plan?.weeks?.firstOrNull { it.id == pickerWeekId }

    fun draftFor(weekId: String): PlanWeekDraft? = weekDrafts[weekId]

    fun isWeekDirty(week: PlanWeek): Boolean {
        val draft = weekDrafts[week.id] ?: return false
        return draft.block != week.block ||
            draft.focus != week.focus.orEmpty() ||
            draft.notes != week.notes.orEmpty()
    }

    fun templateName(templateId: String?): String? =
        templateId?.let { id -> templates.firstOrNull { it.id == id }?.name }

    val pickerSelectionCount: Int get() = pickerSelection.size
}

/** Acción de estado pendiente de confirmación (P-10). */
enum class PlanStatusAction(val title: String, val confirmLabel: String) {
    PUBLISH("Publicar plan", "Publicar"),
    UNPUBLISH("Despublicar plan", "Despublicar")
}

sealed class TrainingPlanEvent : UiEvent {
    data object Refresh : TrainingPlanEvent()
    data object RefreshTemplates : TrainingPlanEvent()
    data class EditFocus(val weekId: String, val value: String) : TrainingPlanEvent()
    data class EditNotes(val weekId: String, val value: String) : TrainingPlanEvent()
    data class SelectBlock(val weekId: String, val block: TrainingBlock) : TrainingPlanEvent()
    data class SaveWeek(val weekId: String) : TrainingPlanEvent()
    data class OpenTemplatePicker(val weekId: String) : TrainingPlanEvent()
    data object DismissTemplatePicker : TrainingPlanEvent()
    data class ToggleTemplate(val templateId: String) : TrainingPlanEvent()
    data object ConfirmTemplates : TrainingPlanEvent()
    data object RequestDeletePlan : TrainingPlanEvent()
    data object DismissDeletePlan : TrainingPlanEvent()
    data object ConfirmDeletePlan : TrainingPlanEvent()

    // P-10 · publicar / despublicar
    data object RequestPublish : TrainingPlanEvent()
    data object RequestUnpublish : TrainingPlanEvent()
    data object DismissStatusChange : TrainingPlanEvent()
    data object ConfirmStatusChange : TrainingPlanEvent()

    data object FeedbackShown : TrainingPlanEvent()
}
