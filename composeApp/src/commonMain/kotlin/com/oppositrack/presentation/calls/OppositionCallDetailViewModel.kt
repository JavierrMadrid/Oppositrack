package com.oppositrack.presentation.calls

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.CallScore
import com.oppositrack.domain.model.OppositionCall
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.ScoreGender
import com.oppositrack.domain.repository.OppositionCallRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.call.GetCallScoringUseCase
import com.oppositrack.domain.usecase.call.SaveCallScoringUseCase
import com.oppositrack.domain.usecase.opposition.GetPhysicalTestsForOppositionUseCase
import kotlinx.datetime.LocalDate

/**
 * ViewModel del detalle de una convocatoria y de su baremo (P-13).
 *
 * El cliente entra en solo lectura; el entrenador que creó la convocatoria
 * puede abrir el editor y reemplazar el baremo completo. La autorización real
 * vive en RLS y en [SaveCallScoringUseCase]; aquí solo se decide qué mostrar.
 */
class OppositionCallDetailViewModel(
    private val callId: String,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val oppositionCallRepository: OppositionCallRepository,
    private val getPhysicalTestsForOppositionUseCase: GetPhysicalTestsForOppositionUseCase,
    private val getCallScoringUseCase: GetCallScoringUseCase,
    private val saveCallScoringUseCase: SaveCallScoringUseCase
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
            OppositionCallDetailEvent.ClearMessages -> updateState {
                copy(feedback = null, actionError = null)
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
                actionError = null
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
                    isOwner = user.isTrainer && call.createdBy == user.id,
                    tests = tests,
                    isLoading = false,
                    error = null
                )
            }

            loadScoring()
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
}

/**
 * State del detalle de una convocatoria (P-13).
 */
data class OppositionCallDetailState(
    val callId: String = "",
    val isLoading: Boolean = true,
    val call: OppositionCall? = null,
    val isTrainer: Boolean = false,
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
    val actionError: String? = null
) : UiState {

    /** Solo el entrenador creador puede editar, y solo con el baremo cargado. */
    val canConfigureScoring: Boolean
        get() = isOwner && call != null && !isLoading && hasLoadedScoring &&
            !isScoringLoading && scoringError == null

    val hasTests: Boolean get() = tests.isNotEmpty()

    /** Baremo guardado agrupado por prueba, para la lectura. */
    val groupedScores: List<CallScoreGroup>
        get() = groupCallScores(tests, scores)
}

/**
 * Eventos del detalle de convocatoria y del editor de baremo.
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
    data object ClearMessages : OppositionCallDetailEvent()
}
