package com.oppositrack.domain.usecase.invitation

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.InvitationKind
import com.oppositrack.domain.model.invitationKindFor
import com.oppositrack.domain.repository.AuthRepository
import com.oppositrack.domain.repository.PendingInvitationRepository
import com.oppositrack.domain.usecase.group.JoinGroupByCodeUseCase
import com.oppositrack.domain.usecase.trainer.JoinTrainerByCodeUseCase

/**
 * Implementación real: lee el código de Auth y lo aplica con los casos de uso
 * que ya existen para entrenador y grupo.
 */
class DefaultPendingInvitationHandler(
    private val authRepository: AuthRepository,
    private val pendingInvitationRepository: PendingInvitationRepository,
    private val joinTrainerByCodeUseCase: JoinTrainerByCodeUseCase,
    private val joinGroupByCodeUseCase: JoinGroupByCodeUseCase
) : PendingInvitationHandler {

    override suspend fun getPendingCode(): Result<String?> {
        return try {
            Result.success(pendingInvitationRepository.getCode())
        } catch (e: Exception) {
            Result.error(e, "No se pudo leer el código de invitación")
        }
    }

    override suspend fun joinCurrentUser(code: String): Result<String> {
        val clientId = authRepository.getCurrentUserId()
            ?: return Result.error(
                IllegalStateException("No session"),
                "Inicia sesión para usar la invitación"
            )

        val normalized = code.trim().uppercase()
        return when (invitationKindFor(normalized)) {
            InvitationKind.TRAINER -> joinTrainerByCodeUseCase(
                JoinTrainerByCodeUseCase.Params(
                    clientId = clientId,
                    trainerCode = normalized
                )
            ).map { "Te has unido a tu entrenador" }

            InvitationKind.GROUP -> joinGroupByCodeUseCase(
                JoinGroupByCodeUseCase.Params(
                    clientId = clientId,
                    invitationCode = normalized
                )
            ).map { "Te has unido a tu grupo" }

            null -> Result.error(
                IllegalArgumentException("Código con longitud no válida"),
                "El código debe tener 6 u 8 caracteres"
            )
        }
    }

    override suspend fun clearPendingCode(): Result<Unit> {
        return pendingInvitationRepository.clearCode()
    }
}
