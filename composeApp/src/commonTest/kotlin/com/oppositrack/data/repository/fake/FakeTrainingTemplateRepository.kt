package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.TemplateExercise
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingExercise
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingTemplate
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.repository.TrainingTemplateRepository
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Fake in-memory minimo de TrainingTemplateRepository.
 *
 * Implementa la lectura de plantillas (P-09) y la asignación (P-12), incluida
 * la resolución configurable de miembros por grupo y el fallo por fecha. El
 * resto devuelve un error de "no soportado" para que una dependencia
 * accidental se note en test.
 */
class FakeTrainingTemplateRepository : TrainingTemplateRepository {

    private val templates = mutableListOf<TrainingTemplate>()

    /** P-12 · últimas plantillas asignadas y fechas que deben fallar. */
    var assignCalls = 0
    var failAssignDates: Set<Instant> = emptySet()

    /** Miembros activos por grupo, solo para resolver groupIds en los tests. */
    var groupMembers: Map<String, List<String>> = emptyMap()

    /** Fechas pedidas (una por llamada) y entrenamientos generados. */
    val assignedDates = mutableListOf<Instant>()
    val createdTrainings = mutableListOf<Training>()

    private var nextTrainingId = 1
    private var nextExerciseId = 1

    override suspend fun getTemplatesForTrainer(
        trainerId: String
    ): Result<List<TrainingTemplate>> = Result.success(
        templates.filter { it.trainerId == trainerId }.sortedByDescending { it.createdAt }
    )

    override suspend fun getTemplateById(templateId: String): Result<TrainingTemplate> {
        val template = templates.firstOrNull { it.id == templateId }
        return if (template != null) {
            Result.success(template)
        } else {
            Result.error(IllegalStateException("Not found"), "Plantilla no encontrada")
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
    ): Result<TrainingTemplate> = unsupported()

    override suspend fun updateTemplate(
        templateId: String,
        name: String?,
        description: String?,
        category: TemplateCategory?,
        difficulty: TemplateDifficulty?,
        estimatedDuration: Int?,
        exercises: List<TemplateExercise>?,
        tags: List<String>?
    ): Result<TrainingTemplate> = unsupported()

    override suspend fun deleteTemplate(templateId: String): Result<Unit> = unsupported()

    override suspend fun assignTemplate(
        templateId: String,
        trainerId: String,
        clientIds: List<String>?,
        groupIds: List<String>?,
        scheduledDate: Instant,
        notes: String?
    ): Result<List<Training>> {
        assignCalls++
        if (scheduledDate in failAssignDates) {
            return Result.error(
                IllegalStateException("Fecha simulada como fallida"),
                "No se pudo asignar la plantilla en esa fecha"
            )
        }

        val template = templates.firstOrNull { it.id == templateId }
            ?: return Result.error(IllegalStateException("Not found"), "Plantilla no encontrada")

        val targets = linkedMapOf<String, String?>()
        clientIds.orEmpty()
            .filter { it.isNotBlank() }
            .forEach { if (!targets.containsKey(it)) targets[it] = null }
        groupIds.orEmpty()
            .filter { it.isNotBlank() }
            .forEach { groupId ->
                groupMembers[groupId].orEmpty().forEach { clientId ->
                    if (!targets.containsKey(clientId)) targets[clientId] = groupId
                }
            }

        if (targets.isEmpty()) {
            return Result.error(
                IllegalStateException("No targets"),
                "No se pudieron crear entrenamientos"
            )
        }

        assignedDates.add(scheduledDate)
        val trainings = targets.map { (clientId, groupId) ->
            buildTrainingFromTemplate(template, clientId, groupId, scheduledDate, notes)
        }
        createdTrainings.addAll(trainings)
        return Result.success(trainings)
    }

    override suspend fun createTrainingFromTemplate(
        templateId: String,
        clientId: String,
        scheduledDate: Instant,
        notes: String?,
        groupId: String?
    ): Result<Training> {
        val template = templates.firstOrNull { it.id == templateId }
            ?: return Result.error(IllegalStateException("Not found"), "Plantilla no encontrada")

        return Result.success(
            buildTrainingFromTemplate(template, clientId, groupId, scheduledDate, notes)
        )
    }

    private fun buildTrainingFromTemplate(
        template: TrainingTemplate,
        clientId: String,
        groupId: String?,
        scheduledDate: Instant,
        notes: String?
    ): Training {
        val trainingId = "fake-assigned-" + nextTrainingId++
        val now = Clock.System.now()
        val description = buildString {
            append(template.description)
            if (!notes.isNullOrBlank()) {
                append("\n\nNotas: ")
                append(notes)
            }
            append("\n\nCreado desde plantilla: ")
            append(template.name)
        }
        val exercises = template.exercises.map { exercise ->
            TrainingExercise(
                id = "fake-assigned-exercise-" + nextExerciseId++,
                trainingId = trainingId,
                exerciseName = exercise.exerciseName,
                sets = exercise.sets,
                repetitions = exercise.repetitions,
                notes = exercise.notes,
                orderIndex = exercise.orderIndex
            )
        }
        return Training(
            id = trainingId,
            clientId = clientId,
            trainerId = template.trainerId,
            groupId = groupId,
            trainingType = TrainingType.TRAINER_ASSIGNED,
            title = template.name,
            description = description,
            templateId = template.id,
            difficulty = template.difficulty,
            category = template.category,
            estimatedDuration = template.estimatedDuration,
            scheduledDate = scheduledDate,
            status = TrainingStatus.SCHEDULED,
            exercises = exercises,
            exerciseCount = exercises.size,
            createdAt = now,
            updatedAt = now
        )
    }

    override fun observeTemplates(trainerId: String): Flow<Result<List<TrainingTemplate>>> =
        flow { emit(getTemplatesForTrainer(trainerId)) }

    private fun <T> unsupported(): Result<T> = Result.error(
        UnsupportedOperationException("Operación no soportada por el fake"),
        "Operación no soportada por el fake"
    )

    fun seed(template: TrainingTemplate) {
        templates.add(template)
    }

    fun clear() {
        templates.clear()
        assignCalls = 0
        failAssignDates = emptySet()
        groupMembers = emptyMap()
        assignedDates.clear()
        createdTrainings.clear()
        nextTrainingId = 1
        nextExerciseId = 1
    }
}
