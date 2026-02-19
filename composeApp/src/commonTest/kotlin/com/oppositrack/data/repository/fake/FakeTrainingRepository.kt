/*
package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.*
import com.oppositrack.domain.repository.TrainingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

*/
/**
 * Fake implementation of TrainingRepository for testing
 * No database connection required - all data stored in memory
 *//*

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

    init {
        setupSampleData()
    }

    // =========================================================================
    // READ OPERATIONS
    // =========================================================================

    override suspend fun getTrainingsForClient(
        clientId: String,
        status: TrainingStatus?
    ): Result<List<Training>> {
        val filtered = trainings
            .filter { it.clientId == clientId }
            .filter { status == null || it.status == status }
            .sortedByDescending { it.scheduledDate }

        val withDetails = filtered.map { loadTrainingWithDetails(it.id) }
        return Result.success(withDetails)
    }

    override suspend fun getTrainingsForTrainer(trainerId: String): Result<List<Training>> {
        val filtered = trainings
            .filter { it.trainerId == trainerId }
            .sortedByDescending { it.scheduledDate }

        val withDetails = filtered.map { loadTrainingWithDetails(it.id) }
        return Result.success(withDetails)
    }

    override suspend fun getTrainingById(trainingId: String): Result<Training> {
        val training = trainings.find { it.id == trainingId }
        return if (training != null) {
            val withDetails = loadTrainingWithDetails(trainingId)
            Result.success(withDetails)
        } else {
            Result.error(Exception("Not found"), "Entrenamiento no encontrado")
        }
    }

    // =========================================================================
    // CREATE OPERATIONS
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
        exercises: List<TrainingExercise>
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
            scheduledDate = scheduledDate,
            status = TrainingStatus.SCHEDULED,
            exercises = emptyList(), // Will be populated below
            comments = emptyList(),
            attachments = emptyList(),
            createdAt = now,
            updatedAt = now,
            completedAt = null
        )

        trainings.add(newTraining)

        // Create exercises
        exercises.forEach { exercise ->
            val newExercise = exercise.copy(
                id = generateExerciseId(),
                trainingId = trainingId
            )
            this.exercises.add(newExercise)
        }

        return getTrainingById(trainingId)
    }

    // =========================================================================
    // UPDATE OPERATIONS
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
        estimatedDuration: Int?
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
            updatedAt = Clock.System.now(),
            completedAt = if (status == TrainingStatus.COMPLETED) Clock.System.now() else existing.completedAt
        )

        trainings[index] = updated

        // Update exercises if provided
        if (exercises != null) {
            // Remove old exercises for this training
            this.exercises.removeAll { it.trainingId == trainingId }

            // Add new exercises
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

    override suspend fun completeTraining(trainingId: String): Result<Training> {
        return updateTraining(trainingId, status = TrainingStatus.COMPLETED)
    }

    // =========================================================================
    // DELETE OPERATIONS
    // =========================================================================

    override suspend fun deleteTraining(trainingId: String): Result<Unit> {
        val removed = trainings.removeAll { it.id == trainingId }
        if (removed) {
            // Cascade delete
            exercises.removeAll { it.trainingId == trainingId }
            comments.removeAll { it.trainingId == trainingId }
            attachments.removeAll { it.trainingId == trainingId }
            return Result.success(Unit)
        }
        return Result.error(Exception("Not found"), "Entrenamiento no encontrado")
    }

    // =========================================================================
    // COMMENTS OPERATIONS
    // =========================================================================

    override suspend fun addComment(
        trainingId: String,
        authorId: String,
        content: String
    ): Result<Comment> {
        val training = trainings.find { it.id == trainingId }
            ?: return Result.error(Exception("Training not found"), "Entrenamiento no encontrado")

        val newComment = Comment(
            id = generateCommentId(),
            trainingId = trainingId,
            authorId = authorId,
            authorName = "Fake User", // Simplified for fake
            content = content,
            createdAt = Clock.System.now()
        )

        comments.add(newComment)
        return Result.success(newComment)
    }

    // =========================================================================
    // ATTACHMENTS OPERATIONS
    // =========================================================================

    override suspend fun addAttachment(
        trainingId: String,
        uploadedBy: String,
        fileName: String,
        fileData: ByteArray,
        fileType: AttachmentType
    ): Result<Attachment> {
        val training = trainings.find { it.id == trainingId }
            ?: return Result.error(Exception("Training not found"), "Entrenamiento no encontrado")

        val newAttachment = Attachment(
            id = generateAttachmentId(),
            trainingId = trainingId,
            testResultId = null,
            uploadedBy = uploadedBy,
            fileName = fileName,
            fileUrl = "fake://storage/$trainingId/$fileName",
            fileType = fileType,
            fileSize = fileData.size.toLong(),
            mimeType = getMimeType(fileName),
            createdAt = Clock.System.now()
        )

        attachments.add(newAttachment)
        return Result.success(newAttachment)
    }

    // =========================================================================
    // REALTIME OPERATIONS
    // =========================================================================

    override fun observeTrainings(clientId: String): Flow<Result<List<Training>>> = flow {
        emit(getTrainingsForClient(clientId))
    }

    override fun observeTrainingsForTrainer(trainerId: String): Flow<Result<List<Training>>> = flow {
        emit(getTrainingsForTrainer(trainerId))
    }

    // =========================================================================
    // HELPER FUNCTIONS
    // =========================================================================

    private fun loadTrainingWithDetails(trainingId: String): Training {
        val training = trainings.find { it.id == trainingId }!!
        val trainingExercises = exercises.filter { it.trainingId == trainingId }
        val trainingComments = comments.filter { it.trainingId == trainingId }
        val trainingAttachments = attachments.filter { it.trainingId == trainingId }

        return training.copy(
            exercises = trainingExercises,
            comments = trainingComments,
            attachments = trainingAttachments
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

        // Create sample training
        val training1 = Training(
            id = "fake-training-1",
            clientId = "fake-client-1",
            trainerId = "fake-trainer-1",
            groupId = null,
            trainingType = TrainingType.FREE,
            title = "Morning Cardio Session",
            description = "Cardio training with 1000m run",
            physicalTestId = null,
            scheduledDate = now.plus(1.days),
            status = TrainingStatus.SCHEDULED,
            exercises = emptyList(),
            comments = emptyList(),
            attachments = emptyList(),
            createdAt = now.minus(7.days),
            updatedAt = now.minus(7.days),
            completedAt = null
        )

        trainings.add(training1)

        // Add exercises
        exercises.add(
            TrainingExercise(
                id = "fake-exercise-1",
                trainingId = "fake-training-1",
                physicalTestId = "fake-physical-test-1",
                targetValue = 220.0,
                sets = 3,
                repetitions = 1,
                notes = "Focus on pacing",
                orderIndex = 1
            )
        )

        // Add completed training
        val training2 = Training(
            id = "fake-training-2",
            clientId = "fake-client-1",
            trainerId = "fake-trainer-1",
            groupId = null,
            trainingType = TrainingType.TEST_SIMULATION,
            title = "Previous Training Session",
            description = "Completed last week",
            physicalTestId = "fake-physical-test-1",
            scheduledDate = now.minus(10.days),
            status = TrainingStatus.COMPLETED,
            exercises = emptyList(),
            comments = emptyList(),
            attachments = emptyList(),
            createdAt = now.minus(14.days),
            updatedAt = now.minus(10.days),
            completedAt = now.minus(10.days)
        )

        trainings.add(training2)

        // Add comment to first training
        comments.add(
            Comment(
                id = "fake-comment-1",
                trainingId = "fake-training-1",
                authorId = "fake-trainer-1",
                authorName = "Fake Trainer",
                content = "Remember to warm up properly!",
                createdAt = now.minus(6.days)
            )
        )

        // Update counters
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
    }

    fun reset() {
        clear()
        setupSampleData()
    }

    // Helpers for testing specific scenarios
    fun getAllTrainings() = trainings.toList()
    fun getExercisesForTraining(trainingId: String) = exercises.filter { it.trainingId == trainingId }
    fun getCommentsForTraining(trainingId: String) = comments.filter { it.trainingId == trainingId }
}
*/
