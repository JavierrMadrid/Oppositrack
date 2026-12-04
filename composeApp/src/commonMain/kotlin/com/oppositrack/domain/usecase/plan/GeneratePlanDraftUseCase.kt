package com.oppositrack.domain.usecase.plan

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PlanStatus
import com.oppositrack.domain.model.PlanWeek
import com.oppositrack.domain.model.PlanWeekTemplate
import com.oppositrack.domain.model.TrainingBlock
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.domain.model.TrainingTemplate
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.repository.TrainingPlanRepository
import com.oppositrack.domain.repository.TrainingTemplateRepository
import com.oppositrack.domain.repository.UserRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE
import com.oppositrack.domain.util.currentWeekStart
import com.oppositrack.domain.util.weekStartOf
import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime

/**
 * Genera un borrador de plan inverso desde la fecha de examen (P-09).
 *
 * Reglas:
 *   - el entrenador se resuelve con la sesion; el cliente debe ser suyo
 *     (entrenador personal o de alguno de sus grupos);
 *   - la fecha de examen no puede haber pasado y debe ser posterior al inicio;
 *   - la duracion es 4..24 semanas. Si no se indica, se calcula
 *     ceil(dias / 7) y se clampa a ese rango;
 *   - la semana que contiene el examen es EXAM y la inmediatamente anterior
 *     es TAPER. El resto se reparte 40% BASE, 30% BUILD, 20% PEAK y 10% TAPER
 *     (minimo una semana de TAPER);
 *   - cada semana recibe [Params.sessionsPerWeek] plantillas ciclando la lista
 *     del entrenador. Sin plantillas la semana queda vacia y el plan se crea
 *     igualmente;
 *   - el plan nace en DRAFT: no se publica solo.
 */
class GeneratePlanDraftUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val trainingPlanRepository: TrainingPlanRepository,
    private val trainingTemplateRepository: TrainingTemplateRepository,
    private val userRepository: UserRepository,
    private val groupRepository: GroupRepository
) : ParamsUseCase<GeneratePlanDraftUseCase.Params, TrainingPlan>() {

    data class Params(
        val clientId: String,
        val examDate: LocalDate,
        val startDate: LocalDate = currentWeekStart(),
        val totalWeeks: Int? = null,
        val sessionsPerWeek: Int = 3
    )

    override suspend fun execute(params: Params): Result<TrainingPlan> {
        val clientId = params.clientId.trim()
        if (clientId.isEmpty()) {
            return invalid("Cliente no válido")
        }
        if (params.sessionsPerWeek !in 1..MAX_SESSIONS_PER_WEEK) {
            return invalid(
                "Las sesiones por semana deben estar entre 1 y $MAX_SESSIONS_PER_WEEK"
            )
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo generar el plan: inicia sesión de nuevo"
            )
        } ?: return invalid("No se pudo generar el plan: inicia sesión de nuevo")

        if (!user.isTrainer) {
            return invalid("Solo un entrenador puede generar un plan")
        }
        if (user.id == clientId) {
            return invalid("No puedes generar un plan para ti mismo")
        }

        val startDate = weekStartOf(params.startDate)
        val examDate = params.examDate
        val today = Clock.System.now().toLocalDateTime(APP_TIME_ZONE).date

        if (examDate < today) {
            return invalid("La fecha de examen ya ha pasado")
        }
        if (examDate <= startDate) {
            return invalid("La fecha de examen debe ser posterior al inicio del plan")
        }

        val totalWeeks = params.totalWeeks ?: run {
            val days = examDate.toEpochDays() - startDate.toEpochDays()
            val computed = ((days + 6) / 7).toInt()
            computed.coerceIn(MIN_WEEKS, MAX_WEEKS)
        }
        if (totalWeeks !in MIN_WEEKS..MAX_WEEKS) {
            return invalid("El plan debe durar entre $MIN_WEEKS y $MAX_WEEKS semanas")
        }

        if (!isClientOfTrainer(clientId, user.id)) {
            return invalid("No puedes generar un plan para un cliente que no es tuyo")
        }

        val templates = when (
            val result = trainingTemplateRepository.getTemplatesForTrainer(user.id)
        ) {
            is Result.Success -> result.data
            is Result.Error -> return Result.error(
                result.exception,
                result.message ?: "Error al cargar las plantillas del entrenador"
            )
        }

        val blocks = assignBlocks(
            totalWeeks = totalWeeks,
            startDate = startDate,
            examDate = examDate
        )
        val weeks = buildWeeks(
            planStart = startDate,
            totalWeeks = totalWeeks,
            blocks = blocks,
            templates = templates,
            sessionsPerWeek = params.sessionsPerWeek
        )

        val now = Clock.System.now()
        val plan = TrainingPlan(
            id = "",
            clientId = clientId,
            trainerId = user.id,
            name = "Plan hacia " + formatDate(examDate),
            examDate = examDate,
            startDate = startDate,
            totalWeeks = totalWeeks,
            status = PlanStatus.DRAFT,
            weeks = weeks,
            createdAt = now,
            updatedAt = now
        )

        return trainingPlanRepository.createDraft(plan)
    }

    // =========================================================================
    // CALCULO DE SEMANAS Y BLOQUES
    // =========================================================================

    /**
     * Numero de semana (1-based) que contiene la fecha de examen, si cae dentro
     * del plan. Una semana empieza en [startDate] y dura 7 dias.
     */
    private fun examWeekNumber(
        startDate: LocalDate,
        examDate: LocalDate,
        totalWeeks: Int
    ): Int? {
        val days = examDate.toEpochDays() - startDate.toEpochDays()
        if (days < 0L) return null
        val number = (days / 7).toInt() + 1
        return number.takeIf { it in 1..totalWeeks }
    }

    /**
     * Reparte los bloques de las [totalWeeks] semanas.
     *
     * La semana del examen se fija a EXAM. TAPER ocupa las semanas inmediatas
     * anteriores al examen (o el final del plan si el examen queda fuera por el
     * clamp). El resto se rellena en orden BASE, BUILD y PEAK.
     */
    private fun assignBlocks(
        totalWeeks: Int,
        startDate: LocalDate,
        examDate: LocalDate
    ): List<TrainingBlock> {
        val blocks = MutableList<TrainingBlock?>(totalWeeks) { null }
        val examWeek = examWeekNumber(startDate, examDate, totalWeeks)
        if (examWeek != null) {
            blocks[examWeek - 1] = TrainingBlock.EXAM
        }

        val nonExamWeeks = totalWeeks - if (examWeek != null) 1 else 0
        val counts = allocateWeeks(nonExamWeeks)
        val taperCount = counts.getValue(TrainingBlock.TAPER)

        // TAPER: semanas inmediatamente anteriores al examen.
        val taperWeeks = mutableListOf<Int>()
        if (examWeek != null) {
            var candidate = examWeek - 1
            while (candidate >= 1 && taperWeeks.size < taperCount) {
                taperWeeks.add(candidate)
                candidate--
            }
        }
        // Si el examen no esta dentro del plan (o cae en la primera semana),
        // TAPER se coloca al final del plan para cumplir el minimo de una.
        var fallback = totalWeeks
        while (taperWeeks.size < taperCount && fallback >= 1) {
            if (blocks[fallback - 1] == null && fallback !in taperWeeks) {
                taperWeeks.add(fallback)
            }
            fallback--
        }
        taperWeeks.forEach { week -> blocks[week - 1] = TrainingBlock.TAPER }

        // Resto en orden cronologico: BASE -> BUILD -> PEAK.
        var cursor = 0
        for (block in listOf(TrainingBlock.BASE, TrainingBlock.BUILD, TrainingBlock.PEAK)) {
            repeat(counts.getValue(block)) {
                while (cursor < totalWeeks && blocks[cursor] != null) cursor++
                if (cursor < totalWeeks) {
                    blocks[cursor] = block
                    cursor++
                }
            }
        }

        return blocks.map { it ?: TrainingBlock.BASE }
    }

    /**
     * Reparte [total] semanas entre BASE/BUILD/PEAK/TAPER con pesos 40/30/20/10
     * por el metodo del mayor resto. Garantiza al menos una semana TAPER
     * quitandosela al bloque con mas semanas.
     */
    private fun allocateWeeks(total: Int): MutableMap<TrainingBlock, Int> {
        val order = listOf(
            TrainingBlock.BASE,
            TrainingBlock.BUILD,
            TrainingBlock.PEAK,
            TrainingBlock.TAPER
        )
        val weights = mapOf(
            TrainingBlock.BASE to 40,
            TrainingBlock.BUILD to 30,
            TrainingBlock.PEAK to 20,
            TrainingBlock.TAPER to 10
        )
        val counts = order.associateWith { 0 }.toMutableMap()
        if (total <= 0) return counts

        val remainders = mutableListOf<Pair<TrainingBlock, Int>>()
        var assigned = 0
        for (block in order) {
            val weight = weights.getValue(block)
            val whole = total * weight / 100
            counts[block] = whole
            assigned += whole
            remainders.add(block to (total * weight % 100))
        }

        remainders.sortWith(
            compareByDescending<Pair<TrainingBlock, Int>> { it.second }
                .thenBy { order.indexOf(it.first) }
        )
        var index = 0
        while (assigned < total) {
            val block = remainders[index % remainders.size].first
            counts[block] = counts.getValue(block) + 1
            assigned++
            index++
        }

        if (counts.getValue(TrainingBlock.TAPER) == 0) {
            val donor = listOf(TrainingBlock.BASE, TrainingBlock.BUILD, TrainingBlock.PEAK)
                .maxByOrNull { counts.getValue(it) }
            if (donor != null && counts.getValue(donor) > 0) {
                counts[donor] = counts.getValue(donor) - 1
                counts[TrainingBlock.TAPER] = 1
            }
        }

        return counts
    }

    private fun buildWeeks(
        planStart: LocalDate,
        totalWeeks: Int,
        blocks: List<TrainingBlock>,
        templates: List<TrainingTemplate>,
        sessionsPerWeek: Int
    ): List<PlanWeek> {
        var templateCursor = 0
        return (1..totalWeeks).map { weekNumber ->
            val weekStart = LocalDate.fromEpochDays(
                planStart.toEpochDays() + 7L * (weekNumber - 1)
            )
            val weekTemplates = if (templates.isEmpty()) {
                emptyList()
            } else {
                (0 until sessionsPerWeek).map { slot ->
                    val template = templates[templateCursor % templates.size]
                    templateCursor++
                    PlanWeekTemplate(
                        id = "",
                        planWeekId = "",
                        templateId = template.id,
                        sortOrder = slot
                    )
                }
            }

            PlanWeek(
                id = "",
                planId = "",
                weekNumber = weekNumber,
                weekStart = weekStart,
                block = blocks[weekNumber - 1],
                templates = weekTemplates
            )
        }
    }

    // =========================================================================
    // VALIDACIONES Y FORMATO
    // =========================================================================

    private suspend fun isClientOfTrainer(clientId: String, trainerId: String): Boolean {
        val client = userRepository.getUserById(clientId).getOrNull()
        if (client?.trainerId == trainerId) return true

        val groups = groupRepository.getGroupsForClient(clientId).getOrNull().orEmpty()
        return groups.any { it.trainerId == trainerId }
    }

    private fun formatDate(date: LocalDate): String {
        val day = date.day.toString().padStart(2, '0')
        val month = date.month.number.toString().padStart(2, '0')
        return day + "/" + month + "/" + date.year
    }

    private fun invalid(message: String): Result<TrainingPlan> =
        Result.error(IllegalArgumentException(message), message)

    companion object {
        const val MIN_WEEKS = 4
        const val MAX_WEEKS = 24
        const val MAX_SESSIONS_PER_WEEK = 7
    }
}
