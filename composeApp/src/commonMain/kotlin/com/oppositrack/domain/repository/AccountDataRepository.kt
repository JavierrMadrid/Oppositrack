package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result

/**
 * Operaciones de privacidad sobre la cuenta del usuario autenticado.
 */
interface AccountDataRepository {
    /** Devuelve un JSON con todos los datos personales del usuario. */
    suspend fun exportData(): Result<String>

    /** Elimina la cuenta y los datos asociados en el servidor. */
    suspend fun deleteAccount(): Result<Unit>
}
