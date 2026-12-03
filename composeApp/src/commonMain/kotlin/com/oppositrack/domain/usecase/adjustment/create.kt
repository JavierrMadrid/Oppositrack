package com.oppositrack.domain.usecase.adjustment

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.AdjustmentReason
import com.oppositrack.domain.model.AdjustmentRequest
import com.oppositrack.domain.model.NotificationType
import com.oppositrack.domain.repository.AdjustmentRequestRepository
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.repository.NotificationRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Crea una solicitud de ajuste del cliente actual hacia su entrenador (P-07).
 *
 * El cliente se resuelve con la sesión ([GetCurrentUserUseCase]); la UI no lo
 * pasa. El entrenador destinatario se resuelve en este orden:
 *   1. [Params.trainerId] si la pantalla ya sabe cuál es (p. ej. el entrenador
 *      de una sesión de grupo concreta).
 *   2. [com.oppositrack.domain.model.User.trainerId] del perfil del cliente
 *      (entrenador personal).
 *   3. El entrenador del primer grupo del cliente, si no tiene entrenador
 *      personal.
 * Si no hay ninguno, la solicitud falla con un mensaje claro.
 *
 * La notificación al entrenador es best-effort: si falla, la solicitud ya
 * creada sigue siendo válida y no se duplica al reintentar.
 */
class CreateAdjustmentRequestUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val adjustmentRequestRepository: AdjustmentRequestRepository,
    private val notificationRepository: NotificationRepository,
    private val groupRepository: GroupRepository
) : ParamsUseCase<CreateAdjustmentRequestUseCase.Params, AdjustmentRequest>() {

    data class Params(
        val reason: String,
        val message: String? = null,
        val trainingId: String? = null,
        val trainerId: String? = null
    )

    override suspend fun execute(params: Params): Result<AdjustmentRequest> {
        val reason = AdjustmentReason.fromRaw(params.reason)
            ?: return invalid("Selecciona un motivo válido")

        val message = params.message?.trim()?.takeIf { it.isNotEmpty() }
        if (message != null && message.length > MAX_MESSAGE_LENGTH) {
            return invalid("El mensaje no puede superar los $MAX_MESSAGE_LENGTH caracteres")
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo enviar la solicitud: inicia sesión de nuevo"
            )
        } ?: return invalid("No se pudo enviar la solicitud: inicia sesión de nuevo")

        if (!user.isClient) {
            return invalid("Solo un cliente puede pedir un ajuste")
        }

        val trainerId = resolveTrainerId(params.trainerId, user.id, user.trainerId)
            ?: return invalid("No tienes entrenador asignado")

        val created = when (
            val result = adjustmentRequestRepository.create(
                clientId = user.id,
                trainerId = trainerId,
                trainingId = params.trainingId?.takeIf { it.isNotBlank() },
                reason = reason,
                message = message
            )
        ) {
            is Result.Success -> result.data
            is Result.Error -> return result
        }

        notificationRepository.createNotification(
            userId = trainerId,
            type = NotificationType.ADJUSTMENT_REQUESTED,
            title = "Nueva solicitud de ajuste",
            message = buildNotificationMessage(user.name, reason, message),
            relatedEntityId = created.id
        )

        return Result.success(created)
    }

    private suspend fun resolveTrainerId(
        explicitTrainerId: String?,
        clientId: String,
        personalTrainerId: String?
    ): String? {
        val explicit = explicitTrainerId?.trim()?.takeIf { it.isNotEmpty() }
        val personal = personalTrainerId?.takeIf { it.isNotBlank() }
        if (explicit != null) return explicit.takeIf { it != clientId }
        if (personal != null) return personal.takeIf { it != clientId }

        return groupRepository
            .getGroupsForClient(clientId)
            .getOrNull()
            ?.firstNotNullOfOrNull { group -> group.trainerId.takeIf { it != clientId } }
    }

    private fun buildNotificationMessage(
        clientName: String,
        reason: AdjustmentReason,
        message: String?
    ): String {
        val head = clientName + " · " + reason.label
        return message?.let { head + ": " + it } ?: head
    }

    private fun invalid(message: String): Result<AdjustmentRequest> =
        Result.error(IllegalArgumentException(message), message)

    companion object {
        const val MAX_MESSAGE_LENGTH = 500
    }
}
