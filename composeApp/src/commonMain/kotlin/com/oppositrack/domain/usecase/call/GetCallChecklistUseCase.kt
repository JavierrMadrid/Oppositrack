package com.oppositrack.domain.usecase.call

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.ChecklistItemProgress
import com.oppositrack.domain.repository.CallChecklistRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase

/**
 * Carga el checklist de una convocatoria con el progreso del usuario en
 * sesion (P-16).
 *
 * El cliente ve sus items hechos y pendientes. Un entrenador que abra la misma
 * pantalla obtiene los items con progreso vacio; para consultar el de un
 * cliente concreto se usa [com.oppositrack.domain.repository.CallChecklistRepository.getProgressForTrainer].
 */
class GetCallChecklistUseCase(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val callChecklistRepository: CallChecklistRepository
) : ParamsUseCase<GetCallChecklistUseCase.Params, List<ChecklistItemProgress>>() {

    data class Params(val callId: String)

    override suspend fun execute(params: Params): Result<List<ChecklistItemProgress>> {
        val callId = params.callId.trim()
        if (callId.isEmpty()) {
            return invalid("No se pudo cargar el checklist: convocatoria no valida")
        }

        val user = when (val currentUser = getCurrentUserUseCase()) {
            is Result.Success -> currentUser.data
            is Result.Error -> return Result.error(
                currentUser.exception,
                currentUser.message ?: "No se pudo cargar el checklist: inicia sesion de nuevo"
            )
        } ?: return invalid("No se pudo cargar el checklist: inicia sesion de nuevo")

        return callChecklistRepository.getProgressForClient(user.id, callId)
    }

    private fun invalid(message: String): Result<List<ChecklistItemProgress>> =
        Result.error(IllegalArgumentException(message), message)
}
