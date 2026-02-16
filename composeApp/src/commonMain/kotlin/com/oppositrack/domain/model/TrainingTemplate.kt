package com.oppositrack.domain.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

/**
 * Reusable training template created by trainers
 * Can be assigned to clients or groups to create scheduled trainings
 */
@Serializable
data class TrainingTemplate(
    val id: String,
    val trainerId: String,
    val name: String,
    val description: String,
    val category: TemplateCategory,
    val difficulty: TemplateDifficulty,
    val estimatedDuration: Int, // minutes
    val exercises: List<TemplateExercise> = emptyList(),
    val tags: List<String> = emptyList(),
    val createdAt: Instant,
    val updatedAt: Instant
) {
    val exerciseCount: Int
        get() = exercises.size
}

/**
 * Exercise within a training template
 */
@Serializable
data class TemplateExercise(
    val id: String,
    val templateId: String,
    val physicalTestId: String,  // References PhysicalTest
    val targetValue: Double? = null,
    val sets: Int? = null,
    val repetitions: Int? = null,
    val restTime: Int? = null, // seconds
    val notes: String? = null,
    val orderIndex: Int = 0
)

@Serializable
enum class TemplateDifficulty {
    BEGINNER,
    INTERMEDIATE,
    ADVANCED
}

@Serializable
enum class TemplateCategory {
    CARDIO,
    STRENGTH,
    FLEXIBILITY,
    TEST_SIMULATION,
    MIXED
}

/**
 * Assignment of a template to a client or group
 */
@Serializable
data class TemplateAssignment(
    val id: String,
    val templateId: String,
    val trainerId: String,
    val clientId: String? = null,
    val groupId: String? = null,
    val scheduledDate: Instant,
    val notes: String? = null,
    val createdAt: Instant
)
