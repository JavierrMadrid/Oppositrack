package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.AdjustmentReason
import com.oppositrack.domain.model.AdjustmentRequest
import com.oppositrack.domain.model.AdjustmentStatus

/**
 * Repositorio de solicitudes de ajuste cliente -> entrenador (P-07).
 *
 * La autorización real la impone RLS: el cliente solo crea/cancela lo suyo y
 * cada entrenador solo ve y resuelve las solicitudes dirigidas a él.
 */
interface AdjustmentRequestRepository {

    /**
     * Crea una solicitud PENDING hacia [trainerId]. [message] ya llega
     * normalizado (recortado o null) desde el caso de uso.
     */
    suspend fun create(
        clientId: String,
        trainerId: String,
        trainingId: String? = null,
        reason: AdjustmentReason,
        message: String? = null
    ): Result<AdjustmentRequest>

    /**
     * Cola de solicitudes PENDING del entrenador, de la más reciente a la más
     * antigua, con [AdjustmentRequest.clientName] resuelto en lote.
     */
    suspend fun getPendingForTrainer(trainerId: String): Result<List<AdjustmentRequest>>

    /**
     * Historial reciente del cliente (todos los estados), de la más reciente a
     * la más antigua. [limit] se acota entre 1 y 50.
     */
    suspend fun getForClient(clientId: String, limit: Int = 10): Result<List<AdjustmentRequest>>

    /**
     * Resuelve o descarta una solicitud. Solo se aceptan
     * [AdjustmentStatus.RESOLVED] y [AdjustmentStatus.DISMISSED]; el estado
     * CANCELLED se gestiona con [cancel].
     */
    suspend fun resolve(
        requestId: String,
        status: AdjustmentStatus,
        resolutionNote: String? = null
    ): Result<AdjustmentRequest>

    /**
     * Cancela una solicitud propia que siga PENDING. El filtro por [clientId]
     * evita que el cliente cancele solicitudes de otra persona.
     */
    suspend fun cancel(requestId: String, clientId: String): Result<AdjustmentRequest>
}
