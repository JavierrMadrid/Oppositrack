package com.oppositrack.domain.usecase.adjustment

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.AdjustmentRequest
import com.oppositrack.domain.model.AdjustmentStatus
import com.oppositrack.domain.model.NotificationType
import com.oppositrack.domain.repository.AdjustmentRequestRepository
import com.oppositrack.domain.repository.NotificationRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Resuelve o descarta una solicitud de ajuste (P-07). Solo el entrenador
 * destinatario puede hacerlo (lo impone RLS); el caso de uso exige que la
 * sesión sea de entrenador y que el estado destino sea RESOLVED o DISMISSED.
 *
 * La notificación al cliente es best-effort: si falla, la solicitud ya
 * actualizada sigue siendo válida.
 */
class ResolveAdjustmentRequestUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val adjustmentRequestRepository: AdjustmentRequestRepository,
    private val notificationRepository: NotificationRepository
) : ParamsUseCase<ResolveAdjustmentRequestUseCase.Params, AdjustmentRequest>() {

    data class Params(
        val requestId: String,
        val status: AdjustmentStatus,
        val resolutionNote: String? = null
    )

    override suspend fun execute(params: Params): Result<AdjustmentRequest> {
        if (params.requestId.isBlank()) {
            return invalid("No se pudo responder la solicitud: identificador no válido")
        }

        if (params.status != AdjustmentStatus.RESOLVED && params.status != AdjustmentStatus.DISMISSED) {
            return invalid("Solo se puede resolver o descartar una solicitud")
        }

        val note = params.resolutionNote?.trim()?.takeIf { it.isNotEmpty() }
        if (note != null && note.length > MAX_NOTE_LENGTH) {
            return invalid("La nota no puede superar los $MAX_NOTE_LENGTH caracteres")
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo responder la solicitud: inicia sesión de nuevo"
            )
        } ?: return invalid("No se pudo responder la solicitud: inicia sesión de nuevo")

        if (!user.isTrainer) {
            return invalid("Solo un entrenador puede responder una solicitud")
        }

        val resolved = when (
            val result = adjustmentRequestRepository.resolve(
                requestId = params.requestId,
                status = params.status,
                resolutionNote = note
            )
        ) {
            is Result.Success -> result.data
            is Result.Error -> return result
        }

        notificationRepository.createNotification(
            userId = resolved.clientId,
            type = NotificationType.ADJUSTMENT_RESOLVED,
            title = "Tu entrenador ha respondido a tu solicitud",
            message = buildNotificationMessage(params.status, note),
            relatedEntityId = resolved.id
        )

        return Result.success(resolved)
    }

    private fun buildNotificationMessage(status: AdjustmentStatus, note: String?): String {
        if (note != null) return note
        return if (status == AdjustmentStatus.RESOLVED) {
            "Tu solicitud de ajuste ha sido resuelta."
        } else {
            "Tu entrenador ha descartado la solicitud."
        }
    }

    private fun invalid(message: String): Result<AdjustmentRequest> =
        Result.error(IllegalArgumentException(message), message)

    companion object {
        const val MAX_NOTE_LENGTH = 500
    }
}
