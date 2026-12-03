package com.oppositrack.domain.usecase.adjustment

import com.oppositrack.core.domain.NoParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.AdjustmentRequest
import com.oppositrack.domain.repository.AdjustmentRequestRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Cola de solicitudes PENDING del entrenador actual (P-07), de la más reciente
 * a la más antigua. El entrenador se resuelve con la sesión.
 */
class GetPendingAdjustmentsForTrainerUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val adjustmentRequestRepository: AdjustmentRequestRepository
) : NoParamsUseCase<List<AdjustmentRequest>>() {

    override suspend fun execute(): Result<List<AdjustmentRequest>> {
        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo cargar la cola: inicia sesión de nuevo"
            )
        } ?: return Result.error(
            IllegalStateException("Sin sesión"),
            "No se pudo cargar la cola: inicia sesión de nuevo"
        )

        if (!user.isTrainer) {
            return Result.error(
                IllegalArgumentException("El usuario actual no es entrenador"),
                "Solo un entrenador puede ver la cola de ajustes"
            )
        }

        return adjustmentRequestRepository.getPendingForTrainer(user.id)
    }
}
