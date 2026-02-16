package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.*
import com.oppositrack.domain.repository.TrainingTemplateRepository
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.repository.GroupRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Supabase implementation of TrainingTemplateRepository
 *
 * Handles:
 * - Creating and managing training templates
 * - Assigning templates to clients or groups
 * - Creating trainings from templates
 */
class TrainingTemplateRepositoryImp(
    private val trainingRepository: TrainingRepository,
    private val groupRepository: GroupRepository
) : TrainingTemplateRepository {

    private val supabase = SupabaseClientProvider.client
    private val postgrest = supabase.postgrest

    // =========================================================================
    // READ OPERATIONS
    // =========================================================================

    override suspend fun getTemplatesForTrainer(trainerId: String): Result<List<TrainingTemplate>> {
        return try {
            val templatesData = postgrest
                .from("training_templates")
                .select {
                    filter {
                        eq("trainer_id", trainerId)
                    }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<TrainingTemplateData>()

            // Load exercises for each template
            val templates = templatesData.map { templateData ->
                val exercises = getExercisesForTemplate(templateData.id)
                templateData.toDomain(exercises.getOrNull() ?: emptyList())
            }

            Result.success(templates)
        } catch (e: Exception) {
            Result.error(e, "Error al obtener plantillas")
        }
    }

    override suspend fun getTemplateById(templateId: String): Result<TrainingTemplate> {
        return try {
            val templateData = postgrest
                .from("training_templates")
                .select {
                    filter {
                        eq("id", templateId)
                    }
                }
                .decodeSingle<TrainingTemplateData>()

            // Load exercises
            val exercises = getExercisesForTemplate(templateId).getOrElse { emptyList() }

            Result.success(templateData.toDomain(exercises))
        } catch (e: Exception) {
            Result.error(e, "Plantilla no encontrada")
        }
    }

    private suspend fun getExercisesForTemplate(templateId: String): Result<List<TemplateExercise>> {
        return try {
            val exercisesData = postgrest
                .from("template_exercises")
                .select {
                    filter {
                        eq("template_id", templateId)
                    }
                    order("order_index", Order.ASCENDING)
                }
                .decodeList<TemplateExerciseData>()

            Result.success(exercisesData.map { it.toDomain() })
        } catch (e: Exception) {
            Result.error(e, "Error al cargar ejercicios")
        }
    }

    // =========================================================================
    // CREATE OPERATIONS
    // =========================================================================

    override suspend fun createTemplate(
        trainerId: String,
        name: String,
        description: String,
        category: TemplateCategory,
        difficulty: TemplateDifficulty,
        estimatedDuration: Int,
        exercises: List<TemplateExercise>,
        tags: List<String>
    ): Result<TrainingTemplate> {
        return try {
            // 1. Create template
            val newTemplate = TrainingTemplateInsert(
                trainerId = trainerId,
                name = name,
                description = description,
                category = category.name,
                difficulty = difficulty.name,
                estimatedDuration = estimatedDuration,
                tags = tags
            )

            val templateData = postgrest
                .from("training_templates")
                .insert(newTemplate) {
                    select()
                }
                .decodeSingle<TrainingTemplateData>()

            // 2. Create exercises
            val createdExercises = if (exercises.isNotEmpty()) {
                val exercisesInsert = exercises.mapIndexed { index, exercise ->
                    TemplateExerciseInsert(
                        templateId = templateData.id,
                        physicalTestId = exercise.physicalTestId,
                        targetValue = exercise.targetValue,
                        sets = exercise.sets,
                        repetitions = exercise.repetitions,
                        restTime = exercise.restTime,
                        notes = exercise.notes,
                        orderIndex = index
                    )
                }

                val exercisesData = postgrest
                    .from("template_exercises")
                    .insert(exercisesInsert) {
                        select()
                    }
                    .decodeList<TemplateExerciseData>()

                exercisesData.map { it.toDomain() }
            } else {
                emptyList()
            }

            Result.success(templateData.toDomain(createdExercises))
        } catch (e: Exception) {
            Result.error(e, "Error al crear plantilla")
        }
    }

    // =========================================================================
    // UPDATE OPERATIONS
    // =========================================================================

    override suspend fun updateTemplate(
        templateId: String,
        name: String?,
        description: String?,
        category: TemplateCategory?,
        difficulty: TemplateDifficulty?,
        estimatedDuration: Int?,
        exercises: List<TemplateExercise>?,
        tags: List<String>?
    ): Result<TrainingTemplate> {
        return try {
            // Build update object
            val update = TrainingTemplateUpdate(
                name = name,
                description = description,
                category = category?.name,
                difficulty = difficulty?.name,
                estimatedDuration = estimatedDuration,
                tags = tags
            )

            // Update template
            val templateData = postgrest
                .from("training_templates")
                .update(update) {
                    filter {
                        eq("id", templateId)
                    }
                    select()
                }
                .decodeSingle<TrainingTemplateData>()

            // Update exercises if provided
            val updatedExercises = if (exercises != null) {
                // Delete old exercises
                postgrest
                    .from("template_exercises")
                    .delete {
                        filter {
                            eq("template_id", templateId)
                        }
                    }

                // Insert new exercises
                if (exercises.isNotEmpty()) {
                    val exercisesInsert = exercises.mapIndexed { index, exercise ->
                        TemplateExerciseInsert(
                            templateId = templateId,
                            physicalTestId = exercise.physicalTestId,
                            targetValue = exercise.targetValue,
                            sets = exercise.sets,
                            repetitions = exercise.repetitions,
                            restTime = exercise.restTime,
                            notes = exercise.notes,
                            orderIndex = index
                        )
                    }

                    val exercisesData = postgrest
                        .from("template_exercises")
                        .insert(exercisesInsert) {
                            select()
                        }
                        .decodeList<TemplateExerciseData>()

                    exercisesData.map { it.toDomain() }
                } else {
                    emptyList()
                }
            } else {
                // Fetch existing exercises
                getExercisesForTemplate(templateId).getOrElse { emptyList() }
            }

            Result.success(templateData.toDomain(updatedExercises))
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar plantilla")
        }
    }

    // =========================================================================
    // DELETE OPERATIONS
    // =========================================================================

    override suspend fun deleteTemplate(templateId: String): Result<Unit> {
        return try {
            // Delete template (exercises will be cascade deleted)
            postgrest
                .from("training_templates")
                .delete {
                    filter {
                        eq("id", templateId)
                    }
                }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al eliminar plantilla")
        }
    }

    // =========================================================================
    // ASSIGNMENT OPERATIONS
    // =========================================================================

    override suspend fun assignTemplate(
        templateId: String,
        trainerId: String,
        clientIds: List<String>?,
        groupIds: List<String>?,
        scheduledDate: Instant,
        notes: String?
    ): Result<List<TemplateAssignment>> {
        return try {
            val assignments = mutableListOf<TemplateAssignment>()

            // Create assignments for individual clients
            clientIds?.forEach { clientId ->
                val assignment = TemplateAssignmentInsert(
                    templateId = templateId,
                    trainerId = trainerId,
                    clientId = clientId,
                    groupId = null,
                    scheduledDate = scheduledDate.toString(),
                    notes = notes
                )

                val assignmentData = postgrest
                    .from("template_assignments")
                    .insert(assignment) {
                        select()
                    }
                    .decodeSingle<TemplateAssignmentData>()

                assignments.add(assignmentData.toDomain())
            }

            // Create assignments for groups
            groupIds?.forEach { groupId ->
                val assignment = TemplateAssignmentInsert(
                    templateId = templateId,
                    trainerId = trainerId,
                    clientId = null,
                    groupId = groupId,
                    scheduledDate = scheduledDate.toString(),
                    notes = notes
                )

                val assignmentData = postgrest
                    .from("template_assignments")
                    .insert(assignment) {
                        select()
                    }
                    .decodeSingle<TemplateAssignmentData>()

                assignments.add(assignmentData.toDomain())
            }

            Result.success(assignments)
        } catch (e: Exception) {
            Result.error(e, "Error al asignar plantilla")
        }
    }

    override suspend fun createTrainingFromTemplate(
        templateId: String,
        clientId: String,
        scheduledDate: Instant,
        notes: String?
    ): Result<Training> {
        return try {
            // Get template
            val templateResult = getTemplateById(templateId)
            val template = templateResult.getOrNull()
                ?: return Result.error(
                    IllegalArgumentException("Template not found"),
                    "Plantilla no encontrada"
                )

            // Convert template exercises to training exercises
            val trainingExercises = template.exercises.map { templateExercise ->
                TrainingExercise(
                    id = "", // Will be generated by createTraining
                    trainingId = "",
                    physicalTestId = templateExercise.physicalTestId,
                    targetValue = templateExercise.targetValue,
                    sets = templateExercise.sets,
                    repetitions = templateExercise.repetitions,
                    notes = templateExercise.notes,
                    orderIndex = templateExercise.orderIndex
                )
            }

            // Build description
            val description = buildString {
                append(template.description)
                if (!notes.isNullOrBlank()) {
                    append("\n\nNotas: $notes")
                }
                append("\n\nCreado desde plantilla: ${template.name}")
            }

            // Create training
            trainingRepository.createTraining(
                clientId = clientId,
                trainerId = template.trainerId,
                groupId = null,
                trainingType = TrainingType.TRAINER_ASSIGNED,
                title = template.name,
                description = description,
                physicalTestId = null,
                scheduledDate = scheduledDate,
                exercises = trainingExercises
            )
        } catch (e: Exception) {
            Result.error(e, "Error al crear entrenamiento desde plantilla")
        }
    }

    // =========================================================================
    // FLOW/OBSERVABLES
    // =========================================================================

    override fun observeTemplates(trainerId: String): Flow<Result<List<TrainingTemplate>>> = flow {
        // For now, just emit once
        // TODO: Implement real-time updates using Supabase Realtime
        emit(getTemplatesForTrainer(trainerId))
    }
}

// ============================================================================
// SERIALIZABLE DATA CLASSES FOR SUPABASE
// ============================================================================

@Serializable
private data class TrainingTemplateData(
    val id: String,
    @SerialName("trainer_id") val trainerId: String,
    val name: String,
    val description: String,
    val category: String,
    val difficulty: String,
    @SerialName("estimated_duration") val estimatedDuration: Int,
    val tags: List<String> = emptyList(),
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String
) {
    fun toDomain(exercises: List<TemplateExercise> = emptyList()) = TrainingTemplate(
        id = id,
        trainerId = trainerId,
        name = name,
        description = description,
        category = TemplateCategory.valueOf(category),
        difficulty = TemplateDifficulty.valueOf(difficulty),
        estimatedDuration = estimatedDuration,
        exercises = exercises,
        tags = tags,
        createdAt = Instant.parse(createdAt),
        updatedAt = Instant.parse(updatedAt)
    )
}

@Serializable
private data class TrainingTemplateInsert(
    @SerialName("trainer_id") val trainerId: String,
    val name: String,
    val description: String,
    val category: String,
    val difficulty: String,
    @SerialName("estimated_duration") val estimatedDuration: Int,
    val tags: List<String> = emptyList()
)

@Serializable
private data class TrainingTemplateUpdate(
    val name: String? = null,
    val description: String? = null,
    val category: String? = null,
    val difficulty: String? = null,
    @SerialName("estimated_duration") val estimatedDuration: Int? = null,
    val tags: List<String>? = null
)

@Serializable
private data class TemplateExerciseData(
    val id: String,
    @SerialName("template_id") val templateId: String,
    @SerialName("physical_test_id") val physicalTestId: String,
    @SerialName("target_value") val targetValue: Double? = null,
    val sets: Int? = null,
    val repetitions: Int? = null,
    @SerialName("rest_time") val restTime: Int? = null,
    val notes: String? = null,
    @SerialName("order_index") val orderIndex: Int = 0
) {
    fun toDomain() = TemplateExercise(
        id = id,
        templateId = templateId,
        physicalTestId = physicalTestId,
        targetValue = targetValue,
        sets = sets,
        repetitions = repetitions,
        restTime = restTime,
        notes = notes,
        orderIndex = orderIndex
    )
}

@Serializable
private data class TemplateExerciseInsert(
    @SerialName("template_id") val templateId: String,
    @SerialName("physical_test_id") val physicalTestId: String,
    @SerialName("target_value") val targetValue: Double? = null,
    val sets: Int? = null,
    val repetitions: Int? = null,
    @SerialName("rest_time") val restTime: Int? = null,
    val notes: String? = null,
    @SerialName("order_index") val orderIndex: Int = 0
)

@Serializable
private data class TemplateAssignmentData(
    val id: String,
    @SerialName("template_id") val templateId: String,
    @SerialName("trainer_id") val trainerId: String,
    @SerialName("client_id") val clientId: String? = null,
    @SerialName("group_id") val groupId: String? = null,
    @SerialName("scheduled_date") val scheduledDate: String,
    val notes: String? = null,
    @SerialName("created_at") val createdAt: String
) {
    fun toDomain() = TemplateAssignment(
        id = id,
        templateId = templateId,
        trainerId = trainerId,
        clientId = clientId,
        groupId = groupId,
        scheduledDate = Instant.parse(scheduledDate),
        notes = notes,
        createdAt = Instant.parse(createdAt)
    )
}

@Serializable
private data class TemplateAssignmentInsert(
    @SerialName("template_id") val templateId: String,
    @SerialName("trainer_id") val trainerId: String,
    @SerialName("client_id") val clientId: String? = null,
    @SerialName("group_id") val groupId: String? = null,
    @SerialName("scheduled_date") val scheduledDate: String,
    val notes: String? = null
)
