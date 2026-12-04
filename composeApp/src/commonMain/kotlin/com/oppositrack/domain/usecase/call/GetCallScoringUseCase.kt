package com.oppositrack.domain.usecase.call

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.CallScore
import com.oppositrack.domain.repository.CallScoringRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Carga el baremo configurado de una convocatoria (P-13).
 *
 * Lo usan el entrenador para editarlo y el cliente para consultar los cortes.
 * RLS permite la lectura a cualquier usuario autenticado, pero la sesion se
 * valida igualmente para no consultar sin autenticacion.
 */
class GetCallScoringUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val callScoringRepository: CallScoringRepository
) : ParamsUseCase<GetCallScoringUseCase.Params, List<CallScore>>() {

    data class Params(val callId: String)

    override suspend fun execute(params: Params): Result<List<CallScore>> {
        val callId = params.callId.trim()
        if (callId.isEmpty()) {
            return invalid("Convocatoria no valida")
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo cargar el baremo: inicia sesion de nuevo"
            )
        } ?: return invalid("No se pudo cargar el baremo: inicia sesion de nuevo")

        // La sesión ya está resuelta; el rol no importa para leer: RLS deja
        // leer al entrenador y al cliente.
        return callScoringRepository.getForCall(callId)
    }

    private fun invalid(message: String): Result<List<CallScore>> =
        Result.error(IllegalArgumentException(message), message)
}
