package com.oppositrack.presentation.calls

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.CallChecklistItem
import com.oppositrack.domain.model.CallScore
import com.oppositrack.domain.model.ChecklistItemProgress
import com.oppositrack.domain.model.ChecklistKind
import com.oppositrack.domain.model.OppositionCall
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.ScoreGender
import com.oppositrack.domain.repository.OppositionCallRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.call.CreateChecklistReminderUseCase
import com.oppositrack.domain.usecase.call.GetCallChecklistUseCase
import com.oppositrack.domain.usecase.call.GetCallScoringUseCase
import com.oppositrack.domain.usecase.call.SaveCallChecklistUseCase
import com.oppositrack.domain.usecase.call.SaveCallScoringUseCase
import com.oppositrack.domain.usecase.call.ToggleChecklistItemUseCase
import com.oppositrack.domain.usecase.opposition.GetPhysicalTestsForOppositionUseCase
import kotlin.time.Clock
import kotlinx.datetime.LocalDate

/**
 * ViewModel del detalle de una convocatoria y de su baremo (P-13).
 *
 * El cliente entra en solo lectura del baremo, marca su checklist de
 * inscripción (P-16) y recibe el recordatorio diario al abrir la pantalla; el
 * entrenador que creó la convocatoria puede abrir los editores y reemplazar el
 * baremo o el checklist completos. La autorización real vive en RLS y en los
 * casos de uso; aquí solo se decide qué mostrar.
 */
class OppositionCallDetailViewModel(
    private val callId: String,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val oppositionCallRepository: OppositionCallRepository,
    private val getPhysicalTestsForOppositionUseCase: GetPhysicalTestsForOppositionUseCase,
    private val getCallScoringUseCase: GetCallScoringUseCase,
    private val saveCallScoringUseCase: SaveCallScoringUseCase,
    private val getCallChecklistUseCase: GetCallChecklistUseCase,
    private val saveCallChecklistUseCase: SaveCallChecklistUseCase,
    private val toggleChecklistItemUseCase: ToggleChecklistItemUseCase,
    private val createChecklistReminderUseCase: CreateChecklistReminderUseCase
) : BaseViewModel<OppositionCallDetailState, OppositionCallDetailEvent>() {

    override fun initialState() = OppositionCallDetailState(callId = callId)

    init {
        load()
    }

    override fun onEvent(event: OppositionCallDetailEvent) {
        when (event) {
            OppositionCallDetailEvent.Reload -> load()
            OppositionCallDetailEvent.RetryScoring -> loadScoring()
            OppositionCallDetailEvent.OpenScoringEditor -> openScoringEditor()
            OppositionCallDetailEvent.CloseScoringEditor -> closeScoringEditor()
            OppositionCallDetailEvent.AddBand -> openBandForm()
            is OppositionCallDetailEvent.EditBand -> editBand(event.index)
            is OppositionCallDetailEvent.DeleteBand -> deleteBand(event.index)
            OppositionCallDetailEvent.CloseBandForm -> updateState { copy(form = null) }
            is OppositionCallDetailEvent.BandTestChanged -> updateBandForm {
                copy(
                    physicalTestId = event.testId,
                    errors = errors.copy(physicalTestId = null, duplicate = null)
                )
            }
            is OppositionCallDetailEvent.BandGenderChanged -> updateBandForm {
                copy(gender = event.gender, errors = errors.copy(duplicate = null))
            }
            is OppositionCallDetailEvent.BandAgeMinChanged -> updateBandForm {
                copy(
                    ageMin = sanitizeIntegerInput(event.value),
                    errors = errors.copy(ageMin = null, ageMax = null, duplicate = null)
                )
            }
            is OppositionCallDetailEvent.BandAgeMaxChanged -> updateBandForm {
                copy(
                    ageMax = sanitizeIntegerInput(event.value),
                    errors = errors.copy(ageMax = null, duplicate = null)
                )
            }
            is OppositionCallDetailEvent.BandCutValueChanged -> updateBandForm {
                copy(
                    cutValue = sanitizeDecimalInput(event.value),
                    errors = errors.copy(cutValue = null)
                )
            }
            is OppositionCallDetailEvent.BandCoefficientChanged -> updateBandForm {
                copy(
                    coefficient = sanitizeDecimalInput(event.value),
                    errors = errors.copy(coefficient = null)
                )
            }
            is OppositionCallDetailEvent.BandMaxPointsChanged -> updateBandForm {
                copy(
                    maxPoints = sanitizeDecimalInput(event.value),
                    errors = errors.copy(maxPoints = null)
                )
            }
            is OppositionCallDetailEvent.BandSourceChanged -> updateBandForm {
                copy(source = event.value.take(MAX_SCORE_SOURCE_LENGTH))
            }
            is OppositionCallDetailEvent.BandSourceDateChanged -> updateBandForm {
                copy(sourceDate = event.date)
            }
            OppositionCallDetailEvent.SaveBand -> saveBand()
            OppositionCallDetailEvent.SaveScoring -> saveScoring()
            OppositionCallDetailEvent.RequestChecklistReminder -> requestChecklistReminder()
            OppositionCallDetailEvent.RetryChecklist -> loadChecklist()
            is OppositionCallDetailEvent.ToggleChecklistItem -> toggleChecklistItem(event.itemId)
            OppositionCallDetailEvent.OpenChecklistEditor -> openChecklistEditor()
            OppositionCallDetailEvent.CloseChecklistEditor -> closeChecklistEditor()
            OppositionCallDetailEvent.AddChecklistItem -> addChecklistItem()
            is OppositionCallDetailEvent.EditChecklistItem -> editChecklistItem(event.index)
            is OppositionCallDetailEvent.DeleteChecklistItem -> deleteChecklistItem(event.index)
            is OppositionCallDetailEvent.MoveChecklistItem -> moveChecklistItem(event.index, event.delta)
            OppositionCallDetailEvent.CloseChecklistForm -> updateState {
                copy(checklistForm = null)
            }
            is OppositionCallDetailEvent.ChecklistTitleChanged -> updateChecklistForm {
                copy(
                    title = event.value.take(MAX_CHECKLIST_TITLE_INPUT),
                    errors = errors.copy(title = null)
                )
            }
            is OppositionCallDetailEvent.ChecklistDescriptionChanged -> updateChecklistForm {
                copy(
                    description = event.value.take(MAX_CHECKLIST_DESCRIPTION_INPUT),
                    errors = errors.copy(description = null)
                )
            }
            is OppositionCallDetailEvent.ChecklistKindChanged -> updateChecklistForm {
                copy(kind = event.kind)
            }
            is OppositionCallDetailEvent.ChecklistDueDateChanged -> updateChecklistForm {
                copy(dueDate = event.date, errors = errors.copy(dueDate = null))
            }
            is OppositionCallDetailEvent.ChecklistRequiredChanged -> updateChecklistForm {
                copy(isRequired = event.isRequired)
            }
            OppositionCallDetailEvent.SaveChecklistItem -> saveChecklistItem()
            OppositionCallDetailEvent.SaveChecklist -> saveChecklist()
            OppositionCallDetailEvent.ClearMessages -> updateState {
                copy(feedback = null, actionError = null, checklistActionError = null)
            }
        }
    }

    // =========================================================================
    // CARGA
    // =========================================================================

    private fun load() {
        updateState {
            copy(
                callId = callId,
                isLoading = true,
                error = null,
                notFound = false,
                testsError = null,
                hasLoadedScoring = false,
                editingScoring = false,
                form = null,
                draftScores = emptyList(),
                saveError = null,
                actionError = null,
                checklist = emptyList(),
                isChecklistLoading = false,
                hasLoadedChecklist = false,
                checklistError = null,
                togglingItemIds = emptySet(),
                checklistActionError = null,
                editingChecklist = false,
                checklistDraft = emptyList(),
                checklistForm = null,
                isSavingChecklist = false,
                checklistSaveError = null
            )
        }

        launch {
            val user = getCurrentUserUseCase().getOrNull()
            if (user == null) {
                updateState {
                    copy(
                        isLoading = false,
                        error = "No hemos podido identificar tu cuenta. Vuelve a iniciar sesión."
                    )
                }
                return@launch
            }

            val call = when (val result = oppositionCallRepository.getCallById(callId)) {
                is Result.Success -> result.data
                is Result.Error -> {
                    updateState {
                        copy(
                            isLoading = false,
                            error = result.message
                                ?: "No hemos podido cargar la convocatoria. Inténtalo de nuevo."
                        )
                    }
                    return@launch
                }
            }

            if (call == null) {
                updateState { copy(isLoading = false, notFound = true) }
                return@launch
            }

            val tests = when (
                val result = getPhysicalTestsForOppositionUseCase(call.oppositionId)
            ) {
                is Result.Success -> result.data
                is Result.Error -> {
                    updateState {
                        copy(
                            testsError = result.message
                                ?: "No hemos podido cargar las pruebas de la oposición."
                        )
                    }
                    emptyList()
                }
            }

            updateState {
                copy(
                    call = call,
                    isTrainer = user.isTrainer,
                    isClient = user.isClient,
                    isOwner = user.isTrainer && call.createdBy == user.id,
                    tests = tests,
                    isLoading = false,
                    error = null
                )
            }

            loadScoring()
            loadChecklist()
        }
    }

    private fun loadScoring() {
        updateState {
            copy(
                isScoringLoading = true,
                scoringError = null,
                hasLoadedScoring = false
            )
        }

        launch {
            val result = getCallScoringUseCase(GetCallScoringUseCase.Params(callId))
            result.handleResult(
                onSuccess = { scores ->
                    updateState {
                        copy(
                            scores = scores,
                            isScoringLoading = false,
                            scoringError = null,
                            hasLoadedScoring = true
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isScoringLoading = false,
                            hasLoadedScoring = true,
                            scoringError = message
                                ?: "No hemos podido cargar el baremo. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    // =========================================================================
    // EDITOR
    // =========================================================================

    private fun openScoringEditor() {
        val state = state.value
        if (!state.canConfigureScoring) return
        updateState {
            copy(
                editingScoring = true,
                draftScores = scores,
                form = null,
                saveError = null,
                actionError = null
            )
        }
    }

    private fun closeScoringEditor() {
        if (state.value.isSaving) return
        updateState {
            copy(
                editingScoring = false,
                draftScores = emptyList(),
                form = null,
                saveError = null
            )
        }
    }

    private fun openBandForm() {
        val state = state.value
        if (!state.editingScoring || !state.hasTests) return
        updateState {
            copy(
                form = emptyScoreBandForm(tests),
                saveError = null
            )
        }
    }

    private fun editBand(index: Int) {
        val state = state.value
        val score = state.draftScores.getOrNull(index) ?: return
        updateState {
            copy(
                form = scoreBandFormFor(score, index),
                saveError = null
            )
        }
    }

    private fun deleteBand(index: Int) {
        updateState {
            if (index !in draftScores.indices) {
                this
            } else {
                copy(
                    draftScores = draftScores.filterIndexed { i, _ -> i != index },
                    form = form?.let { bandForm ->
                        val editing = bandForm.editingIndex
                        when {
                            editing == null -> bandForm
                            editing == index -> null
                            editing > index -> bandForm.copy(editingIndex = editing - 1)
                            else -> bandForm
                        }
                    },
                    saveError = null
                )
            }
        }
    }

    private fun updateBandForm(update: ScoreBandForm.() -> ScoreBandForm) {
        updateState {
            val form = form ?: return@updateState this
            copy(form = form.update())
        }
    }

    private fun saveBand() {
        val state = state.value
        val form = state.form ?: return

        val editingIndex = form.editingIndex
        val otherScores = if (editingIndex == null) {
            state.draftScores
        } else {
            state.draftScores.filterIndexed { index, _ -> index != editingIndex }
        }

        val validation = validateScoreBand(
            form = form,
            otherScores = otherScores,
            tests = state.tests
        )

        if (!validation.isValid) {
            updateState { copy(form = form.copy(errors = validation.errors)) }
            return
        }

        val values = validation.values ?: return
        val existingId = editingIndex
            ?.let { state.draftScores.getOrNull(it)?.id }
            .orEmpty()
        val score = values.toCallScore(callId = callId, id = existingId)

        val updated = state.draftScores.toMutableList()
        if (editingIndex != null && editingIndex in updated.indices) {
            updated[editingIndex] = score
        } else {
            updated.add(score)
        }

        updateState {
            copy(
                draftScores = updated,
                form = null,
                saveError = null
            )
        }
    }

    private fun saveScoring() {
        val state = state.value
        if (state.isSaving || !state.editingScoring) return

        if (!state.isOwner) {
            updateState { copy(saveError = "Solo el entrenador creador puede configurar el baremo") }
            return
        }

        updateState { copy(isSaving = true, saveError = null) }

        launch {
            val result = saveCallScoringUseCase(
                SaveCallScoringUseCase.Params(
                    callId = callId,
                    scores = state.draftScores
                )
            )

            result.handleResult(
                onSuccess = { saved ->
                    updateState {
                        copy(
                            isSaving = false,
                            scores = saved,
                            draftScores = saved,
                            editingScoring = false,
                            form = null,
                            saveError = null,
                            feedback = "Baremo guardado"
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSaving = false,
                            saveError = message
                                ?: "No hemos podido guardar el baremo. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    // =========================================================================
    // CHECKLIST DE INSCRIPCIÓN (P-16)
    // =========================================================================

    private fun loadChecklist() {
        updateState {
            copy(
                isChecklistLoading = true,
                checklistError = null,
                hasLoadedChecklist = false
            )
        }

        launch {
            val result = getCallChecklistUseCase(GetCallChecklistUseCase.Params(callId))
            result.handleResult(
                onSuccess = { progress ->
                    updateState {
                        copy(
                            checklist = progress,
                            isChecklistLoading = false,
                            hasLoadedChecklist = true,
                            checklistError = null
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isChecklistLoading = false,
                            hasLoadedChecklist = true,
                            checklistError = message
                                ?: "No hemos podido cargar el checklist. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    /**
     * Crea el recordatorio diario una sola vez por apertura.
     *
     * Es best-effort: si falla (sin conexión, sin oposición o sin pendientes)
     * no se muestra nada y la pantalla sigue funcionando.
     */
    private fun requestChecklistReminder() {
        if (state.value.reminderRequested) return
        updateState { copy(reminderRequested = true) }

        launch {
            createChecklistReminderUseCase()
        }
    }

    private fun toggleChecklistItem(itemId: String) {
        val state = state.value
        if (itemId.isEmpty() || !state.canToggleChecklist) return
        if (itemId in state.togglingItemIds) return

        val current = state.checklist.firstOrNull { it.item.id == itemId } ?: return
        val done = !current.done

        updateState {
            copy(
                togglingItemIds = togglingItemIds + itemId,
                checklistActionError = null
            )
        }

        launch {
            toggleChecklistItemUseCase(
                ToggleChecklistItemUseCase.Params(itemId = itemId, done = done)
            ).handleResult(
                onSuccess = {
                    updateState {
                        copy(
                            togglingItemIds = togglingItemIds - itemId,
                            checklist = checklist.map { progress ->
                                if (progress.item.id != itemId) {
                                    progress
                                } else {
                                    progress.copy(
                                        done = done,
                                        doneAt = if (done) Clock.System.now() else null
                                    )
                                }
                            }
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            togglingItemIds = togglingItemIds - itemId,
                            checklistActionError = message
                                ?: "No hemos podido actualizar el checklist. " +
                                "Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }

    // =========================================================================
    // EDITOR DEL CHECKLIST
    // =========================================================================

    private fun openChecklistEditor() {
        val state = state.value
        if (!state.canConfigureChecklist) return

        updateState {
            copy(
                editingChecklist = true,
                checklistDraft = checklist.map { it.item },
                checklistForm = null,
                checklistSaveError = null,
                checklistActionError = null
            )
        }
    }

    private fun closeChecklistEditor() {
        if (state.value.isSavingChecklist) return
        updateState {
            copy(
                editingChecklist = false,
                checklistDraft = emptyList(),
                checklistForm = null,
                checklistSaveError = null
            )
        }
    }

    private fun addChecklistItem() {
        val state = state.value
        if (!state.editingChecklist) return
        if (state.checklistDraft.size >= SaveCallChecklistUseCase.MAX_ITEMS) return

        updateState {
            copy(checklistForm = emptyChecklistItemForm(), checklistSaveError = null)
        }
    }

    private fun editChecklistItem(index: Int) {
        val item = state.value.checklistDraft.getOrNull(index) ?: return
        updateState {
            copy(checklistForm = checklistItemFormFor(item, index), checklistSaveError = null)
        }
    }

    private fun deleteChecklistItem(index: Int) {
        updateState {
            if (index !in checklistDraft.indices) {
                this
            } else {
                copy(
                    checklistDraft = checklistDraft.filterIndexed { i, _ -> i != index },
                    checklistForm = checklistForm?.let { form ->
                        val editing = form.editingIndex
                        when {
                            editing == null -> form
                            editing == index -> null
                            editing > index -> form.copy(editingIndex = editing - 1)
                            else -> form
                        }
                    },
                    checklistSaveError = null
                )
            }
        }
    }

    private fun moveChecklistItem(index: Int, delta: Int) {
        updateState {
            val target = index + delta
            if (index !in checklistDraft.indices || target !in checklistDraft.indices) {
                return@updateState this
            }
            val reordered = checklistDraft.toMutableList()
            val moved = reordered.removeAt(index)
            reordered.add(target, moved)
            copy(checklistDraft = reordered, checklistSaveError = null)
        }
    }

    private fun updateChecklistForm(update: ChecklistItemForm.() -> ChecklistItemForm) {
        updateState {
            val form = checklistForm ?: return@updateState this
            copy(checklistForm = form.update())
        }
    }

    private fun saveChecklistItem() {
        val state = state.value
        val form = state.checklistForm ?: return

        val validation = validateChecklistItem(form, state.call?.callDate)
        if (!validation.isValid) {
            updateState { copy(checklistForm = form.copy(errors = validation.errors)) }
            return
        }

        val values = validation.values ?: return
        val editingIndex = form.editingIndex
        val draft = state.checklistDraft.toMutableList()

        // El id se conserva tal cual: un item existente mantiene el suyo para
        // que el diff actualice en vez de borrar, y uno nuevo viaja con id
        // vacío para que el repositorio lo inserte.
        val item = values.toChecklistItem(
            callId = callId,
            id = form.itemId,
            sortOrder = editingIndex ?: draft.size
        )

        if (editingIndex != null && editingIndex in draft.indices) {
            draft[editingIndex] = item
        } else {
            draft.add(item)
        }

        updateState {
            copy(
                checklistDraft = draft.mapIndexed { index, entry ->
                    entry.copy(sortOrder = index)
                },
                checklistForm = null,
                checklistSaveError = null
            )
        }
    }

    private fun saveChecklist() {
        val state = state.value
        if (state.isSavingChecklist || !state.editingChecklist) return

        if (!state.isOwner) {
            updateState {
                copy(checklistSaveError = "Solo el entrenador creador puede configurar el checklist")
            }
            return
        }

        if (state.checklistDraft.size > SaveCallChecklistUseCase.MAX_ITEMS) {
            updateState {
                copy(
                    checklistSaveError = "El checklist no puede superar los " +
                        SaveCallChecklistUseCase.MAX_ITEMS + " items"
                )
            }
            return
        }

        updateState { copy(isSavingChecklist = true, checklistSaveError = null) }

        launch {
            saveCallChecklistUseCase(
                SaveCallChecklistUseCase.Params(
                    callId = callId,
                    items = state.checklistDraft
                )
            ).handleResult(
                onSuccess = { saved ->
                    updateState {
                        val previous = checklist.associateBy { it.item.id }
                        copy(
                            checklist = saved.map { item ->
                                val existing = previous[item.id]
                                ChecklistItemProgress(
                                    item = item,
                                    done = existing?.done ?: false,
                                    doneAt = existing?.doneAt
                                )
                            },
                            hasLoadedChecklist = true,
                            checklistError = null,
                            isSavingChecklist = false,
                            editingChecklist = false,
                            checklistDraft = emptyList(),
                            checklistForm = null,
                            checklistSaveError = null,
                            feedback = "Checklist guardado"
                        )
                    }
                },
                onError = { _, message ->
                    updateState {
                        copy(
                            isSavingChecklist = false,
                            checklistSaveError = message
                                ?: "No hemos podido guardar el checklist. Inténtalo de nuevo."
                        )
                    }
                }
            )
        }
    }
}

/** Límites de entrada del formulario: algo más que la validación para poder
 *  mostrar el error en vez de recortar el texto mientras se escribe. */
private const val MAX_CHECKLIST_TITLE_INPUT = 160
private const val MAX_CHECKLIST_DESCRIPTION_INPUT = 600

/**
 * State del detalle de una convocatoria (P-13) y de su checklist (P-16).
 */
data class OppositionCallDetailState(
    val callId: String = "",
    val isLoading: Boolean = true,
    val call: OppositionCall? = null,
    val isTrainer: Boolean = false,
    val isClient: Boolean = false,
    val isOwner: Boolean = false,
    val tests: List<PhysicalTest> = emptyList(),
    val testsError: String? = null,
    val scores: List<CallScore> = emptyList(),
    val isScoringLoading: Boolean = false,
    val hasLoadedScoring: Boolean = false,
    val scoringError: String? = null,
    val error: String? = null,
    val notFound: Boolean = false,
    val editingScoring: Boolean = false,
    val draftScores: List<CallScore> = emptyList(),
    val form: ScoreBandForm? = null,
    val isSaving: Boolean = false,
    val saveError: String? = null,
    val feedback: String? = null,
    val actionError: String? = null,
    // P-16 · checklist de inscripción
    val checklist: List<ChecklistItemProgress> = emptyList(),
    val isChecklistLoading: Boolean = false,
    val hasLoadedChecklist: Boolean = false,
    val checklistError: String? = null,
    val togglingItemIds: Set<String> = emptySet(),
    val checklistActionError: String? = null,
    val editingChecklist: Boolean = false,
    val checklistDraft: List<CallChecklistItem> = emptyList(),
    val checklistForm: ChecklistItemForm? = null,
    val isSavingChecklist: Boolean = false,
    val checklistSaveError: String? = null,
    val reminderRequested: Boolean = false
) : UiState {

    /** Solo el entrenador creador puede editar, y solo con el baremo cargado. */
    val canConfigureScoring: Boolean
        get() = isOwner && call != null && !isLoading && hasLoadedScoring &&
            !isScoringLoading && scoringError == null

    val hasTests: Boolean get() = tests.isNotEmpty()

    /** Baremo guardado agrupado por prueba, para la lectura. */
    val groupedScores: List<CallScoreGroup>
        get() = groupCallScores(tests, scores)

    /** Items del checklist marcados como hechos por el usuario en sesión. */
    val checklistDoneCount: Int get() = checklist.count { it.done }

    val checklistTotalCount: Int get() = checklist.size

    /** Solo el cliente marca su progreso; el entrenador no puede hacerlo. */
    val canToggleChecklist: Boolean
        get() = isClient && hasLoadedChecklist && !isChecklistLoading &&
            checklistError == null

    /** Solo el entrenador creador edita, y solo con el checklist cargado. */
    val canConfigureChecklist: Boolean
        get() = isOwner && call != null && !isLoading && hasLoadedChecklist &&
            !isChecklistLoading && checklistError == null

    val canAddChecklistItem: Boolean
        get() = checklistDraft.size < SaveCallChecklistUseCase.MAX_ITEMS
}

/**
 * Eventos del detalle de convocatoria, del editor de baremo y del checklist.
 */
sealed class OppositionCallDetailEvent : UiEvent {
    data object Reload : OppositionCallDetailEvent()
    data object RetryScoring : OppositionCallDetailEvent()
    data object OpenScoringEditor : OppositionCallDetailEvent()
    data object CloseScoringEditor : OppositionCallDetailEvent()
    data object AddBand : OppositionCallDetailEvent()
    data class EditBand(val index: Int) : OppositionCallDetailEvent()
    data class DeleteBand(val index: Int) : OppositionCallDetailEvent()
    data object CloseBandForm : OppositionCallDetailEvent()
    data class BandTestChanged(val testId: String) : OppositionCallDetailEvent()
    data class BandGenderChanged(val gender: ScoreGender) : OppositionCallDetailEvent()
    data class BandAgeMinChanged(val value: String) : OppositionCallDetailEvent()
    data class BandAgeMaxChanged(val value: String) : OppositionCallDetailEvent()
    data class BandCutValueChanged(val value: String) : OppositionCallDetailEvent()
    data class BandCoefficientChanged(val value: String) : OppositionCallDetailEvent()
    data class BandMaxPointsChanged(val value: String) : OppositionCallDetailEvent()
    data class BandSourceChanged(val value: String) : OppositionCallDetailEvent()
    data class BandSourceDateChanged(val date: LocalDate?) : OppositionCallDetailEvent()
    data object SaveBand : OppositionCallDetailEvent()
    data object SaveScoring : OppositionCallDetailEvent()

    // P-16 · checklist de inscripción
    data object RequestChecklistReminder : OppositionCallDetailEvent()
    data object RetryChecklist : OppositionCallDetailEvent()
    data class ToggleChecklistItem(val itemId: String) : OppositionCallDetailEvent()
    data object OpenChecklistEditor : OppositionCallDetailEvent()
    data object CloseChecklistEditor : OppositionCallDetailEvent()
    data object AddChecklistItem : OppositionCallDetailEvent()
    data class EditChecklistItem(val index: Int) : OppositionCallDetailEvent()
    data class DeleteChecklistItem(val index: Int) : OppositionCallDetailEvent()
    data class MoveChecklistItem(val index: Int, val delta: Int) : OppositionCallDetailEvent()
    data object CloseChecklistForm : OppositionCallDetailEvent()
    data class ChecklistTitleChanged(val value: String) : OppositionCallDetailEvent()
    data class ChecklistDescriptionChanged(val value: String) : OppositionCallDetailEvent()
    data class ChecklistKindChanged(val kind: ChecklistKind) : OppositionCallDetailEvent()
    data class ChecklistDueDateChanged(val date: LocalDate?) : OppositionCallDetailEvent()
    data class ChecklistRequiredChanged(val isRequired: Boolean) : OppositionCallDetailEvent()
    data object SaveChecklistItem : OppositionCallDetailEvent()
    data object SaveChecklist : OppositionCallDetailEvent()

    data object ClearMessages : OppositionCallDetailEvent()
}
