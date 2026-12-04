package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.PagedResult
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.*
import com.oppositrack.domain.repository.TrainingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Fake implementation of TrainingRepository for testing.
 * No database connection required — all data stored in memory.
 */
class FakeTrainingRepository : TrainingRepository {

    // In-memory storage
    private val trainings = mutableListOf<Training>()
    private val exercises = mutableListOf<TrainingExercise>()
    private val comments = mutableListOf<Comment>()
    private val attachments = mutableListOf<Attachment>()

    // Auto-increment ID generators
    private var nextTrainingId = 1
    private var nextExerciseId = 1
    private var nextCommentId = 1
    private var nextAttachmentId = 1

    /** P-06 · fuerza un error al publicar comentarios en los tests de UI. */
    var failAddComment: Boolean = false

    /** P-11 · llamadas batch y error simulado, para probar la carga sin N+1. */
    var getTrainingsForClientsCalls = 0
    var failGetTrainingsForClients: Throwable? = null

    /** P-18 · llamadas batch ligeras y error simulado. */
    var getTrainingsForClientsBasicCalls = 0
    var failGetTrainingsForClientsBasic: Throwable? = null

    /** P-12 · llamadas al insert en lote y error simulado. */
    var createTrainingsBatchCalls = 0
    var failCreateTrainingsBatch: Throwable? = null

    /**
     * P-17 · usuario de la sesión simulada. Se usa para autorizar el borrado
     * como lo haría la RLS (uploader o entrenador del training).
     */
    var currentUserId: String? = null
    var failAddAttachment: Throwable? = null

    init {
        setupSampleData()
    }

    // =========================================================================
    // READ
    // =========================================================================

    override suspend fun getTrainingsForClient(
        clientId: String,
        status: TrainingStatus?
    ): Result<List<Training>> {
        val filtered = trainings
            .filter { it.clientId == clientId }
            .filter { status == null || it.status == status }
            .sortedByDescending { it.scheduledDate }
        return Result.success(filtered.map { loadTrainingWithDetails(it.id) })
    }

    override suspend fun getTrainingsForClientBasic(
        clientId: String,
        status: TrainingStatus?
    ): Result<List<Training>> {
        val filtered = trainings
            .filter { it.clientId == clientId }
            .filter { status == null || it.status == status }
            .sortedByDescending { it.scheduledDate }
        return Result.success(filtered)
    }

    override suspend fun getTrainingsForTrainer(trainerId: String): Result<List<Training>> {
        val filtered = trainings
            .filter { it.trainerId == trainerId }
            .sortedByDescending { it.scheduledDate }
        return Result.success(filtered.map { loadTrainingWithDetails(it.id) })
    }

    override suspend fun getTrainingsForClients(clientIds: List<String>): Result<List<Training>> {
        getTrainingsForClientsCalls++
        failGetTrainingsForClients?.let {
            return Result.error(it, "Error simulado al cargar entrenamientos de clientes")
        }
        val filtered = trainings
            .filter { it.clientId in clientIds }
            .sortedByDescending { it.scheduledDate }
        return Result.success(filtered)
    }

    override suspend fun getTrainingsForClientsBasic(
        clientIds: List<String>
    ): Result<List<Training>> {
        getTrainingsForClientsBasicCalls++
        failGetTrainingsForClientsBasic?.let {
            return Result.error(it, "Error simulado al cargar entrenamientos de clientes")
        }
        if (clientIds.isEmpty()) return Result.success(emptyList())
        val filtered = trainings
            .filter { it.clientId in clientIds }
            .sortedByDescending { it.scheduledDate }
        return Result.success(filtered)
    }

    override suspend fun getTrainingsForSimulationGroup(
        simulationGroupId: String
    ): Result<List<Training>> {
        if (simulationGroupId.isBlank()) return Result.success(emptyList())
        val filtered = trainings
            .filter { it.simulationGroupId == simulationGroupId }
            .sortedWith(compareBy({ it.scheduledDate }, { it.createdAt }, { it.id }))
        return Result.success(filtered)
    }

    override suspend fun getTrainingsForGroupInRange(
        groupId: String,
        start: Instant,
        endExclusive: Instant
    ): Result<List<Training>> {
        if (groupId.isBlank()) return Result.success(emptyList())
        val filtered = trainings
            .filter { it.groupId == groupId }
            .filter { it.scheduledDate >= start && it.scheduledDate < endExclusive }
            .sortedBy { it.scheduledDate }
        return Result.success(filtered.map { loadTrainingWithDetails(it.id) })
    }

    override suspend fun getTrainingsForClientHistoryPage(
        clientId: String,
        groupId: String?,
        trainingType: TrainingType?,
        searchQuery: String?,
        limit: Int,
        offset: Int
    ): Result<PagedResult<Training>> {
        val query = searchQuery?.trim().orEmpty()
        val filtered = trainings
            .filter { it.clientId == clientId }
            .filter { groupId == null || it.groupId == groupId }
            .filter {
                if (trainingType != null) it.trainingType == trainingType
                else it.trainingType != TrainingType.NOTE
            }
            .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) }
            .sortedByDescending { it.scheduledDate }

        val safeLimit = limit.coerceAtLeast(1)
        val safeOffset = offset.coerceAtLeast(0)

        val page = filtered
            .drop(safeOffset)
            .take(safeLimit)
            .map { training ->
                training.copy(
                    exercises = emptyList(),
                    exerciseCount = exercises.count { it.trainingId == training.id }
                )
            }

        return Result.success(PagedResult(items = page, total = filtered.size))
    }

    override suspend fun getTrainingById(trainingId: String): Result<Training> {
        val training = trainings.find { it.id == trainingId }
        return if (training != null) {
            Result.success(loadTrainingWithDetails(trainingId))
        } else {
            Result.error(Exception("Not found"), "Entrenamiento no encontrado")
        }
    }

    // =========================================================================
    // CREATE
    // =========================================================================

    override suspend fun createTraining(
        clientId: String,
        trainerId: String?,
        groupId: String?,
        trainingType: TrainingType,
        title: String,
        description: String?,
        physicalTestId: String?,
        templateId: String?,
        difficulty: TemplateDifficulty?,
        category: TemplateCategory?,
        estimatedDuration: Int?,
        scheduledDate: Instant,
        exercises: List<TrainingExercise>,
        color: String?,
        simulationGroupId: String?
    ): Result<Training> {
        val trainingId = generateTrainingId()
        val now = Clock.System.now()

        val newTraining = Training(
            id = trainingId,
            clientId = clientId,
            trainerId = trainerId,
            groupId = groupId,
            trainingType = trainingType,
            title = title,
            description = description,
            physicalTestId = physicalTestId,
            templateId = templateId,
            difficulty = difficulty,
            category = category,
            estimatedDuration = estimatedDuration,
            color = color,
            simulationGroupId = simulationGroupId,
            scheduledDate = scheduledDate,
            status = TrainingStatus.SCHEDULED,
            exercises = emptyList(),
            comments = emptyList(),
            attachments = emptyList(),
            createdAt = now,
            updatedAt = now,
            completedAt = null
        )

        trainings.add(newTraining)

        exercises.forEach { exercise ->
            this.exercises.add(
                exercise.copy(
                    id = generateExerciseId(),
                    trainingId = trainingId
                )
            )
        }

        return getTrainingById(trainingId)
    }

    override suspend fun createTrainingsBatch(
        trainings: List<NewTraining>
    ): Result<List<Training>> {
        createTrainingsBatchCalls++
        failCreateTrainingsBatch?.let {
            return Result.error(it, "Error simulado al crear entrenamientos en lote")
        }

        val created = mutableListOf<Training>()
        trainings.forEach { draft ->
            val result = createTraining(
                clientId = draft.clientId,
                trainerId = draft.trainerId,
                groupId = draft.groupId,
                trainingType = draft.trainingType,
                title = draft.title,
                description = draft.description,
                physicalTestId = draft.physicalTestId,
                templateId = draft.templateId,
                difficulty = draft.difficulty,
                category = draft.category,
                estimatedDuration = draft.estimatedDuration,
                scheduledDate = draft.scheduledDate,
                exercises = draft.exercises,
                color = draft.color,
                simulationGroupId = draft.simulationGroupId
            )
            if (result is Result.Error) return result
            created.add((result as Result.Success).data)
        }
        return Result.success(created)
    }

    // =========================================================================
    // UPDATE
    // =========================================================================

    override suspend fun updateTraining(
        trainingId: String,
        title: String?,
        description: String?,
        scheduledDate: Instant?,
        status: TrainingStatus?,
        exercises: List<TrainingExercise>?,
        difficulty: TemplateDifficulty?,
        category: TemplateCategory?,
        estimatedDuration: Int?,
        color: String?
    ): Result<Training> {
        val index = trainings.indexOfFirst { it.id == trainingId }
        if (index == -1) {
            return Result.error(Exception("Not found"), "Entrenamiento no encontrado")
        }

        val existing = trainings[index]
        val updated = existing.copy(
            title = title ?: existing.title,
            description = description ?: existing.description,
            scheduledDate = scheduledDate ?: existing.scheduledDate,
            status = status ?: existing.status,
            difficulty = difficulty ?: existing.difficulty,
            category = category ?: existing.category,
            estimatedDuration = estimatedDuration ?: existing.estimatedDuration,
            color = color ?: existing.color,
            updatedAt = Clock.System.now(),
            completedAt = if (status == TrainingStatus.COMPLETED) Clock.System.now() else existing.completedAt
        )

        trainings[index] = updated

        if (exercises != null) {
            this.exercises.removeAll { it.trainingId == trainingId }
            exercises.forEach { exercise ->
                this.exercises.add(
                    exercise.copy(
                        id = if (exercise.id.isEmpty()) generateExerciseId() else exercise.id,
                        trainingId = trainingId
                    )
                )
            }
        }

        return getTrainingById(trainingId)
    }

    override suspend fun updateTrainingFeedback(
        trainingId: String,
        rpe: Int?,
        sessionNotes: String?,
        sleepQuality: Int?,
        painLevel: Int?,
        energyLevel: Int?
    ): Result<Training> {
        val index = trainings.indexOfFirst { it.id == trainingId }
        if (index == -1) {
            return Result.error(Exception("Not found"), "Entrenamiento no encontrado")
        }

        trainings[index] = trainings[index].copy(
            rpe = rpe,
            sessionNotes = sessionNotes,
            sleepQuality = sleepQuality,
            painLevel = painLevel,
            energyLevel = energyLevel,
            updatedAt = Clock.System.now()
        )

        return getTrainingById(trainingId)
    }

    override suspend fun startTrainingSession(trainingId: String): Result<Training> {
        val index = trainings.indexOfFirst { it.id == trainingId }
        if (index == -1) {
            return Result.error(Exception("Not found"), "Entrenamiento no encontrado")
        }

        val existing = trainings[index]
        if (!existing.canBeEdited) {
            return Result.error(
                IllegalStateException("Training not editable"),
                "No se puede iniciar un entrenamiento completado o cancelado"
            )
        }

        val now = Clock.System.now()
        trainings[index] = existing.copy(
            status = TrainingStatus.IN_PROGRESS,
            startedAt = existing.startedAt ?: now,
            updatedAt = now
        )

        return getTrainingById(trainingId)
    }

    override suspend fun setExerciseCompleted(
        trainingId: String,
        exerciseId: String,
        completed: Boolean
    ): Result<TrainingExercise> {
        val index = exercises.indexOfFirst {
            it.id == exerciseId && it.trainingId == trainingId
        }
        if (index == -1) {
            return Result.error(Exception("Not found"), "Ejercicio no encontrado")
        }

        val now = Clock.System.now()
        val updated = exercises[index].copy(
            isCompleted = completed,
            completedAt = if (completed) now else null
        )
        exercises[index] = updated
        return Result.success(updated)
    }

    override suspend fun completeTraining(trainingId: String): Result<Training> {
        return updateTraining(trainingId, status = TrainingStatus.COMPLETED)
    }

    // =========================================================================
    // DELETE
    // =========================================================================

    override suspend fun deleteTraining(trainingId: String): Result<Unit> {
        val removed = trainings.removeAll { it.id == trainingId }
        if (!removed) {
            return Result.error(Exception("Not found"), "Entrenamiento no encontrado")
        }
        exercises.removeAll { it.trainingId == trainingId }
        comments.removeAll { it.trainingId == trainingId }
        attachments.removeAll { it.trainingId == trainingId }
        return Result.success(Unit)
    }

    // =========================================================================
    // COMMENTS
    // =========================================================================

    override suspend fun addComment(
        trainingId: String,
        authorId: String,
        content: String
    ): Result<Comment> {
        trainings.find { it.id == trainingId }
            ?: return Result.error(Exception("Training not found"), "Entrenamiento no encontrado")

        if (failAddComment) {
            return Result.error(
                Exception("Comment not saved"),
                "No se pudo publicar el comentario"
            )
        }

        val newComment = Comment(
            id = generateCommentId(),
            trainingId = trainingId,
            authorId = authorId,
            authorName = "Fake User",
            content = content,
            createdAt = Clock.System.now()
        )
        comments.add(newComment)
        return Result.success(newComment)
    }

    // =========================================================================
    // ATTACHMENTS
    // =========================================================================

    override suspend fun addAttachment(
        trainingId: String,
        uploadedBy: String,
        fileName: String,
        fileData: ByteArray,
        fileType: AttachmentType,
        mimeType: String?,
        durationSeconds: Int?
    ): Result<Attachment> {
        failAddAttachment?.let { return Result.error(it, "Error al añadir adjunto") }

        trainings.find { it.id == trainingId }
            ?: return Result.error(Exception("Training not found"), "Entrenamiento no encontrado")

        val id = generateAttachmentId()
        val storagePath = "$trainingId/$id.${fileName.substringAfterLast('.', "bin")}"
        val newAttachment = Attachment(
            id = id,
            trainingId = trainingId,
            testResultId = null,
            uploadedBy = uploadedBy,
            fileName = fileName,
            fileUrl = "fake-signed://$storagePath",
            fileType = fileType,
            fileSize = fileData.size.toLong(),
            mimeType = mimeType ?: getMimeType(fileName),
            durationSeconds = durationSeconds,
            storagePath = storagePath,
            createdAt = Clock.System.now()
        )
        attachments.add(newAttachment)
        return Result.success(newAttachment)
    }

    override suspend fun getAttachments(trainingId: String): Result<List<Attachment>> {
        return Result.success(attachments.filter { it.trainingId == trainingId })
    }

    override suspend fun deleteAttachment(attachmentId: String): Result<Unit> {
        val attachment = attachments.find { it.id == attachmentId }
            ?: return Result.error(
                NoSuchElementException("Attachment not found"),
                "No se encontró el adjunto o no tienes permiso para borrarlo"
            )

        val training = trainings.find { it.id == attachment.trainingId }
        val currentUser = currentUserId
        val isUploader = currentUser != null && attachment.uploadedBy == currentUser
        val isTrainer = currentUser != null && training?.trainerId == currentUser

        if (currentUser != null && !isUploader && !isTrainer) {
            return Result.error(
                IllegalStateException("Attachment not owned by user"),
                "No tienes permiso para borrar este adjunto"
            )
        }

        attachments.remove(attachment)
        return Result.success(Unit)
    }

    // =========================================================================
    // REALTIME
    // =========================================================================

    // Coherente con el repositorio real: no emite valor inicial, solo cambios.
    // El fake no simula escrituras reactivas, así que no emite nada.
    override fun observeTrainings(clientId: String): Flow<Result<List<Training>>> = emptyFlow()

    override fun observeTrainingsForTrainer(trainerId: String): Flow<Result<List<Training>>> = emptyFlow()

    // =========================================================================
    // TRAINER UNLINK
    // =========================================================================

    override suspend fun clearTrainerFromClientTrainings(
        clientId: String,
        trainerId: String
    ): Result<Unit> {
        val indices = trainings.indices.filter {
            trainings[it].clientId == clientId && trainings[it].trainerId == trainerId
        }
        indices.forEach { i ->
            trainings[i] = trainings[i].copy(trainerId = null)
        }
        return Result.success(Unit)
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private fun loadTrainingWithDetails(trainingId: String): Training {
        val training = trainings.find { it.id == trainingId }!!
        val trainingExercises = exercises.filter { it.trainingId == trainingId }
        return training.copy(
            exercises = trainingExercises,
            comments = comments.filter { it.trainingId == trainingId },
            attachments = attachments.filter { it.trainingId == trainingId },
            exerciseCount = trainingExercises.size
        )
    }

    private fun getMimeType(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "mp4" -> "video/mp4"
            "pdf" -> "application/pdf"
            else -> "application/octet-stream"
        }
    }

    private fun generateTrainingId() = "fake-training-${nextTrainingId++}"
    private fun generateExerciseId() = "fake-exercise-${nextExerciseId++}"
    private fun generateCommentId() = "fake-comment-${nextCommentId++}"
    private fun generateAttachmentId() = "fake-attachment-${nextAttachmentId++}"

    // =========================================================================
    // TEST HELPERS
    // =========================================================================

    private fun setupSampleData() {
        val now = Clock.System.now()

        val training1 = Training(
            id = "fake-training-1",
            clientId = "fake-client-1",
            trainerId = "fake-trainer-1",
            groupId = null,
            trainingType = TrainingType.FREE,
            title = "Morning Cardio Session",
            description = "Cardio training with 1000m run",
            physicalTestId = null,
            scheduledDate = now + 1.days,
            status = TrainingStatus.SCHEDULED,
            exercises = emptyList(),
            comments = emptyList(),
            attachments = emptyList(),
            createdAt = now - 7.days,
            updatedAt = now - 7.days,
            completedAt = null
        )
        trainings.add(training1)

        exercises.add(
            TrainingExercise(
                id = "fake-exercise-1",
                trainingId = "fake-training-1",
                exerciseName = "Carrera 1000m",
                physicalTestId = "fake-physical-test-1",
                targetValue = 220.0,
                sets = 3,
                repetitions = 1,
                notes = "Focus on pacing",
                orderIndex = 1
            )
        )

        val training2 = Training(
            id = "fake-training-2",
            clientId = "fake-client-1",
            trainerId = "fake-trainer-1",
            groupId = null,
            trainingType = TrainingType.TEST_SIMULATION,
            title = "Previous Training Session",
            description = "Completed last week",
            physicalTestId = "fake-physical-test-1",
            scheduledDate = now - 10.days,
            status = TrainingStatus.COMPLETED,
            exercises = emptyList(),
            comments = emptyList(),
            attachments = emptyList(),
            createdAt = now - 14.days,
            updatedAt = now - 10.days,
            completedAt = now - 10.days
        )
        trainings.add(training2)

        comments.add(
            Comment(
                id = "fake-comment-1",
                trainingId = "fake-training-1",
                authorId = "fake-trainer-1",
                authorName = "Fake Trainer",
                content = "Remember to warm up properly!",
                createdAt = now - 6.days
            )
        )

        nextTrainingId = 3
        nextExerciseId = 2
        nextCommentId = 2
        nextAttachmentId = 1
    }

    fun clear() {
        trainings.clear()
        exercises.clear()
        comments.clear()
        attachments.clear()
        nextTrainingId = 1
        nextExerciseId = 1
        nextCommentId = 1
        nextAttachmentId = 1
        getTrainingsForClientsCalls = 0
        failGetTrainingsForClients = null
        getTrainingsForClientsBasicCalls = 0
        failGetTrainingsForClientsBasic = null
        currentUserId = null
        failAddAttachment = null
    }

    /** P-11 · inserta un entrenamiento tal cual, con su estado y RPE. */
    fun seed(training: Training) {
        trainings.add(training)
    }

    fun reset() {
        clear()
        setupSampleData()
    }

    /** P-12 · añade un ejercicio suelto para un entrenamiento sembrado. */
    fun seedExercise(exercise: TrainingExercise) {
        exercises.add(exercise)
    }

    fun getAllTrainings() = trainings.toList()
    fun getExercisesForTraining(trainingId: String) = exercises.filter { it.trainingId == trainingId }
    fun getCommentsForTraining(trainingId: String) = comments.filter { it.trainingId == trainingId }
}
