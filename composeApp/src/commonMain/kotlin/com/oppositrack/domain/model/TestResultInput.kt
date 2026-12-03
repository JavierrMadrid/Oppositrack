package com.oppositrack.domain.model

import com.oppositrack.core.util.formatDecimals
import kotlinx.serialization.Serializable

/**
 * Represents the input data for a test result
 * Different types based on the measurement unit of the physical test
 */
sealed class TestResultInput {
    abstract val rawValue: Double
    abstract val testUnit: TestUnit

    /**
     * Time-based result (e.g., running, swimming)
     * Value stored in seconds for consistency
     */
    data class TimeResult(
        val hours: Int = 0,
        val minutes: Int = 0,
        val seconds: Int = 0,
        val milliseconds: Int = 0
    ) : TestResultInput() {
        override val rawValue: Double
            get() = hours * 3600.0 + minutes * 60.0 + seconds + milliseconds / 1000.0

        override val testUnit: TestUnit = TestUnit.TIME

        companion object {
            fun fromSeconds(totalSeconds: Double): TimeResult {
                val hours = (totalSeconds / 3600).toInt()
                val minutes = ((totalSeconds % 3600) / 60).toInt()
                val seconds = (totalSeconds % 60).toInt()
                val milliseconds = ((totalSeconds % 1) * 1000).toInt()
                return TimeResult(hours, minutes, seconds, milliseconds)
            }
        }
    }

    /**
     * Repetition-based result (e.g., push-ups, pull-ups)
     */
    data class RepetitionResult(
        val count: Int
    ) : TestResultInput() {
        override val rawValue: Double
            get() = count.toDouble()

        override val testUnit: TestUnit = TestUnit.REPETITIONS
    }

    /**
     * Distance-based result (e.g., long jump, triple jump)
     * Value stored in meters
     */
    data class DistanceResult(
        val meters: Double
    ) : TestResultInput() {
        override val rawValue: Double
            get() = meters

        override val testUnit: TestUnit = TestUnit.DISTANCE
    }

    /**
     * Points-based result (e.g., skill tests, shooting)
     */
    data class PointsResult(
        val points: Double
    ) : TestResultInput() {
        override val rawValue: Double
            get() = points

        override val testUnit: TestUnit = TestUnit.POINTS
    }

    /**
     * Centimeter-based result (e.g., high jump, sit-and-reach flexibility)
     */
    data class CentimetersResult(
        val centimeters: Double
    ) : TestResultInput() {
        override val rawValue: Double
            get() = centimeters

        override val testUnit: TestUnit = TestUnit.CENTIMETERS
    }
}

/**
 * Extension to format TestResultInput as a readable string
 */
fun TestResultInput.formatResult(): String {
    return when (this) {
        is TestResultInput.TimeResult -> {
            buildString {
                if (hours > 0) append("${hours}h ")
                if (minutes > 0 || hours > 0) append("${minutes}m ")
                append("${seconds}s")
                if (milliseconds > 0) append(" ${milliseconds}ms")
            }.trim()
        }
        is TestResultInput.RepetitionResult -> "$count repeticiones"
        is TestResultInput.DistanceResult -> "${meters.formatDecimals(2)} m"
        is TestResultInput.PointsResult -> "${points.formatDecimals(1)} puntos"
        is TestResultInput.CentimetersResult -> "${centimeters.formatDecimals(0)} cm"
    }
}

/**
 * Extension to determine if a result passes the criteria
 */
fun TestResultInput.passes(criteria: PassingCriteria): Boolean {
    return when {
        // For time-based tests, lower is better (must be under maxValue)
        this is TestResultInput.TimeResult -> {
            criteria.maxValue?.let { rawValue <= it } ?: true
        }
        // For repetitions, distance, points, centimeters - higher is better (must exceed minValue)
        else -> {
            criteria.minValue?.let { rawValue >= it } ?: true
        }
    }
}

/**
 * Create TestResultInput from TestUnit type
 */
fun TestUnit.createEmptyInput(): TestResultInput {
    return when (this) {
        TestUnit.TIME -> TestResultInput.TimeResult()
        TestUnit.REPETITIONS -> TestResultInput.RepetitionResult(0)
        TestUnit.DISTANCE -> TestResultInput.DistanceResult(0.0)
        TestUnit.POINTS -> TestResultInput.PointsResult(0.0)
        TestUnit.CENTIMETERS -> TestResultInput.CentimetersResult(0.0)
    }
}
