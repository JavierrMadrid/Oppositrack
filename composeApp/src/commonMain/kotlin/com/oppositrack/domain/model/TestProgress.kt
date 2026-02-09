package com.oppositrack.domain.model

import kotlinx.serialization.Serializable

/**
 * UI model representing progress for a specific physical test
 * Used in Stats screen to display aggregated progress information
 */
@Serializable
data class TestProgress(
    val testId: String,
    val testName: String,
    val measurementUnit: TestUnit,
    val currentValue: Double,
    val bestValue: Double,
    val totalAttempts: Int,
    val trend: ProgressTrend,
    val passingThreshold: Double? = null
)
