package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.CallScore
import com.oppositrack.domain.model.ScoreGender
import com.oppositrack.domain.repository.CallScoringRepository
import kotlin.time.Clock

/**
 * Fake in-memory de [CallScoringRepository] (P-13).
 *
 * Reproduce el contrato real sin red: reemplazo completo por convocatoria,
 * ids generados e inserción en lote. La autorización (RLS) no se simula aquí;
 * los casos de uso validan la sesión y la autoría.
 */
class FakeCallScoringRepository : CallScoringRepository {

    private val scoresByCall = mutableMapOf<String, MutableList<CallScore>>()
    private var nextId = 1

    var failGet: Throwable? = null
    var failReplace: Throwable? = null

    override suspend fun getForCall(callId: String): Result<List<CallScore>> {
        failGet?.let {
            return Result.error(it, "Error simulado al cargar el baremo")
        }
        return Result.success(scoresByCall[callId].orEmpty().sortedWith(ORDER))
    }

    override suspend fun replaceForCall(
        callId: String,
        scores: List<CallScore>
    ): Result<List<CallScore>> {
        failReplace?.let {
            return Result.error(it, "Error simulado al guardar el baremo")
        }

        val now = Clock.System.now()
        val inserted = scores.map { score ->
            score.copy(
                id = "fake-score-" + nextId++,
                callId = callId,
                createdAt = now,
                updatedAt = now
            )
        }
        scoresByCall[callId] = inserted.toMutableList()
        return Result.success(inserted.sortedWith(ORDER))
    }

    override suspend fun getForCalls(
        callIds: List<String>
    ): Result<Map<String, List<CallScore>>> {
        failGet?.let {
            return Result.error(it, "Error simulado al cargar los baremos")
        }
        val ids = callIds.filter { it.isNotBlank() }.distinct()
        return Result.success(
            ids.associateWith { id -> scoresByCall[id].orEmpty().sortedWith(ORDER) }
        )
    }

    // =========================================================================
    // HELPERS DE TEST
    // =========================================================================

    fun seed(score: CallScore) {
        scoresByCall.getOrPut(score.callId) { mutableListOf() }.add(score)
    }

    fun getAllFor(callId: String): List<CallScore> = scoresByCall[callId].orEmpty()

    fun clear() {
        scoresByCall.clear()
        nextId = 1
        failGet = null
        failReplace = null
    }

    private companion object {
        val ORDER: Comparator<CallScore> = compareBy<CallScore> { it.physicalTestId }
            .thenBy {
                when (it.gender) {
                    ScoreGender.MALE -> 0
                    ScoreGender.FEMALE -> 1
                    ScoreGender.ALL -> 2
                }
            }
            .thenBy { it.ageMin ?: Int.MIN_VALUE }
            .thenBy { it.ageMax ?: Int.MAX_VALUE }
    }
}
