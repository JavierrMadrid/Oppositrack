package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.OppositionCall
import com.oppositrack.domain.repository.OppositionCallRepository
import kotlin.time.Clock
import kotlinx.datetime.LocalDate

/**
 * Fake in-memory de OppositionCallRepository (F-05).
 *
 * Reproduce el contrato del repositorio real: filtra por oposición y fecha
 * mínima, ordena por fecha ascendente y elimina por id. Las validaciones de
 * entrada viven en los casos de uso, no aquí.
 */
class FakeOppositionCallRepository : OppositionCallRepository {

    private val calls = mutableListOf<OppositionCall>()
    private var nextId = 1

    override suspend fun getUpcomingCalls(
        oppositionId: String,
        from: LocalDate
    ): Result<List<OppositionCall>> {
        val upcoming = calls
            .filter { it.oppositionId == oppositionId && it.callDate >= from }
            .sortedBy { it.callDate }

        return Result.success(upcoming)
    }

    override suspend fun getCallById(callId: String): Result<OppositionCall?> =
        Result.success(calls.firstOrNull { it.id == callId })

    override suspend fun createCall(
        oppositionId: String,
        title: String,
        callDate: LocalDate,
        registrationStart: LocalDate?,
        registrationEnd: LocalDate?,
        sourceUrl: String?,
        notes: String?,
        createdBy: String
    ): Result<OppositionCall> {
        val now = Clock.System.now()
        val call = OppositionCall(
            id = "fake-call-${nextId++}",
            oppositionId = oppositionId,
            title = title,
            callDate = callDate,
            registrationStart = registrationStart,
            registrationEnd = registrationEnd,
            sourceUrl = sourceUrl,
            notes = notes,
            createdBy = createdBy,
            createdAt = now,
            updatedAt = now
        )

        calls.add(call)
        return Result.success(call)
    }

    override suspend fun deleteCall(callId: String): Result<Unit> {
        calls.removeAll { it.id == callId }
        return Result.success(Unit)
    }

    // =========================================================================
    // HELPERS DE TEST
    // =========================================================================

    fun getAll(): List<OppositionCall> = calls.toList()

    fun clear() {
        calls.clear()
        nextId = 1
    }
}
