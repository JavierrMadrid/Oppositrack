package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TestGoal
import com.oppositrack.domain.repository.TestGoalRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Implementation of TestGoalRepository using Supabase Postgrest (F-02).
 *
 * One row per (client, physical test). setTestGoal upserts on that unique
 * pair, so saving a goal twice updates the existing row instead of duplicating.
 * updated_at is written by the app (the table also has a trigger).
 */
class TestGoalRepositoryImp : TestGoalRepository {

    private val postgrest = SupabaseClientProvider.client.postgrest

    override suspend fun getTestGoals(clientId: String): Result<List<TestGoal>> {
        return try {
            val rows = postgrest
                .from("test_goals")
                .select {
                    filter {
                        eq("client_id", clientId)
                    }
                    order(column = "physical_test_id", order = Order.ASCENDING)
                }
                .decodeList<TestGoalData>()

            Result.success(rows.map { it.toDomain() })
        } catch (e: Exception) {
            Result.error(e, "Error al cargar los objetivos")
        }
    }

    override suspend fun setTestGoal(
        clientId: String,
        physicalTestId: String,
        targetValue: Double
    ): Result<TestGoal> {
        return try {
            val payload = TestGoalUpsert(
                clientId = clientId,
                physicalTestId = physicalTestId,
                targetValue = targetValue,
                updatedAt = Clock.System.now().toString()
            )

            val row = postgrest
                .from("test_goals")
                .upsert(payload) {
                    onConflict = "client_id,physical_test_id"
                    select()
                }
                .decodeSingle<TestGoalData>()

            Result.success(row.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al guardar el objetivo")
        }
    }

    override suspend fun deleteTestGoal(
        clientId: String,
        physicalTestId: String
    ): Result<Unit> {
        return try {
            postgrest
                .from("test_goals")
                .delete {
                    filter {
                        eq("client_id", clientId)
                        eq("physical_test_id", physicalTestId)
                    }
                }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al eliminar el objetivo")
        }
    }

    // =========================================================================
    // PRIVATE DATA CLASSES (Supabase DTOs)
    // =========================================================================

    @Serializable
    private data class TestGoalData(
        @SerialName("id") val id: String,
        @SerialName("client_id") val clientId: String,
        @SerialName("physical_test_id") val physicalTestId: String,
        @SerialName("target_value") val targetValue: Double,
        @SerialName("created_at") val createdAt: String,
        @SerialName("updated_at") val updatedAt: String
    ) {
        fun toDomain(): TestGoal = TestGoal(
            id = id,
            clientId = clientId,
            physicalTestId = physicalTestId,
            targetValue = targetValue,
            createdAt = Instant.parse(createdAt),
            updatedAt = Instant.parse(updatedAt)
        )
    }

    // id and created_at are omitted on purpose: the database defaults them on
    // insert and keeps the original created_at on conflict.
    @Serializable
    private data class TestGoalUpsert(
        @SerialName("client_id") val clientId: String,
        @SerialName("physical_test_id") val physicalTestId: String,
        @SerialName("target_value") val targetValue: Double,
        @SerialName("updated_at") val updatedAt: String
    )
}
