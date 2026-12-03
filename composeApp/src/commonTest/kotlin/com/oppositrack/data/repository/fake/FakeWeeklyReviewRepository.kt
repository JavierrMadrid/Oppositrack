package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.WeeklyReview
import com.oppositrack.domain.repository.WeeklyReviewRepository
import kotlin.time.Clock
import kotlinx.datetime.LocalDate

/**
 * Fake in-memory de WeeklyReviewRepository (P-05).
 *
 * Reproduce el contrato real: una fila por (clientId, weekStart), upsert al
 * marcar y borrado por par. Las validaciones de entrada viven en los casos de
 * uso, no aquí.
 */
class FakeWeeklyReviewRepository : WeeklyReviewRepository {

    private val reviews = mutableListOf<WeeklyReview>()
    private var nextId = 1

    /** Errores simulados para probar la propagación desde los casos de uso. */
    var failGet: Throwable? = null
    var failMark: Throwable? = null
    var failUnmark: Throwable? = null

    override suspend fun getReview(
        clientId: String,
        weekStart: LocalDate
    ): Result<WeeklyReview?> {
        failGet?.let { return Result.error(it, "Error simulado al cargar la revisión") }

        val review = reviews.firstOrNull {
            it.clientId == clientId && it.weekStart == weekStart
        }
        return Result.success(review)
    }

    override suspend fun markReviewed(
        clientId: String,
        trainerId: String,
        weekStart: LocalDate,
        notes: String?
    ): Result<WeeklyReview> {
        failMark?.let { return Result.error(it, "Error simulado al marcar la semana") }

        val index = reviews.indexOfFirst {
            it.clientId == clientId && it.weekStart == weekStart
        }
        val review = WeeklyReview(
            id = if (index >= 0) reviews[index].id else "fake-weekly-review-${nextId++}",
            clientId = clientId,
            trainerId = trainerId,
            weekStart = weekStart,
            reviewedAt = Clock.System.now(),
            notes = notes
        )

        if (index >= 0) {
            reviews[index] = review
        } else {
            reviews.add(review)
        }
        return Result.success(review)
    }

    override suspend fun unmarkReviewed(
        clientId: String,
        weekStart: LocalDate
    ): Result<Unit> {
        failUnmark?.let { return Result.error(it, "Error simulado al desmarcar la semana") }

        reviews.removeAll {
            it.clientId == clientId && it.weekStart == weekStart
        }
        return Result.success(Unit)
    }

    // =========================================================================
    // HELPERS DE TEST
    // =========================================================================

    fun getAll(): List<WeeklyReview> = reviews.toList()

    fun clear() {
        reviews.clear()
        nextId = 1
        failGet = null
        failMark = null
        failUnmark = null
    }
}
