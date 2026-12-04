package com.oppositrack.domain.model

import kotlin.time.Instant
import kotlinx.serialization.Serializable

/**
 * Type of training
 *
 * FREE: Client creates custom training with title + description
 * TEST_SIMULATION: Client simulates a physical test from their opposition
 * TRAINER_ASSIGNED: Trainer assigns training from a template
 */
@Serializable
enum class TrainingType {
    FREE,              // Entrenamiento libre personalizado
    TEST_SIMULATION,   // Simulación de prueba física de oposición
    TRAINER_ASSIGNED,  // Entrenamiento asignado por entrenador desde plantilla
    NOTE               // Nota de texto con color asociada a un día del calendario
}

/**
 * Represents a scheduled training session
 *
 * Three types:
 * - FREE: Self-managed training with custom title and description
 * - TEST_SIMULATION: Simulation of a physical test from opposition
 * - TRAINER_ASSIGNED: Training assigned by trainer from a template
 */
@Serializable
data class Training(
    val id: String,
    val clientId: String,
    val trainerId: String? = null,  // Null if self-managed by client
    val groupId: String? = null,

    // Training type (FREE, TEST_SIMULATION, or TRAINER_ASSIGNED)
    val trainingType: TrainingType,

    val title: String,
    val description: String? = null,

    // For TEST_SIMULATION: reference to the physical test being simulated
    val physicalTestId: String? = null,

    // For TRAINER_ASSIGNED: reference to the template used (optional for tracking)
    val templateId: String? = null,

    // For TRAINER_ASSIGNED: template metadata (difficulty, category, duration)
    val difficulty: TemplateDifficulty? = null,
    val category: TemplateCategory? = null,
    val estimatedDuration: Int? = null,  // Minutes

    // For NOTE type: hex color string (e.g. "#E53935"). Also used as note text via `title`.
    val color: String? = null,

    val scheduledDate: Instant,
    val status: TrainingStatus,
    val exercises: List<TrainingExercise> = emptyList(),
    val comments: List<Comment> = emptyList(),
    val attachments: List<Attachment> = emptyList(),

    /**
     * Número de ejercicios del entrenamiento.
     *
     * Permite pintar el contador de las tarjetas sin cargar los
     * [exercises] completos. Vale 0 cuando la lista no se ha cargado
     * (listados ligeros, consultas batch o un entrenamiento sin ejercicios).
     */
    val exerciseCount: Int = 0,

    val createdAt: Instant,
    val updatedAt: Instant,
    val completedAt: Instant? = null,

    // F-08 · modo sesión: inicio real de la sesión (null si aún no se ha iniciado)
    val startedAt: Instant? = null,

    // F-09 · feedback al terminar: RPE 1-10 y notas de bienestar
    val rpe: Int? = null,
    val sessionNotes: String? = null,

    // P-04 · check-in de 3 toques (1-5). Null = no registrado.
    // sleepQuality: 1 = muy malo, 5 = muy bueno.
    // painLevel: 1 = sin dolor, 5 = mucho dolor.
    // energyLevel: 1 = agotado, 5 = con mucha energía.
    val sleepQuality: Int? = null,
    val painLevel: Int? = null,
    val energyLevel: Int? = null,

    // F-03 · simulacro completo: agrupa los TEST_SIMULATION de un mismo simulacro
    val simulationGroupId: String? = null
) {
    val isCompleted: Boolean
        get() = status == TrainingStatus.COMPLETED

    val isMissed: Boolean
        get() = status == TrainingStatus.MISSED

    val canBeEdited: Boolean
        get() = status == TrainingStatus.SCHEDULED || status == TrainingStatus.IN_PROGRESS

    // Type helpers
    val isFreeTraining: Boolean
        get() = trainingType == TrainingType.FREE

    val isTestSimulation: Boolean
        get() = trainingType == TrainingType.TEST_SIMULATION

    val isNote: Boolean
        get() = trainingType == TrainingType.NOTE

    val isTrainerAssigned: Boolean
        get() = trainingType == TrainingType.TRAINER_ASSIGNED

    // F-03 · pertenece a un simulacro completo (grupo de TEST_SIMULATION)
    val isPartOfSimulationGroup: Boolean
        get() = !simulationGroupId.isNullOrBlank()
}

@Serializable
enum class TrainingStatus {
    SCHEDULED,
    IN_PROGRESS,
    COMPLETED,
    MISSED,
    CANCELLED
}

/**
 * Individual exercise within a training session
 *
 * For TRAINER_ASSIGNED trainings:
 * - exerciseName: Free text name (e.g., "Press banca", "Dominadas")
 * - physicalTestId: NULL (not linked to opposition tests)
 *
 * For TEST_SIMULATION trainings:
 * - physicalTestId: References PhysicalTest from opposition catalog
 * - exerciseName: Can be derived from PhysicalTest
 */
@Serializable
data class TrainingExercise(
    val id: String,
    val trainingId: String,
    val exerciseName: String,  // Free text exercise name (e.g., "Press banca")
    val physicalTestId: String? = null,  // Only for TEST_SIMULATION, references PhysicalTest
    val targetValue: Double? = null,
    val sets: Int? = null,
    val repetitions: Int? = null,
    val notes: String? = null,
    val orderIndex: Int = 0,

    // F-08 · modo sesión: check del ejercicio
    val isCompleted: Boolean = false,
    val completedAt: Instant? = null
)

/**
 * Comentario anclado a una sesion o a una marca (P-06).
 *
 * Exactamente uno de [trainingId] y [testResultId] es no nulo; la base lo
 * garantiza con el CHECK comments_exactly_one_anchor.
 */
@Serializable
data class Comment(
    val id: String,
    val trainingId: String? = null,
    val testResultId: String? = null,
    val authorId: String,
    val authorName: String,
    val content: String,
    val createdAt: Instant
)

/**
 * Archivo adjunto a una sesión (P-17).
 *
 * [fileUrl] es la URL lista para consumir: la capa de datos genera una **URL
 * firmada** temporal a partir de [storagePath], en lugar de exponer el bucket
 * privado. Para filas antiguas sin [storagePath] se conserva la URL guardada.
 *
 * [durationSeconds] solo aplica a audio y vídeo cortos (1..60 s).
 */
@Serializable
data class Attachment(
    val id: String,
    val trainingId: String? = null,
    val testResultId: String? = null,
    val uploadedBy: String,
    val fileName: String,
    val fileUrl: String,
    val fileType: AttachmentType,
    val fileSize: Long? = null,  // en bytes
    val mimeType: String? = null,
    val durationSeconds: Int? = null,
    val storagePath: String? = null,
    val createdAt: Instant
)

@Serializable
enum class AttachmentType {
    IMAGE,
    VIDEO,
    AUDIO,
    PDF,
    OTHER
}
