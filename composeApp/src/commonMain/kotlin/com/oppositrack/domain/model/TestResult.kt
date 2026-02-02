package com.oppositrack.domain.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/**
 * Represents the result of a physical test
 */
@Serializable
data class TestResult(
    val id: String,
    val clientId: String,
    val physicalTestId: String,
    val trainingId: String? = null,
    val value: Double,
    val unit: TestUnit,
    val passed: Boolean,
    val recordedDate: Instant,
    val notes: String? = null,
    val attachments: List<Attachment> = emptyList(),
    val createdAt: Instant
)

/**
 * Tracks client progress for a specific physical test over time
 */
@Serializable
data class ClientProgress(
    val clientId: String,
    val physicalTestId: String,
    val oppositionTypeId: String,
    val testResults: List<TestResult>,
    val statistics: ProgressStatistics
) {
    val latestResult: TestResult?
        get() = testResults.maxByOrNull { it.recordedDate }

    val bestResult: TestResult?
        get() = testResults.minByOrNull { it.value }  // Assumes lower is better (time)

    val improvementPercentage: Double?
        get() {
            if (testResults.size < 2) return null
            val first = testResults.minByOrNull { it.recordedDate }?.value ?: return null
            val latest = latestResult?.value ?: return null
            return ((first - latest) / first) * 100
        }
}

/**
 * Statistical data about progress
 */
@Serializable
data class ProgressStatistics(
    val totalTests: Int,
    val passedTests: Int,
    val failedTests: Int,
    val averageValue: Double,
    val bestValue: Double,
    val worstValue: Double,
    val trend: ProgressTrend,
    val lastUpdated: Instant
) {
    val passRate: Double
        get() = if (totalTests > 0) (passedTests.toDouble() / totalTests) * 100 else 0.0
}

@Serializable
enum class ProgressTrend {
    IMPROVING,
    STABLE,
    DECLINING,
    INSUFFICIENT_DATA
}
