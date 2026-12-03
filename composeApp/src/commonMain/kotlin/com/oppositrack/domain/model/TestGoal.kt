package com.oppositrack.domain.model

import kotlin.time.Instant
import kotlinx.serialization.Serializable

/**
 * Personal goal for a physical test (F-02).
 *
 * One goal per (client, physical test): the client defines a single personal
 * target value. The minimum (cut-off) and dream marks from the product idea are
 * intentionally deferred until the app can attach a reliable source/date to
 * them.
 */
@Serializable
data class TestGoal(
    val id: String,
    val clientId: String,
    val physicalTestId: String,
    val targetValue: Double,
    val createdAt: Instant,
    val updatedAt: Instant
)
