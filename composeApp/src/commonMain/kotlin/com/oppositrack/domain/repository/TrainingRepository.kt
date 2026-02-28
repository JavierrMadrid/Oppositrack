package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/**
 * Repository for training operations
 */
interface TrainingRepository {

    /**
     * Get trainings for a specific client (with exercises, comments, attachments)
     */
    suspend fun getTrainingsForClient(
        clientId: String,
        status: TrainingStatus? = null
    ): Result<List<Training>>

    /**
     * Lightweight version: basic training fields only (no exercises/comments/attachments).
     * 1 DB query — used for views that don't need detail data (monthly calendar, etc.)
     */
    suspend fun getTrainingsForClientBasic(
        clientId: String,
        status: TrainingStatus? = null
    ): Result<List<Training>>

    /**
     * Get trainings created by a trainer
     */
    suspend fun getTrainingsForTrainer(trainerId: String): Result<List<Training>>

    /**
     * Lightweight: get all trainings for a list of clients in a single batch query.
     * Includes self-created trainings (trainer_id IS NULL).
     * Used by trainer calendar to show client self-assigned trainings.
     */
    suspend fun getTrainingsForClients(clientIds: List<String>): Result<List<Training>>

    /**
     * Get training by ID
     */
    suspend fun getTrainingById(trainingId: String): Result<Training>

    /**
     * Create a new training
     */
    suspend fun createTraining(
        clientId: String,
        trainerId: String?,
        groupId: String?,
        trainingType: TrainingType,
        title: String,
        description: String?,
        physicalTestId: String?,
        templateId: String? = null,
        difficulty: TemplateDifficulty? = null,
        category: TemplateCategory? = null,
        estimatedDuration: Int? = null,
        scheduledDate: Instant,
        exercises: List<TrainingExercise>,
        color: String? = null
    ): Result<Training>

    /**
     * Update training
     */
    suspend fun updateTraining(
        trainingId: String,
        title: String? = null,
        description: String? = null,
        scheduledDate: Instant? = null,
        status: TrainingStatus? = null,
        exercises: List<TrainingExercise>? = null,
        difficulty: TemplateDifficulty? = null,
        category: TemplateCategory? = null,
        estimatedDuration: Int? = null,
        color: String? = null
    ): Result<Training>

    /**
     * Delete training
     */
    suspend fun deleteTraining(trainingId: String): Result<Unit>

    /**
     * Mark training as completed
     */
    suspend fun completeTraining(trainingId: String): Result<Training>

    /**
     * Add comment to training
     */
    suspend fun addComment(
        trainingId: String,
        authorId: String,
        content: String
    ): Result<Comment>

    /**
     * Add attachment to training
     */
    suspend fun addAttachment(
        trainingId: String,
        uploadedBy: String,
        fileName: String,
        fileData: ByteArray,
        fileType: AttachmentType
    ): Result<Attachment>

    /**
     * Observe trainings for real-time updates (for clients)
     */
    fun observeTrainings(clientId: String): Flow<Result<List<Training>>>

    /**
     * Observe trainings for real-time updates (for trainers)
     */
    fun observeTrainingsForTrainer(trainerId: String): Flow<Result<List<Training>>>

    /**
     * Clears the trainer_id field for all trainings belonging to a client that were
     * assigned by a specific trainer. Used when the trainer-client relationship is severed.
     *
     * This makes those trainings invisible to the trainer while keeping them
     * accessible to the client (they are now "self-owned").
     *
     * @param clientId The client whose trainings will be updated
     * @param trainerId The trainer whose reference will be removed
     */
    suspend fun clearTrainerFromClientTrainings(clientId: String, trainerId: String): Result<Unit>
}
