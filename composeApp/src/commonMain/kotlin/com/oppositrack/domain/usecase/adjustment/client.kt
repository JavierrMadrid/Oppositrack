package com.oppositrack.domain.usecase.adjustment

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.AdjustmentRequest
import com.oppositrack.domain.repository.AdjustmentRequestRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Historial reciente de solicitudes del cliente actual (P-07), con todos los
 * estados y orden descendente por fecha. [Params.limit] se acota en el
 * repositorio entre 1 y 50.
 */
class GetAdjustmentsForClientUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val adjustmentRequestRepository: AdjustmentRequestRepository
) : ParamsUseCase<GetAdjustmentsForClientUseCase.Params, List<AdjustmentRequest>>() {

    data class Params(val limit: Int = 10)

    override suspend fun execute(params: Params): Result<List<AdjustmentRequest>> {
        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudieron cargar tus solicitudes: inicia sesión de nuevo"
            )
        } ?: return Result.error(
            IllegalStateException("Sin sesión"),
            "No se pudieron cargar tus solicitudes: inicia sesión de nuevo"
        )

        if (!user.isClient) {
            return Result.error(
                IllegalArgumentException("El usuario actual no es cliente"),
                "Solo un cliente tiene solicitudes de ajuste propias"
            )
        }

        return adjustmentRequestRepository.getForClient(user.id, params.limit)
    }
}
