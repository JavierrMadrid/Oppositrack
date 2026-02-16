package com.oppositrack.data.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.*
import com.oppositrack.domain.repository.TrainingTemplateRepository
import com.oppositrack.domain.repository.TrainingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Implementation of TrainingTemplateRepository
 *
 * MVP: In-memory implementation for testing
 * TODO: Replace with Supabase implementation when backend is ready
 */
class TrainingTemplateRepositoryImp(
    private val trainingRepository: TrainingRepository
) : TrainingTemplateRepository {

    // In-memory storage for MVP
    private val templates = mutableMapOf<String, TrainingTemplate>()
    private val assignments = mutableMapOf<String, TemplateAssignment>()

    private val _templateUpdates = MutableSharedFlow<Pair<String, List<TrainingTemplate>>>(replay = 0)

    override suspend fun getTemplatesForTrainer(trainerId: String): Result<List<TrainingTemplate>> {
        return try {
            val trainerTemplates = templates.values
                .filter { it.trainerId == trainerId }
                .sortedByDescending { it.createdAt }

            Result.success(trainerTemplates)
        } catch (e: Exception) {
            Result.error(e, "Error al obtener plantillas")
        }
    }

    override suspend fun getTemplateById(templateId: String): Result<TrainingTemplate> {
        return try {
            val template = templates[templateId]
            if (template != null) {
                Result.success(template)
            } else {
                Result.error(
                    IllegalArgumentException("Template not found"),
                    "Plantilla no encontrada"
                )
            }
        } catch (e: Exception) {
            Result.error(e, "Error al obtener plantilla")
        }
    }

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
            val now = Clock.System.now()
            val templateId = generateId()

            val template = TrainingTemplate(
                id = templateId,
                trainerId = trainerId,
                name = name,
                description = description,
                category = category,
                difficulty = difficulty,
                estimatedDuration = estimatedDuration,
                exercises = exercises.mapIndexed { index, exercise ->
                    exercise.copy(
                        id = if (exercise.id.isEmpty()) generateId() else exercise.id,
                        templateId = templateId,
                        orderIndex = index
                    )
                },
                tags = tags,
                createdAt = now,
                updatedAt = now
            )

            templates[templateId] = template
            _templateUpdates.emit(trainerId to templates.values.filter { it.trainerId == trainerId })

            Result.success(template)
        } catch (e: Exception) {
            Result.error(e, "Error al crear plantilla")
        }
    }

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
            val existingTemplate = templates[templateId]
            if (existingTemplate == null) {
                return Result.error(
                    IllegalArgumentException("Template not found"),
                    "Plantilla no encontrada"
                )
            }

            val now = Clock.System.now()
            val updatedTemplate = existingTemplate.copy(
                name = name ?: existingTemplate.name,
                description = description ?: existingTemplate.description,
                category = category ?: existingTemplate.category,
                difficulty = difficulty ?: existingTemplate.difficulty,
                estimatedDuration = estimatedDuration ?: existingTemplate.estimatedDuration,
                exercises = exercises?.mapIndexed { index, exercise ->
                    exercise.copy(
                        id = if (exercise.id.isEmpty()) generateId() else exercise.id,
                        templateId = templateId,
                        orderIndex = index
                    )
                } ?: existingTemplate.exercises,
                tags = tags ?: existingTemplate.tags,
                updatedAt = now
            )

            templates[templateId] = updatedTemplate
            _templateUpdates.emit(updatedTemplate.trainerId to templates.values.filter { it.trainerId == updatedTemplate.trainerId })

            Result.success(updatedTemplate)
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar plantilla")
        }
    }

    override suspend fun deleteTemplate(templateId: String): Result<Unit> {
        return try {
            val template = templates[templateId]
            if (template != null) {
                templates.remove(templateId)
                _templateUpdates.emit(template.trainerId to templates.values.filter { it.trainerId == template.trainerId })
                Result.success(Unit)
            } else {
                Result.error(
                    IllegalArgumentException("Template not found"),
                    "Plantilla no encontrada"
                )
            }
        } catch (e: Exception) {
            Result.error(e, "Error al eliminar plantilla")
        }
    }

    override suspend fun assignTemplate(
        templateId: String,
        trainerId: String,
        clientIds: List<String>?,
        groupIds: List<String>?,
        scheduledDate: Instant,
        notes: String?
    ): Result<List<TemplateAssignment>> {
        return try {
            val template = templates[templateId]
            if (template == null) {
                return Result.error(
                    IllegalArgumentException("Template not found"),
                    "Plantilla no encontrada"
                )
            }

            val now = Clock.System.now()
            val createdAssignments = mutableListOf<TemplateAssignment>()

            // Create assignments for individual clients
            clientIds?.forEach { clientId ->
                val assignmentId = generateId()
                val assignment = TemplateAssignment(
                    id = assignmentId,
                    templateId = templateId,
                    trainerId = trainerId,
                    clientId = clientId,
                    groupId = null,
                    scheduledDate = scheduledDate,
                    notes = notes,
                    createdAt = now
                )
                assignments[assignmentId] = assignment
                createdAssignments.add(assignment)
            }

            // Create assignments for groups
            groupIds?.forEach { groupId ->
                val assignmentId = generateId()
                val assignment = TemplateAssignment(
                    id = assignmentId,
                    templateId = templateId,
                    trainerId = trainerId,
                    clientId = null,
                    groupId = groupId,
                    scheduledDate = scheduledDate,
                    notes = notes,
                    createdAt = now
                )
                assignments[assignmentId] = assignment
                createdAssignments.add(assignment)
            }

            Result.success(createdAssignments)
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
            val template = templates[templateId]
            if (template == null) {
                return Result.error(
                    IllegalArgumentException("Template not found"),
                    "Plantilla no encontrada"
                )
            }

            // Convert template exercises to training exercises
            val trainingExercises = template.exercises.map { templateExercise ->
                TrainingExercise(
                    id = generateId(),
                    trainingId = "", // Will be set by createTraining
                    physicalTestId = templateExercise.physicalTestId,
                    targetValue = templateExercise.targetValue,
                    sets = templateExercise.sets,
                    repetitions = templateExercise.repetitions,
                    notes = templateExercise.notes,
                    orderIndex = templateExercise.orderIndex
                )
            }

            // Create training using TrainingRepository
            val description = buildString {
                append(template.description)
                if (!notes.isNullOrBlank()) {
                    append("\n\nNotas: $notes")
                }
                append("\n\nCreado desde plantilla: ${template.name}")
            }

            trainingRepository.createTraining(
                clientId = clientId,
                trainerId = template.trainerId,
                groupId = null,
                trainingType = TrainingType.FREE,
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

    override fun observeTemplates(trainerId: String): Flow<Result<List<TrainingTemplate>>> = flow {
        // Emitir el resultado inicial
        emit(getTemplatesForTrainer(trainerId))

        // Observar cambios futuros
        _templateUpdates.collect { (updatedTrainerId, templates) ->
            if (updatedTrainerId == trainerId) {
                emit(Result.success(templates))
            }
        }
    }

    private fun generateId(): String {
        return "temp_${Clock.System.now().toEpochMilliseconds()}_${Random.nextInt(1000, 9999)}"
    }
}
