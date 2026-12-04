package com.oppositrack.domain.usecase.call

import com.oppositrack.core.domain.NoParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.ChecklistItemProgress
import com.oppositrack.domain.model.NotificationType
import com.oppositrack.domain.repository.CallChecklistRepository
import com.oppositrack.domain.repository.NotificationRepository
import com.oppositrack.domain.repository.OppositionCallRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import kotlin.time.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/**
 * Crea el recordatorio diario del checklist de inscripcion (P-16).
 *
 * Lo invoca el cliente al arrancar o al abrir sus convocatorias. Recorre las
 * convocatorias futuras de su oposicion, mira los items requeridos con plazo
 * dentro de los proximos [REMINDER_DAYS] dias (incluidos los vencidos) y crea
 * una notificacion in-app por convocatoria con pendientes.
 *
 * Dedupe: como maximo una notificacion CHECKLIST_REMINDER por convocatoria y
 * dia. Se comprueba por (user_id, type, related_entity_id) con created_at
 * dentro del dia actual en la zona del dispositivo. El Database Webhook de
 * notifications se encarga del push; este caso de uso solo escribe la fila.
 *
 * Devuelve cuantas notificaciones nuevas ha creado (0 si no habia pendientes,
 * ya se habia recordado hoy o el cliente no tiene oposicion).
 */
class CreateChecklistReminderUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val oppositionCallRepository: OppositionCallRepository,
    private val callChecklistRepository: CallChecklistRepository,
    private val notificationRepository: NotificationRepository
) : NoParamsUseCase<Int>() {

    override suspend fun execute(): Result<Int> {
        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo preparar el recordatorio del checklist"
            )
        } ?: return invalid("No se pudo preparar el recordatorio del checklist: inicia sesion de nuevo")

        if (!user.isClient) {
            return invalid("Solo un cliente puede recibir recordatorios del checklist")
        }

        val oppositionId = user.oppositionId?.trim()?.takeIf { it.isNotEmpty() }
            ?: return Result.success(0)

        val zone = TimeZone.currentSystemDefault()
        val today = Clock.System.now().toLocalDateTime(zone).date
        val limit = today.plus(REMINDER_DAYS, DateTimeUnit.DAY)
        val startOfDay = today.atStartOfDayIn(zone)

        val calls = when (val result = oppositionCallRepository.getUpcomingCalls(oppositionId, today)) {
            is Result.Success -> result.data
            is Result.Error -> return Result.error(
                result.exception,
                result.message ?: "No se pudieron cargar las convocatorias"
            )
        }

        var created = 0

        for (call in calls) {
            val progress = when (
                val result = callChecklistRepository.getProgressForClient(user.id, call.id)
            ) {
                is Result.Success -> result.data
                is Result.Error -> return Result.error(
                    result.exception,
                    result.message ?: "No se pudo cargar el checklist de la convocatoria"
                )
            }

            val pending = progress.filter { it.isDueSoon(limit) }
            if (pending.isEmpty()) continue

            val alreadyReminded = when (
                val result = notificationRepository.existsNotificationSince(
                    userId = user.id,
                    type = NotificationType.CHECKLIST_REMINDER,
                    relatedEntityId = call.id,
                    since = startOfDay
                )
            ) {
                is Result.Success -> result.data
                is Result.Error -> return Result.error(
                    result.exception,
                    result.message ?: "No se pudo comprobar el recordatorio del checklist"
                )
            }
            if (alreadyReminded) continue

            val notification = notificationRepository.createNotification(
                userId = user.id,
                type = NotificationType.CHECKLIST_REMINDER,
                title = "Checklist de inscripcion",
                message = reminderMessage(call.title, pending),
                relatedEntityId = call.id
            )
            if (notification.isError) {
                return Result.error(
                    notification.exceptionOrNull()
                        ?: IllegalStateException("No se pudo crear el recordatorio"),
                    notification.let { (it as? Result.Error)?.message }
                        ?: "No se pudo crear el recordatorio del checklist"
                )
            }

            created++
        }

        return Result.success(created)
    }

    private fun ChecklistItemProgress.isDueSoon(limit: LocalDate): Boolean {
        val dueDate = item.dueDate ?: return false
        return item.isRequired && !done && dueDate <= limit
    }

    private fun reminderMessage(callTitle: String, pending: List<ChecklistItemProgress>): String {
        val count = pending.size
        val noun = if (count == 1) "item pendiente" else "items pendientes"
        val nextDue = pending.mapNotNull { it.item.dueDate }.minOrNull()
        val dueText = nextDue?.let { " El plazo mas proximo es el " + formatDate(it) + "." } ?: ""
        return "Tienes $count $noun del checklist de \"" + callTitle + "\"." + dueText
    }

    private fun formatDate(date: LocalDate): String {
        val day = date.day.toString().padStart(2, '0')
        val month = (date.month.ordinal + 1).toString().padStart(2, '0')
        return "$day/$month/" + date.year
    }

    private fun invalid(message: String): Result<Int> =
        Result.error(IllegalArgumentException(message), message)

    companion object {
        const val REMINDER_DAYS = 3
    }
}
