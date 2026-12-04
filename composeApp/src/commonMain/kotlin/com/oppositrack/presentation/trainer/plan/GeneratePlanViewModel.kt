package com.oppositrack.presentation.trainer.plan

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.usecase.plan.GeneratePlanDraftUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE
import com.oppositrack.domain.util.currentWeekStart
import com.oppositrack.domain.util.weekStartOf
import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime

/**
 * P-09 · diálogo "Generar plan" de la ficha del cliente.
 *
 * Recoge las fechas, la duración y las sesiones por semana, enseña un resumen
 * antes de generar y delega en [GeneratePlanDraftUseCase]. El plan nace en
 * DRAFT: publicarlo será P-10.
 *
 * El examen llega precargado con el que el cliente tenga en su perfil, pero se
 * puede cambiar. La duración es automática por defecto (la calcula el caso de
 * uso desde las fechas) y se puede fijar a mano entre 4 y 24 semanas.
 */
class GeneratePlanViewModel(
    private val clientId: String,
    initialExamDate: String? = null,
    private val generatePlanDraftUseCase: GeneratePlanDraftUseCase
) : BaseViewModel<GeneratePlanState, GeneratePlanEvent>() {

    private val start = currentWeekStart()
    private val initialExam = initialExamDate
        ?.takeIf { it.isNotBlank() }
        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    override fun initialState() = GeneratePlanState(
        clientId = clientId,
        examDate = initialExam,
        startDate = start,
        totalWeeks = planWeeksUntil(start, initialExam ?: start) ?: DEFAULT_WEEKS
    )

    override fun onEvent(event: GeneratePlanEvent) {
        when (event) {
            GeneratePlanEvent.OpenExamDatePicker -> updateState {
                copy(showExamDatePicker = true, error = null)
            }
            GeneratePlanEvent.CloseExamDatePicker -> updateState {
                copy(showExamDatePicker = false)
            }
            is GeneratePlanEvent.SelectExamDate -> updateState {
                val today = Clock.System.now().toLocalDateTime(APP_TIME_ZONE).date
                copy(
                    examDate = event.date,
                    showExamDatePicker = false,
                    error = when {
                        event.date < today -> "La fecha de examen ya ha pasado"
                        event.date <= startDate ->
                            "La fecha de examen debe ser posterior al inicio"
                        else -> null
                    }
                )
            }
            GeneratePlanEvent.OpenStartDatePicker -> updateState {
                copy(showStartDatePicker = true, error = null)
            }
            GeneratePlanEvent.CloseStartDatePicker -> updateState {
                copy(showStartDatePicker = false)
            }
            is GeneratePlanEvent.SelectStartDate -> updateState {
                val newStart = weekStartOf(event.date)
                val exam = examDate
                copy(
                    startDate = newStart,
                    showStartDatePicker = false,
                    error = if (exam != null && exam <= newStart) {
                        "La fecha de examen debe ser posterior al inicio"
                    } else {
                        null
                    }
                )
            }
            is GeneratePlanEvent.SetAutoWeeks -> updateState {
                copy(
                    autoWeeks = event.enabled,
                    totalWeeks = if (event.enabled) {
                        totalWeeks
                    } else {
                        computedWeeks ?: DEFAULT_WEEKS
                    },
                    error = null
                )
            }
            is GeneratePlanEvent.ChangeWeeks -> updateState {
                copy(
                    autoWeeks = false,
                    totalWeeks = event.weeks.coerceIn(MIN_WEEKS, MAX_WEEKS),
                    error = null
                )
            }
            is GeneratePlanEvent.ChangeSessionsPerWeek -> updateState {
                copy(
                    sessionsPerWeek = event.sessions.coerceIn(
                        MIN_SESSIONS_PER_WEEK,
                        MAX_SESSIONS_PER_WEEK
                    ),
                    error = null
                )
            }
            GeneratePlanEvent.Submit -> submit()
        }
    }

    /**
     * Valida lo que el caso de uso también valida (fechas y rango) para dar un
     * mensaje inmediato, y deja que el caso de uso decida el resto (cliente
     * ajeno, plan existente, plantillas).
     */
    private fun submit() {
        val current = state.value
        if (current.isGenerating) return

        val examDate = current.examDate
        if (examDate == null) {
            updateState { copy(error = "Elige la fecha de examen para continuar") }
            return
        }

        val today = Clock.System.now().toLocalDateTime(APP_TIME_ZONE).date
        if (examDate < today) {
            updateState { copy(error = "La fecha de examen ya ha pasado") }
            return
        }
        if (examDate <= current.startDate) {
            updateState { copy(error = "La fecha de examen debe ser posterior al inicio") }
            return
        }

        val weeks = current.effectiveWeeks
        if (weeks !in MIN_WEEKS..MAX_WEEKS) {
            updateState {
                copy(error = "El plan debe durar entre $MIN_WEEKS y $MAX_WEEKS semanas")
            }
            return
        }

        updateState { copy(isGenerating = true, error = null) }

        launch {
            when (
                val result = generatePlanDraftUseCase(
                    GeneratePlanDraftUseCase.Params(
                        clientId = clientId,
                        examDate = examDate,
                        startDate = current.startDate,
                        totalWeeks = if (current.autoWeeks) null else weeks,
                        sessionsPerWeek = current.sessionsPerWeek
                    )
                )
            ) {
                is Result.Success -> updateState {
                    copy(isGenerating = false, generatedPlan = result.data, error = null)
                }
                is Result.Error -> updateState {
                    copy(
                        isGenerating = false,
                        error = result.message ?: GENERATE_ERROR
                    )
                }
            }
        }
    }

    companion object {
        const val MIN_WEEKS = 4
        const val MAX_WEEKS = 24
        const val MIN_SESSIONS_PER_WEEK = 1
        const val MAX_SESSIONS_PER_WEEK = 7
        const val DEFAULT_WEEKS = 12

        private const val GENERATE_ERROR =
            "No se pudo generar el plan. Inténtalo de nuevo"
    }
}

/**
 * Estado del diálogo de generación.
 *
 * [computedWeeks] y [effectiveWeeks] alimentan el resumen: la UI no calcula
 * fechas ni duraciones por su cuenta.
 */
data class GeneratePlanState(
    val clientId: String,
    val examDate: LocalDate? = null,
    val startDate: LocalDate = currentWeekStart(),
    val autoWeeks: Boolean = true,
    val totalWeeks: Int = GeneratePlanViewModel.DEFAULT_WEEKS,
    val sessionsPerWeek: Int = 3,
    val isGenerating: Boolean = false,
    val error: String? = null,
    /** Plan recién creado: la pantalla navega al editor al recibirlo. */
    val generatedPlan: TrainingPlan? = null,
    val showExamDatePicker: Boolean = false,
    val showStartDatePicker: Boolean = false
) : UiState {

    /** Semanas que caben hasta el examen, acotadas a 4..24. Null si no hay rango válido. */
    val computedWeeks: Int?
        get() = examDate?.let { planWeeksUntil(startDate, it) }

    val effectiveWeeks: Int
        get() = if (autoWeeks) computedWeeks ?: 0 else totalWeeks

    val endDate: LocalDate?
        get() = effectiveWeeks
            .takeIf { it in GeneratePlanViewModel.MIN_WEEKS..GeneratePlanViewModel.MAX_WEEKS }
            ?.let { planEndDate(startDate, it) }

    val hasValidRange: Boolean
        get() = examDate != null && computedWeeks != null

    val canSubmit: Boolean
        get() = !isGenerating && examDate != null
}

sealed class GeneratePlanEvent : UiEvent {
    data object OpenExamDatePicker : GeneratePlanEvent()
    data object CloseExamDatePicker : GeneratePlanEvent()
    data class SelectExamDate(val date: LocalDate) : GeneratePlanEvent()
    data object OpenStartDatePicker : GeneratePlanEvent()
    data object CloseStartDatePicker : GeneratePlanEvent()
    data class SelectStartDate(val date: LocalDate) : GeneratePlanEvent()
    data class SetAutoWeeks(val enabled: Boolean) : GeneratePlanEvent()
    data class ChangeWeeks(val weeks: Int) : GeneratePlanEvent()
    data class ChangeSessionsPerWeek(val sessions: Int) : GeneratePlanEvent()
    data object Submit : GeneratePlanEvent()
}
