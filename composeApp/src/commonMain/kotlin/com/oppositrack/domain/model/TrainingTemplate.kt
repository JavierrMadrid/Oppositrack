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
 * Uses free text exercise names instead of linking to opposition physical tests
 */
@Serializable
data class TemplateExercise(
    val id: String,
    val templateId: String,
    val exerciseName: String,  // Free text exercise name (e.g., "Press banca", "Sentadillas")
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

/**
 * Display name in Spanish for TemplateDifficulty
 */
fun TemplateDifficulty.displayName(): String {
    return when (this) {
        TemplateDifficulty.BEGINNER -> "Principiante"
        TemplateDifficulty.INTERMEDIATE -> "Intermedio"
        TemplateDifficulty.ADVANCED -> "Avanzado"
    }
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
 * Display name in Spanish for TemplateCategory
 */
fun TemplateCategory.displayName(): String {
    return when (this) {
        TemplateCategory.CARDIO -> "Cardio"
        TemplateCategory.STRENGTH -> "Fuerza"
        TemplateCategory.FLEXIBILITY -> "Flexibilidad"
        TemplateCategory.TEST_SIMULATION -> "Simulación de Prueba"
        TemplateCategory.MIXED -> "Mixto"
    }
}

