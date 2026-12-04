package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.AdjustmentReason
import com.oppositrack.domain.model.AdjustmentRequest
import com.oppositrack.domain.model.AdjustmentStatus
import com.oppositrack.domain.repository.AdjustmentRequestRepository
import kotlin.time.Clock

/**
 * Fake in-memory de AdjustmentRequestRepository (P-07).
 *
 * Reproduce el contrato de la implementación real sin red: los listados se
 * ordenan por fecha descendente y la cancelación exige que la solicitud sea del
 * cliente y siga PENDING. Las validaciones de entrada viven en los casos de uso.
 */
class FakeAdjustmentRequestRepository : AdjustmentRequestRepository {

    private val requests = mutableListOf<AdjustmentRequest>()
    private var nextId = 1

    /** Nombres que devolverá la capa de datos al mapear clientName. */
    val clientNames = mutableMapOf<String, String>()

    var failCreate: Throwable? = null
    var failGetPending: Throwable? = null

    /** P-11 · llamadas realizadas a la cola, para verificar que no hay N+1. */
    var getPendingForTrainerCalls = 0
    var failGetForClient: Throwable? = null
    var failResolve: Throwable? = null
    var failCancel: Throwable? = null

    override suspend fun create(
        clientId: String,
        trainerId: String,
        trainingId: String?,
        reason: AdjustmentReason,
        message: String?
    ): Result<AdjustmentRequest> {
        failCreate?.let { return Result.error(it, "Error simulado al crear la solicitud") }

        val request = AdjustmentRequest(
            id = "fake-adjustment-" + nextId++,
            clientId = clientId,
            trainerId = trainerId,
            trainingId = trainingId,
            clientName = clientNames[clientId],
            reason = reason,
            message = message,
            status = AdjustmentStatus.PENDING,
            resolutionNote = null,
            createdAt = Clock.System.now(),
            resolvedAt = null
        )
        requests.add(request)
        return Result.success(request)
    }

    override suspend fun getPendingForTrainer(
        trainerId: String
    ): Result<List<AdjustmentRequest>> {
        getPendingForTrainerCalls++
        failGetPending?.let {
            return Result.error(it, "Error simulado al cargar la cola del entrenador")
        }

        val pending = requests
            .filter { it.trainerId == trainerId && it.status == AdjustmentStatus.PENDING }
            .sortedByDescending { it.createdAt }
        return Result.success(pending)
    }

    override suspend fun getForClient(
        clientId: String,
        limit: Int
    ): Result<List<AdjustmentRequest>> {
        failGetForClient?.let {
            return Result.error(it, "Error simulado al cargar el historial del cliente")
        }

        val history = requests
            .filter { it.clientId == clientId }
            .sortedByDescending { it.createdAt }
            .take(limit.coerceIn(1, 50))
        return Result.success(history)
    }

    override suspend fun resolve(
        requestId: String,
        status: AdjustmentStatus,
        resolutionNote: String?
    ): Result<AdjustmentRequest> {
        failResolve?.let { return Result.error(it, "Error simulado al resolver la solicitud") }

        if (status != AdjustmentStatus.RESOLVED && status != AdjustmentStatus.DISMISSED) {
            return Result.error(
                IllegalArgumentException("Estado no válido"),
                "Solo se puede resolver o descartar una solicitud"
            )
        }

        val index = requests.indexOfFirst { it.id == requestId }
        if (index < 0) {
            return Result.error(Exception("Not found"), "Solicitud no encontrada")
        }

        val updated = requests[index].copy(
            status = status,
            resolutionNote = resolutionNote,
            resolvedAt = Clock.System.now()
        )
        requests[index] = updated
        return Result.success(updated)
    }

    override suspend fun cancel(requestId: String, clientId: String): Result<AdjustmentRequest> {
        failCancel?.let { return Result.error(it, "Error simulado al cancelar la solicitud") }

        val index = requests.indexOfFirst {
            it.id == requestId &&
                it.clientId == clientId &&
                it.status == AdjustmentStatus.PENDING
        }
        if (index < 0) {
            return Result.error(
                IllegalStateException("No se puede cancelar"),
                "Solicitud no encontrada o ya resuelta"
            )
        }

        val updated = requests[index].copy(
            status = AdjustmentStatus.CANCELLED,
            resolvedAt = Clock.System.now()
        )
        requests[index] = updated
        return Result.success(updated)
    }

    // =========================================================================
    // HELPERS DE TEST
    // =========================================================================

    fun seed(request: AdjustmentRequest) {
        requests.add(request)
    }

    fun getAll(): List<AdjustmentRequest> = requests.toList()

    fun clear() {
        requests.clear()
        clientNames.clear()
        nextId = 1
        failCreate = null
        failGetPending = null
        getPendingForTrainerCalls = 0
        failGetForClient = null
        failResolve = null
        failCancel = null
    }
}
