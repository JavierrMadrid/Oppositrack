package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.NotificationType
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.TemplateExercise
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingExercise
import com.oppositrack.domain.model.TrainingTemplate
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.repository.NotificationRepository
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.repository.TrainingTemplateRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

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
    private val groupRepository: GroupRepository,
    private val notificationRepository: NotificationRepository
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

            // Batch-fetch all exercises in a single query (1 query instead of N),
            // then associate them by template_id.
            val templateIds = templatesData.map { it.id }
            val allExercisesByTemplateId = if (templateIds.isEmpty()) {
                emptyMap()
            } else {
                try {
                    postgrest
                        .from("template_exercises")
                        .select {
                            filter {
                                isIn("template_id", templateIds)
                            }
                            order("order_index", Order.ASCENDING)
                        }
                        .decodeList<TemplateExerciseData>()
                        .groupBy { it.templateId }
                } catch (_: Exception) {
                    emptyMap()
                }
            }

            val templates = templatesData.map { templateData ->
                val exercises = allExercisesByTemplateId[templateData.id]
                    ?.map { it.toDomain() } ?: emptyList()
                templateData.toDomain(exercises)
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
            val exercises = getExercisesForTemplate(templateId).getOrNull() ?: emptyList()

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
                        exerciseName = exercise.exerciseName,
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
                            exerciseName = exercise.exerciseName,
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
                getExercisesForTemplate(templateId).getOrNull() ?: emptyList()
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
    // ASSIGNMENT OPERATIONS (Creates Trainings directly)
    // =========================================================================

    override suspend fun assignTemplate(
        templateId: String,
        trainerId: String,
        clientIds: List<String>?,
        groupIds: List<String>?,
        scheduledDate: Instant,
        notes: String?
    ): Result<List<Training>> {
        return try {
            val trainings = mutableListOf<Training>()

            // Get all target client IDs (direct + from groups)
            val allClientIds = mutableSetOf<String>()

            // Add direct clients
            clientIds?.let { allClientIds.addAll(it) }

            // Add clients from groups
            groupIds?.forEach { groupId ->
                val membersResult = groupRepository.getGroupMembers(groupId)
                if (membersResult.isSuccess) {
                    val members = membersResult.getOrNull() ?: emptyList()
                    allClientIds.addAll(members.map { it.id })
                }
            }

            // Create one training for each client
            allClientIds.forEach { clientId ->
                val trainingResult = createTrainingFromTemplate(
                    templateId = templateId,
                    clientId = clientId,
                    scheduledDate = scheduledDate,
                    notes = notes
                )

                if (trainingResult.isSuccess) {
                    val training = trainingResult.getOrNull()
                    if (training != null) {
                        trainings.add(training)
                    }
                }
            }

            // Enviar notificaciones in-app a todos los clientes afectados. Cada
            // notificación apunta al entrenamiento concreto de su cliente: una
            // asignación a un grupo crea un entrenamiento distinto por miembro.
            if (trainings.isNotEmpty()) {
                val localDate = scheduledDate
                    .toLocalDateTime(TimeZone.currentSystemDefault())
                    .date
                trainings.forEach { training ->
                    notificationRepository.createNotificationsForClients(
                        clientIds = listOf(training.clientId),
                        type = NotificationType.TRAINING_ASSIGNED,
                        title = "Nuevo entrenamiento asignado",
                        message = "Tu entrenador te ha asignado un entrenamiento para el ${localDate.day}/${localDate.month.number}/${localDate.year}",
                        relatedEntityId = training.id
                    )
                }
            }

            if (trainings.isEmpty()) {
                Result.error(
                    IllegalStateException("No trainings created"),
                    "No se pudieron crear entrenamientos"
                )
            } else {
                Result.success(trainings)
            }
        } catch (e: Exception) {
            println("❌ Error al asignar plantilla: ${e.message}")
            e.printStackTrace()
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
                    exerciseName = templateExercise.exerciseName,
                    physicalTestId = null,  // TRAINER_ASSIGNED exercises don't link to physical_tests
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
                templateId = templateId,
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
    val description: String? = null,  // nullable in DB (TEXT column)
    val category: String,
    val difficulty: String,
    @SerialName("estimated_duration") val estimatedDuration: Int,
    val tags: List<String>? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String
) {
    fun toDomain(exercises: List<TemplateExercise> = emptyList()) = TrainingTemplate(
        id = id,
        trainerId = trainerId,
        name = name,
        description = description ?: "",
        category = TemplateCategory.valueOf(category),
        difficulty = TemplateDifficulty.valueOf(difficulty),
        estimatedDuration = estimatedDuration,
        exercises = exercises,
        tags = tags ?: emptyList(),  // Convert null to empty list
        createdAt = Instant.fromEpochMilliseconds(
            Instant.parse(createdAt).toEpochMilliseconds()
        ),
        updatedAt = Instant.fromEpochMilliseconds(
            Instant.parse(updatedAt).toEpochMilliseconds()
        )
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
    @SerialName("exercise_name") val exerciseName: String,
    val sets: Int? = null,
    val repetitions: Int? = null,
    @SerialName("rest_time") val restTime: Int? = null,
    val notes: String? = null,
    @SerialName("order_index") val orderIndex: Int = 0
) {
    fun toDomain() = TemplateExercise(
        id = id,
        templateId = templateId,
        exerciseName = exerciseName,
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
    @SerialName("exercise_name") val exerciseName: String,
    val sets: Int? = null,
    val repetitions: Int? = null,
    @SerialName("rest_time") val restTime: Int? = null,
    val notes: String? = null,
    @SerialName("order_index") val orderIndex: Int = 0
)

