package com.oppositrack.domain.usecase.template

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.util.APP_TIME_ZONE
import com.oppositrack.domain.util.weekStartOf
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.toInstant

/**
 * Asigna una plantilla a clientes y/o grupos durante varias semanas (P-12).
 *
 * Reglas:
 * - el entrenador se resuelve con la sesión y `trainerId` debe coincidir;
 * - hace falta al menos un destinatario (cliente o grupo);
 * - `weeks` está entre 1 y 12; `daysOfWeek` no puede estar vacío;
 * - la hora es local de Europe/Madrid (0..23 y 0..59);
 * - el lunes de `startDate` es el origen de las semanas; las fechas
 *   anteriores a `startDate` se descartan (si se empieza un miércoles, el
 *   lunes de esa semana no se asigna);
 * - cada fecha se delega en [AssignTemplateUseCase], que ya resuelve clientes
 *   directos, miembros de grupo, notificaciones y ejercicios desde la
 *   plantilla. Un fallo en una fecha no cancela las demás: se acumula en
 *   [Summary.failedDates].
 *
 * Por qué un bucle y no un método batch de fechas: el contrato de asignación
 * vive en [AssignTemplateUseCase] y la semántica de fallo parcial es por
 * fecha. El repositorio sí inserta en lote todos los clientes de cada fecha
 * (`createTrainingsBatch`), así que el coste es O(fechas), no O(fechas ×
 * clientes). Un batch único de todas las fechas perdería la granularidad de
 * `failedDates` y obligaría a duplicar aquí la resolución de destinatarios.
 */
class AssignTemplateForWeeksUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val assignTemplateUseCase: AssignTemplateUseCase
) : ParamsUseCase<AssignTemplateForWeeksUseCase.Params, AssignTemplateForWeeksUseCase.Summary>() {

    data class Params(
        val templateId: String,
        val trainerId: String,
        val groupIds: List<String>? = null,
        val clientIds: List<String>? = null,
        val startDate: LocalDate,
        val weeks: Int,
        val daysOfWeek: Set<DayOfWeek>,
        val hour: Int = 18,
        val minute: Int = 0,
        val notes: String? = null
    )

    data class Summary(
        val createdCount: Int,
        val dates: List<LocalDate>,
        val failedDates: List<LocalDate>
    )

    override suspend fun execute(params: Params): Result<Summary> {
        val templateId = params.templateId.trim()
        if (templateId.isEmpty()) {
            return invalid("Plantilla no válida")
        }

        val trainerId = params.trainerId.trim()
        if (trainerId.isEmpty()) {
            return invalid("Entrenador no válido")
        }

        if (params.weeks !in MIN_WEEKS..MAX_WEEKS) {
            return invalid("El número de semanas debe estar entre " + MIN_WEEKS + " y " + MAX_WEEKS)
        }
        if (params.daysOfWeek.isEmpty()) {
            return invalid("Selecciona al menos un día de la semana")
        }
        if (params.hour !in 0..23) {
            return invalid("La hora debe estar entre 0 y 23")
        }
        if (params.minute !in 0..59) {
            return invalid("Los minutos deben estar entre 0 y 59")
        }

        val clientIds = params.clientIds
            .orEmpty()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .takeIf { it.isNotEmpty() }
        val groupIds = params.groupIds
            .orEmpty()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .takeIf { it.isNotEmpty() }

        if (clientIds == null && groupIds == null) {
            return invalid("Debes seleccionar al menos un cliente o grupo")
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo asignar la plantilla: inicia sesión de nuevo"
            )
        } ?: return invalid("No se pudo asignar la plantilla: inicia sesión de nuevo")

        if (!user.isTrainer) {
            return invalid("Solo un entrenador puede asignar plantillas")
        }
        if (user.id != trainerId) {
            return invalid("El entrenador no coincide con la sesión")
        }

        val dates = buildDates(
            startDate = params.startDate,
            weeks = params.weeks,
            daysOfWeek = params.daysOfWeek
        )
        if (dates.isEmpty()) {
            return invalid("No hay fechas que asignar en el rango seleccionado")
        }

        var createdCount = 0
        val failedDates = mutableListOf<LocalDate>()

        dates.forEach { date ->
            val instant = LocalDateTime(date, LocalTime(params.hour, params.minute))
                .toInstant(APP_TIME_ZONE)

            val result = assignTemplateUseCase(
                AssignTemplateUseCase.Params(
                    templateId = templateId,
                    trainerId = user.id,
                    clientIds = clientIds,
                    groupIds = groupIds,
                    scheduledDate = instant,
                    notes = params.notes
                )
            )

            when (result) {
                is Result.Success -> createdCount += result.data.size
                is Result.Error -> failedDates.add(date)
            }
        }

        val message = if (failedDates.isEmpty()) {
            null
        } else {
            "Algunas fechas no se pudieron asignar"
        }

        return Result.success(
            Summary(
                createdCount = createdCount,
                dates = dates,
                failedDates = failedDates
            ),
            message
        )
    }

    /**
     * Lunes de [startDate] + desplazamiento del día + 7 días por semana.
     * Descarta las fechas anteriores a [startDate].
     */
    private fun buildDates(
        startDate: LocalDate,
        weeks: Int,
        daysOfWeek: Set<DayOfWeek>
    ): List<LocalDate> {
        val weekStart = weekStartOf(startDate)
        val sortedDays = daysOfWeek.sortedBy { it.isoDayNumber }

        return buildList {
            for (week in 0 until weeks) {
                for (day in sortedDays) {
                    val offset = (day.isoDayNumber - 1).toLong() + week * 7L
                    val date = LocalDate.fromEpochDays(weekStart.toEpochDays() + offset)
                    if (date >= startDate) add(date)
                }
            }
        }
    }

    private fun invalid(message: String): Result<Summary> =
        Result.error(IllegalArgumentException(message), message)

    companion object {
        const val MIN_WEEKS = 1
        const val MAX_WEEKS = 12
    }
}
