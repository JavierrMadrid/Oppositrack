package com.oppositrack.domain.usecase.invitation

import com.oppositrack.core.util.Result

/**
 * Procesa el código de invitación pendiente del usuario autenticado.
 * Abstrae el acceso a Auth y a los casos de uso de entrenador/grupo para
 * poder probar el ViewModel con un fake.
 */
interface PendingInvitationHandler {
    suspend fun getPendingCode(): Result<String?>
    suspend fun joinCurrentUser(code: String): Result<String>
    suspend fun clearPendingCode(): Result<Unit>
}
