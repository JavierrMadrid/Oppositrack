package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result

/**
 * Código de invitación pendiente guardado en los metadatos de Auth.
 * Permite aplicarlo después de confirmar el email y volver a iniciar sesión.
 */
interface PendingInvitationRepository {
    suspend fun getCode(): String?
    suspend fun clearCode(): Result<Unit>
}
