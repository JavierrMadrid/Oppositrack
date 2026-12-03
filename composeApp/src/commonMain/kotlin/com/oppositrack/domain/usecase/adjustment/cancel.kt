package com.oppositrack.domain.usecase.adjustment

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.AdjustmentRequest
import com.oppositrack.domain.repository.AdjustmentRequestRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Cancela una solicitud propia que siga PENDING (P-07). El cliente se resuelve
 * con la sesión y el repositorio filtra por su id, de modo que no puede
 * cancelar solicitudes ajenas.
 */
class CancelAdjustmentRequestUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val adjustmentRequestRepository: AdjustmentRequestRepository
) : ParamsUseCase<CancelAdjustmentRequestUseCase.Params, AdjustmentRequest>() {

    data class Params(val requestId: String)

    override suspend fun execute(params: Params): Result<AdjustmentRequest> {
        if (params.requestId.isBlank()) {
            return Result.error(
                IllegalArgumentException("Identificador no válido"),
                "No se pudo cancelar la solicitud: identificador no válido"
            )
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo cancelar la solicitud: inicia sesión de nuevo"
            )
        } ?: return Result.error(
            IllegalStateException("Sin sesión"),
            "No se pudo cancelar la solicitud: inicia sesión de nuevo"
        )

        return adjustmentRequestRepository.cancel(
            requestId = params.requestId,
            clientId = user.id
        )
    }
}
