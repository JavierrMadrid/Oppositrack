package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.*
import com.oppositrack.domain.repository.NotificationRepository
import com.oppositrack.domain.repository.TrainingRepository
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Implementation of TrainingRepository using Supabase
 *
 * Usa SharedFlow para emitir cambios de entrenamientos sin duplicar datos.
 * Single Source of Truth: La base de datos.
 *
 * Sigue el patrón reactivo establecido en UserRepositoryImp.
 *
 * CACHE STRATEGY (MVP):
 * - In-memory cache for training lists
 * - TTL: 1 minute (trainings change frequently)
 * - Cache key: (clientId, status) for precision
 * - Invalidated on create/update/delete operations
 * - Includes cache metrics for monitoring
 */
class TrainingRepositoryImp(
    private val notificationRepository: NotificationRepository
) : TrainingRepository {

    private val supabase = SupabaseClientProvider.client
    private val postgrest = supabase.postgrest

    // Scope for fire-and-forget background work (reactive emissions after writes).
    // Singleton repository → scope lives for the app's lifetime, no leak.
    private val backgroundScope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    // SharedFlow para emitir eventos de cambios en entrenamientos
    private val _trainingUpdates = MutableSharedFlow<Pair<String, List<Training>>>(replay = 0)
    private val _trainerTrainingUpdates = MutableSharedFlow<Pair<String, List<Training>>>(replay = 0)

    // Training cache with TTL (1 minute - trainings change frequently)
    private val trainingCache = mutableMapOf<String, List<Training>>()
    private val trainingCacheTime = mutableMapOf<String, Instant>()
    private val trainingCacheDuration = 1.minutes

    // Cache metrics
    val cacheMetrics = CacheMetrics()

    // =========================================================================
    // READ OPERATIONS
    // =========================================================================

    /**
     * Lightweight fetch — no exercises/comments/attachments.
     * 1 DB query instead of 1 + N×3.
     * Used for reactive emissions and for the monthly calendar grid.
     */
    override suspend fun getTrainingsForClientBasic(
        clientId: String,
        status: TrainingStatus?
    ): Result<List<Training>> = try {
        Result.success(fetchTrainingsBasic(clientId, status))
    } catch (e: Exception) {
        Result.error(e, "Error al cargar entrenamientos")
    }

    private suspend fun fetchTrainingsBasic(
        clientId: String,
        status: TrainingStatus? = null
    ): List<Training> {
        val data = if (status != null) {
            postgrest.from("trainings").select {
                filter {
                    eq("client_id", clientId)
                    eq("status", status.name)
                }
                order(column = "scheduled_date", order = Order.DESCENDING)
            }.decodeList<TrainingData>()
        } else {
            postgrest.from("trainings").select {
                filter { eq("client_id", clientId) }
                order(column = "scheduled_date", order = Order.DESCENDING)
            }.decodeList<TrainingData>()
        }
        return data.map { it.toDomain(emptyList(), emptyList(), emptyList()) }
    }

    override suspend fun getTrainingsForClient(
        clientId: String,
        status: TrainingStatus?
    ): Result<List<Training>> {
        return try {
            // Create cache key: "clientId:status"
            val cacheKey = "$clientId:${status?.name ?: "null"}"

            // Check cache validity
            val now = Clock.System.now()
            val cachedTrainings = trainingCache[cacheKey]
            val cacheTime = trainingCacheTime[cacheKey]

            if (cachedTrainings != null && cacheTime != null && (now - cacheTime) < trainingCacheDuration) {
                cacheMetrics.recordHit()
                return Result.success(cachedTrainings)
            }

            // Cache miss - fetch from database
            cacheMetrics.recordMiss()

            val trainingsData = if (status != null) {
                postgrest
                    .from("trainings")
                    .select {
                        filter {
                            eq("client_id", clientId)
                            eq("status", status.name)
                        }
                        order(column = "scheduled_date", order = Order.DESCENDING)
                    }
                    .decodeList<TrainingData>()
            } else {
                postgrest
                    .from("trainings")
                    .select {
                        filter {
                            eq("client_id", clientId)
                        }
                        order(column = "scheduled_date", order = Order.DESCENDING)
                    }
                    .decodeList<TrainingData>()
            }

            val trainings = loadTrainingsWithDetailsBatch(trainingsData)

            // Update cache
            trainingCache[cacheKey] = trainings
            trainingCacheTime[cacheKey] = now

            Result.success(trainings)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar entrenamientos del cliente")
        }
    }

    override suspend fun getTrainingsForTrainer(trainerId: String): Result<List<Training>> {
        return try {
            val trainingsData = postgrest
                .from("trainings")
                .select {
                    filter {
                        eq("trainer_id", trainerId)
                    }
                    order(column = "scheduled_date", order = Order.DESCENDING)
                }
                .decodeList<TrainingData>()

            val trainings = loadTrainingsWithDetailsBatch(trainingsData)
            Result.success(trainings)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar entrenamientos del entrenador")
        }
    }

    override suspend fun getTrainingsForClients(clientIds: List<String>): Result<List<Training>> {
        if (clientIds.isEmpty()) return Result.success(emptyList())
        return try {
            val trainingsData = postgrest
                .from("trainings")
                .select {
                    filter { isIn("client_id", clientIds) }
                    order(column = "scheduled_date", order = Order.DESCENDING)
                }
                .decodeList<TrainingData>()
            val trainings = loadTrainingsWithDetailsBatch(trainingsData)
            Result.success(trainings)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar entrenamientos de clientes")
        }
    }

    override suspend fun getTrainingById(trainingId: String): Result<Training> {
        return try {
            val trainingData = postgrest
                .from("trainings")
                .select {
                    filter {
                        eq("id", trainingId)
                    }
                }
                .decodeSingle<TrainingData>()

            val training = loadTrainingWithDetails(trainingData)
            Result.success(training)
        } catch (e: Exception) {
            Result.error(e, "Error al cargar entrenamiento")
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
        exercises: List<TrainingExercise>,
        color: String?,
        simulationGroupId: String?
    ): Result<Training> {
        return try {
            // Create training record
            val newTraining = TrainingInsert(
                clientId = clientId,
                trainerId = trainerId,
                groupId = groupId,
                trainingType = trainingType.name,
                title = title,
                description = description,
                physicalTestId = physicalTestId,
                templateId = templateId,
                difficulty = difficulty?.name,
                category = category?.name,
                estimatedDuration = estimatedDuration,
                color = color,
                simulationGroupId = simulationGroupId,
                scheduledDate = scheduledDate.toString(),
                status = TrainingStatus.SCHEDULED.name
            )

            val createdTraining = postgrest
                .from("trainings")
                .insert(newTraining) {
                    select()
                }
                .decodeSingle<TrainingData>()

            // Create training exercises
            if (exercises.isNotEmpty()) {
                val exercisesInsert = exercises.map { exercise ->
                    TrainingExerciseInsert(
                        trainingId = createdTraining.id,
                        exerciseName = exercise.exerciseName,
                        physicalTestId = exercise.physicalTestId,
                        targetValue = exercise.targetValue,
                        sets = exercise.sets,
                        repetitions = exercise.repetitions,
                        notes = exercise.notes,
                        orderIndex = exercise.orderIndex
                    )
                }

                postgrest
                    .from("training_exercises")
                    .insert(exercisesInsert)
            }

            val training = loadTrainingWithDetails(createdTraining)

            // Emit client update synchronously so Home/Calendar are fresh before navigation.
            emitTrainingUpdate(clientId)
            if (trainerId != null) {
                backgroundScope.launch {
                    emitTrainerTrainingUpdate(trainerId)
                    // Only notify when NOT a note and NOT from a template
                    // Notes are personal annotations and should not generate notifications
                    if (trainingType != TrainingType.NOTE && templateId == null) {
                        notificationRepository.createNotificationsForClients(
                            clientIds = listOf(clientId),
                            type = NotificationType.TRAINING_ASSIGNED,
                            title = "Nuevo entrenamiento asignado",
                            message = "Tu entrenador te ha asignado: $title",
                            relatedEntityId = training.id
                        )
                    }
                }
            }

            Result.success(training)
        } catch (e: Exception) {
            Result.error(e, "Error al crear entrenamiento")
        }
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
        estimatedDuration: Int?,
        color: String?
    ): Result<Training> {
        return try {
            val now = Clock.System.now()

            // Build update body with only non-null values using JsonObject
            // (JsonObject is fully serializable in KMP, unlike Map<String, Any>)
            val updateData = buildJsonObject {
                title?.let { put("title", it) }
                description?.let { put("description", it) }
                scheduledDate?.let { put("scheduled_date", it.toString()) }
                status?.let { put("status", it.name) }
                difficulty?.let { put("difficulty", it.name) }
                category?.let { put("category", it.name) }
                estimatedDuration?.let { put("estimated_duration", it) }
                color?.let { put("color", it) }

                // Always update these fields
                put("updated_at", now.toString())
                if (status == TrainingStatus.COMPLETED) {
                    put("completed_at", now.toString())
                }
            }

            val updatedTraining = postgrest
                .from("trainings")
                .update(updateData) {
                    filter {
                        eq("id", trainingId)
                    }
                    select()
                }
                .decodeSingle<TrainingData>()

            // Update exercises if provided
            if (exercises != null) {
                // Delete existing exercises
                postgrest
                    .from("training_exercises")
                    .delete {
                        filter {
                            eq("training_id", trainingId)
                        }
                    }

                // Insert new exercises
                if (exercises.isNotEmpty()) {
                    val exercisesInsert = exercises.map { exercise ->
                        TrainingExerciseInsert(
                            trainingId = trainingId,
                            exerciseName = exercise.exerciseName,
                            physicalTestId = exercise.physicalTestId,
                            targetValue = exercise.targetValue,
                            sets = exercise.sets,
                            repetitions = exercise.repetitions,
                            notes = exercise.notes,
                            orderIndex = exercise.orderIndex
                        )
                    }

                    postgrest
                        .from("training_exercises")
                        .insert(exercisesInsert)
                }
            }

            val training = loadTrainingWithDetails(updatedTraining)

            // Fire-and-forget: emit reactive updates without blocking the update result.
            backgroundScope.launch {
                emitTrainingUpdate(training.clientId)
                if (training.trainerId != null) emitTrainerTrainingUpdate(training.trainerId)
            }

            Result.success(training)
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar entrenamiento")
        }
    }

    override suspend fun updateTrainingFeedback(
        trainingId: String,
        rpe: Int?,
        sessionNotes: String?
    ): Result<Training> {
        return try {
            val now = Clock.System.now()

            // Explicit JSON nulls so the client can clear both fields.
            val updateData = buildJsonObject {
                put("rpe", rpe?.let { JsonPrimitive(it) } ?: JsonNull)
                put("session_notes", sessionNotes?.let { JsonPrimitive(it) } ?: JsonNull)
                put("updated_at", now.toString())
            }

            val updatedTraining = postgrest
                .from("trainings")
                .update(updateData) {
                    filter {
                        eq("id", trainingId)
                    }
                    select()
                }
                .decodeSingle<TrainingData>()

            val training = loadTrainingWithDetails(updatedTraining)

            // Drop the stale list before returning and refresh observers.
            invalidateTrainingCache(training.clientId)
            backgroundScope.launch {
                emitTrainingUpdate(training.clientId)
                if (training.trainerId != null) emitTrainerTrainingUpdate(training.trainerId)
            }

            Result.success(training)
        } catch (e: Exception) {
            Result.error(e, "Error al guardar el feedback del entrenamiento")
        }
    }

    // =========================================================================
    // SESSION OPERATIONS (F-08)
    // =========================================================================

    override suspend fun startTrainingSession(trainingId: String): Result<Training> {
        return try {
            val current = getTrainingById(trainingId)
            if (current is Result.Error) return current
            val training = (current as Result.Success).data

            if (!training.canBeEdited) {
                return Result.error(
                    IllegalStateException("Training not editable"),
                    "No se puede iniciar un entrenamiento completado o cancelado"
                )
            }

            // Idempotent: already started, nothing to write.
            if (training.startedAt != null && training.status == TrainingStatus.IN_PROGRESS) {
                return Result.success(training)
            }

            val now = Clock.System.now()
            val updateData = buildJsonObject {
                put("status", TrainingStatus.IN_PROGRESS.name)
                if (training.startedAt == null) {
                    put("started_at", now.toString())
                }
                put("updated_at", now.toString())
            }

            val updated = postgrest
                .from("trainings")
                .update(updateData) {
                    filter {
                        eq("id", trainingId)
                    }
                    select()
                }
                .decodeSingle<TrainingData>()

            val result = loadTrainingWithDetails(updated)

            invalidateTrainingCache(result.clientId)
            backgroundScope.launch {
                emitTrainingUpdate(result.clientId)
                if (result.trainerId != null) emitTrainerTrainingUpdate(result.trainerId)
            }

            Result.success(result)
        } catch (e: Exception) {
            Result.error(e, "Error al iniciar la sesión")
        }
    }

    override suspend fun setExerciseCompleted(
        trainingId: String,
        exerciseId: String,
        completed: Boolean
    ): Result<TrainingExercise> {
        return try {
            val now = Clock.System.now()
            val updateData = buildJsonObject {
                put("is_completed", completed)
                put(
                    "completed_at",
                    if (completed) JsonPrimitive(now.toString()) else JsonNull
                )
            }

            val exercise = postgrest
                .from("training_exercises")
                .update(updateData) {
                    filter {
                        eq("id", exerciseId)
                        eq("training_id", trainingId)
                    }
                    select()
                }
                .decodeSingle<TrainingExerciseData>()

            Result.success(exercise.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al actualizar el ejercicio de la sesión")
        }
    }

    override suspend fun completeTraining(trainingId: String): Result<Training> {
        return updateTraining(
            trainingId = trainingId,
            status = TrainingStatus.COMPLETED
        )
    }

    // =========================================================================
    // DELETE OPERATIONS
    // =========================================================================

    override suspend fun clearTrainerFromClientTrainings(
        clientId: String,
        trainerId: String
    ): Result<Unit> {
        return try {
            val updateData = buildJsonObject {
                put("trainer_id", null as String?)
                put("updated_at", Clock.System.now().toString())
            }

            postgrest
                .from("trainings")
                .update(updateData) {
                    filter {
                        eq("client_id", clientId)
                        eq("trainer_id", trainerId)
                    }
                }

            // Invalidate caches so both sides see fresh data
            invalidateTrainingCache(clientId)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al desvincular entrenamientos del entrenador")
        }
    }

    override suspend fun deleteTraining(trainingId: String): Result<Unit> {
        return try {
            // Obtener clientId y trainerId antes de eliminar para emitir actualización
            val trainingResult = getTrainingById(trainingId)
            val clientId = if (trainingResult is Result.Success) {
                trainingResult.data.clientId
            } else null
            val trainerId = if (trainingResult is Result.Success) {
                trainingResult.data.trainerId
            } else null

            postgrest
                .from("trainings")
                .delete {
                    filter {
                        eq("id", trainingId)
                    }
                }

            // Fire-and-forget
            backgroundScope.launch {
                clientId?.let { emitTrainingUpdate(it) }
                trainerId?.let { emitTrainerTrainingUpdate(it) }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "Error al eliminar entrenamiento")
        }
    }

    // =========================================================================
    // COMMENTS OPERATIONS
    // =========================================================================

    override suspend fun addComment(
        trainingId: String,
        authorId: String,
        content: String
    ): Result<Comment> {
        return try {
            val newComment = CommentInsert(
                trainingId = trainingId,
                authorId = authorId,
                content = content
            )

            val commentData = postgrest
                .from("comments")
                .insert(newComment) {
                    select()
                }
                .decodeSingle<CommentData>()

            // Fetch author name from profiles
            val authorNames = batchFetchAuthorNames(listOf(authorId))
            val authorName = authorNames[authorId] ?: "Usuario"

            Result.success(commentData.toDomain(authorName))
        } catch (e: Exception) {
            Result.error(e, "Error al añadir comentario")
        }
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
        return try {
            // Upload file to Supabase Storage
            val bucket = "training-attachments"
            val filePath = "$trainingId/$fileName"

            supabase.storage
                .from(bucket)
                .upload(filePath, fileData)

            // Get public URL
            val fileUrl = supabase.storage
                .from(bucket)
                .publicUrl(filePath)

            // Create attachment record
            val newAttachment = AttachmentInsert(
                trainingId = trainingId,
                testResultId = null,
                uploadedBy = uploadedBy,
                fileName = fileName,
                fileUrl = fileUrl,
                fileType = fileType.name,
                fileSize = fileData.size.toLong(),
                mimeType = getMimeType(fileName)
            )

            val attachmentData = postgrest
                .from("attachments")
                .insert(newAttachment) {
                    select()
                }
                .decodeSingle<AttachmentData>()

            Result.success(attachmentData.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al añadir adjunto")
        }
    }

    // =========================================================================
    // REALTIME OPERATIONS
    // =========================================================================

    override fun observeTrainings(clientId: String): Flow<Result<List<Training>>> {
        // Retorna Flow que emite el valor actual + cualquier actualización futura
        return _trainingUpdates
            .filter { it.first == clientId }
            .map { Result.success(it.second) }
            .onStart {
                val initialTrainings = getTrainingsForClient(clientId)
                if (initialTrainings is Result.Success) {
                    emit(initialTrainings)
                }
            }
    }

    override fun observeTrainingsForTrainer(trainerId: String): Flow<Result<List<Training>>> {
        // Retorna Flow que emite el valor actual + cualquier actualización futura
        return _trainerTrainingUpdates
            .filter { it.first == trainerId }
            .map { Result.success(it.second) }
            .onStart {
                val initialTrainings = getTrainingsForTrainer(trainerId)
                if (initialTrainings is Result.Success) {
                    emit(initialTrainings)
                }
            }
    }

    // =========================================================================
    // PRIVATE HELPER METHODS
    // =========================================================================

    /**
     * Emite evento de actualización de entrenamientos para un cliente
     * Recarga los entrenamientos desde BD y notifica a observadores
     */
    /**
     * Invalidate training cache for a specific client
     * Removes all cache entries for this client (all status filters)
     */
    private fun invalidateTrainingCache(clientId: String) {
        val keysToRemove = trainingCache.keys.filter { it.startsWith("$clientId:") }
        keysToRemove.forEach { key ->
            trainingCache.remove(key)
            trainingCacheTime.remove(key)
        }
    }

    private suspend fun emitTrainingUpdate(clientId: String) {
        // Invalidate cache before fetching fresh data
        invalidateTrainingCache(clientId)

        val trainingsResult = getTrainingsForClient(clientId)
        if (trainingsResult is Result.Success) {
            _trainingUpdates.emit(clientId to trainingsResult.data)
        }
    }

    private suspend fun emitTrainerTrainingUpdate(trainerId: String) {
        val trainingsResult = getTrainingsForTrainer(trainerId)
        if (trainingsResult is Result.Success) {
            _trainerTrainingUpdates.emit(trainerId to trainingsResult.data)
        }
    }

    // =========================================================================
    // HELPER FUNCTIONS
    // =========================================================================

    /**
     * Loads a training with all its details (exercises, comments, attachments)
     */
    /**
     * Loads exercises, comments and attachments for a single training (3 sequential DB calls).
     * Use [loadTrainingsWithDetailsBatch] when loading multiple trainings.
     */
    private suspend fun loadTrainingWithDetails(trainingData: TrainingData): Training {
        val exercises = loadExercises(trainingData.id)
        val comments = loadComments(trainingData.id)
        val attachments = loadAttachments(trainingData.id)
        return trainingData.toDomain(exercises, comments, attachments)
    }

    /**
     * Batch-loads exercises, comments, and attachments for a list of trainings using
     * 3 parallel IN-clause queries instead of N×3 individual queries (N+1 fix).
     *
     * Before: 50 trainings × 3 queries = 150 DB calls
     * After : 3 parallel DB calls regardless of list size
     */
    private suspend fun loadTrainingsWithDetailsBatch(trainingDataList: List<TrainingData>): List<Training> {
        if (trainingDataList.isEmpty()) return emptyList()
        if (trainingDataList.size == 1) return listOf(loadTrainingWithDetails(trainingDataList.first()))

        val ids = trainingDataList.map { it.id }

        return coroutineScope {
            // Run 3 queries in parallel
            val exercisesDeferred = async {
                try {
                    postgrest.from("training_exercises").select {
                        filter { isIn("training_id", ids) }
                        order(column = "order_index", order = Order.ASCENDING)
                    }.decodeList<TrainingExerciseData>()
                } catch (_: Exception) { emptyList() }
            }
            val commentsDeferred = async {
                try {
                    postgrest.from("comments").select {
                        filter { isIn("training_id", ids) }
                        order(column = "created_at", order = Order.ASCENDING)
                    }.decodeList<CommentData>()
                } catch (_: Exception) { emptyList() }
            }
            val attachmentsDeferred = async {
                try {
                    postgrest.from("training_attachments").select {
                        filter { isIn("training_id", ids) }
                    }.decodeList<AttachmentData>()
                } catch (_: Exception) { emptyList() }
            }

            val allExercises = exercisesDeferred.await().groupBy { it.trainingId }
            val allComments = commentsDeferred.await().groupBy { it.trainingId }
            val allAttachments = attachmentsDeferred.await().groupBy { it.trainingId }

            // Batch-fetch all comment author names in one query
            val allAuthorIds = allComments.values.flatten().map { it.authorId }.distinct()
            val authorNames = batchFetchAuthorNames(allAuthorIds)
            val commentsByTraining = allComments.mapValues { (_, comments) ->
                comments.map { it.toDomain(authorNames[it.authorId] ?: "Usuario") }
            }

            trainingDataList.map { td ->
                td.toDomain(
                    exercises = allExercises[td.id]?.map { it.toDomain() } ?: emptyList(),
                    comments = commentsByTraining[td.id] ?: emptyList(),
                    attachments = allAttachments[td.id]?.map { it.toDomain() } ?: emptyList()
                )
            }
        }
    }

    /**
     * Loads exercises for a training
     */
    @Suppress("SwallowedException")
    private suspend fun loadExercises(trainingId: String): List<TrainingExercise> {
        return try {
            val exercisesData = postgrest
                .from("training_exercises")
                .select {
                    filter {
                        eq("training_id", trainingId)
                    }
                    order(column = "order_index", order = Order.ASCENDING)
                }
                .decodeList<TrainingExerciseData>()

            exercisesData.map { it.toDomain() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Loads comments for a training.
     * Author names are batch-fetched in a single query (1 query for all authors
     * instead of 1 query per comment).
     */
    @Suppress("SwallowedException")
    private suspend fun loadComments(trainingId: String): List<Comment> {
        return try {
            val commentsData = postgrest
                .from("comments")
                .select {
                    filter {
                        eq("training_id", trainingId)
                    }
                    order(column = "created_at", order = Order.ASCENDING)
                }
                .decodeList<CommentData>()

            // Batch-fetch all author names in a single query
            val authorIds = commentsData.map { it.authorId }.distinct()
            val authorNames = batchFetchAuthorNames(authorIds)

            commentsData.map { commentData ->
                commentData.toDomain(authorNames[commentData.authorId] ?: "Usuario")
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Batch-fetches author names for a list of user IDs in a single DB query.
     */
    private suspend fun batchFetchAuthorNames(authorIds: List<String>): Map<String, String> {
        if (authorIds.isEmpty()) return emptyMap()
        return try {
            postgrest
                .from("profiles")
                .select {
                    filter {
                        isIn("id", authorIds)
                    }
                }
                .decodeList<ProfileData>()
                .associate { it.id to (it.fullName ?: "Usuario") }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    /**
     * Loads attachments for a training
     */
    @Suppress("SwallowedException")
    private suspend fun loadAttachments(trainingId: String): List<Attachment> {
        return try {
            val attachmentsData = postgrest
                .from("attachments")
                .select {
                    filter {
                        eq("training_id", trainingId)
                    }
                    order(column = "created_at", order = Order.DESCENDING)
                }
                .decodeList<AttachmentData>()

            attachmentsData.map { it.toDomain() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Gets MIME type from file name
     */
    private fun getMimeType(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "mp4" -> "video/mp4"
            "mov" -> "video/quicktime"
            "pdf" -> "application/pdf"
            else -> "application/octet-stream"
        }
    }

    // =========================================================================
    // PRIVATE DATA CLASSES (Supabase DTOs)
    // =========================================================================

    @Serializable
    private data class TrainingData(
        @SerialName("id") val id: String,
        @SerialName("client_id") val clientId: String,
        @SerialName("trainer_id") val trainerId: String? = null,
        @SerialName("group_id") val groupId: String? = null,
        @SerialName("training_type") val trainingType: String,
        @SerialName("title") val title: String,
        @SerialName("description") val description: String? = null,
        @SerialName("physical_test_id") val physicalTestId: String? = null,
        @SerialName("template_id") val templateId: String? = null,
        @SerialName("difficulty") val difficulty: String? = null,
        @SerialName("category") val category: String? = null,
        @SerialName("estimated_duration") val estimatedDuration: Int? = null,
        @SerialName("color") val color: String? = null,
        @SerialName("scheduled_date") val scheduledDate: String,
        @SerialName("status") val status: String,
        @SerialName("created_at") val createdAt: String,
        @SerialName("updated_at") val updatedAt: String,
        @SerialName("completed_at") val completedAt: String? = null,
        @SerialName("started_at") val startedAt: String? = null,
        @SerialName("rpe") val rpe: Int? = null,
        @SerialName("session_notes") val sessionNotes: String? = null,
        @SerialName("simulation_group_id") val simulationGroupId: String? = null
    ) {
        fun toDomain(
            exercises: List<TrainingExercise>,
            comments: List<Comment>,
            attachments: List<Attachment>
        ): Training {
            return Training(
                id = id,
                clientId = clientId,
                trainerId = trainerId,
                groupId = groupId,
                trainingType = TrainingType.valueOf(trainingType),
                title = title,
                description = description,
                physicalTestId = physicalTestId,
                templateId = templateId,
                difficulty = difficulty?.let { TemplateDifficulty.valueOf(it) },
                category = category?.let { TemplateCategory.valueOf(it) },
                estimatedDuration = estimatedDuration,
                color = color,
                scheduledDate = Instant.parse(scheduledDate),
                status = TrainingStatus.valueOf(status),
                exercises = exercises,
                comments = comments,
                attachments = attachments,
                createdAt = Instant.parse(createdAt),
                updatedAt = Instant.parse(updatedAt),
                completedAt = completedAt?.let { Instant.parse(it) },
                startedAt = startedAt?.let { Instant.parse(it) },
                rpe = rpe,
                sessionNotes = sessionNotes,
                simulationGroupId = simulationGroupId
            )
        }
    }

    @Serializable
    private data class TrainingInsert(
        @SerialName("client_id") val clientId: String,
        @SerialName("trainer_id") val trainerId: String?,
        @SerialName("group_id") val groupId: String?,
        @SerialName("training_type") val trainingType: String,
        @SerialName("title") val title: String,
        @SerialName("description") val description: String?,
        @SerialName("physical_test_id") val physicalTestId: String?,
        @SerialName("template_id") val templateId: String?,
        @SerialName("difficulty") val difficulty: String?,
        @SerialName("category") val category: String?,
        @SerialName("estimated_duration") val estimatedDuration: Int?,
        @SerialName("color") val color: String?,
        @SerialName("simulation_group_id") val simulationGroupId: String? = null,
        @SerialName("scheduled_date") val scheduledDate: String,
        @SerialName("status") val status: String
    )


    @Serializable
    private data class TrainingExerciseData(
        @SerialName("id") val id: String,
        @SerialName("training_id") val trainingId: String,
        @SerialName("exercise_name") val exerciseName: String,
        @SerialName("physical_test_id") val physicalTestId: String? = null,
        @SerialName("target_value") val targetValue: Double? = null,
        @SerialName("sets") val sets: Int? = null,
        @SerialName("repetitions") val repetitions: Int? = null,
        @SerialName("notes") val notes: String? = null,
        @SerialName("order_index") val orderIndex: Int = 0,
        @SerialName("is_completed") val isCompleted: Boolean = false,
        @SerialName("completed_at") val completedAt: String? = null
    ) {
        fun toDomain(): TrainingExercise {
            return TrainingExercise(
                id = id,
                trainingId = trainingId,
                exerciseName = exerciseName,
                physicalTestId = physicalTestId,
                targetValue = targetValue,
                sets = sets,
                repetitions = repetitions,
                notes = notes,
                orderIndex = orderIndex,
                isCompleted = isCompleted,
                completedAt = completedAt?.let { Instant.parse(it) }
            )
        }
    }

    @Serializable
    private data class TrainingExerciseInsert(
        @SerialName("training_id") val trainingId: String,
        @SerialName("exercise_name") val exerciseName: String,
        @SerialName("physical_test_id") val physicalTestId: String? = null,
        @SerialName("target_value") val targetValue: Double?,
        @SerialName("sets") val sets: Int?,
        @SerialName("repetitions") val repetitions: Int?,
        @SerialName("notes") val notes: String?,
        @SerialName("order_index") val orderIndex: Int
    )

    @Serializable
    private data class CommentData(
        @SerialName("id") val id: String,
        @SerialName("training_id") val trainingId: String,
        @SerialName("author_id") val authorId: String,
        @SerialName("content") val content: String,
        @SerialName("created_at") val createdAt: String
    ) {
        fun toDomain(authorName: String): Comment {
            return Comment(
                id = id,
                trainingId = trainingId,
                authorId = authorId,
                authorName = authorName,
                content = content,
                createdAt = Instant.parse(createdAt)
            )
        }
    }

    @Serializable
    private data class CommentInsert(
        @SerialName("training_id") val trainingId: String,
        @SerialName("author_id") val authorId: String,
        @SerialName("content") val content: String
    )

    @Serializable
    private data class AttachmentData(
        @SerialName("id") val id: String,
        @SerialName("training_id") val trainingId: String? = null,
        @SerialName("test_result_id") val testResultId: String? = null,
        @SerialName("uploaded_by") val uploadedBy: String,
        @SerialName("file_name") val fileName: String,
        @SerialName("file_url") val fileUrl: String,
        @SerialName("file_type") val fileType: String,
        @SerialName("file_size") val fileSize: Long? = null,
        @SerialName("mime_type") val mimeType: String? = null,
        @SerialName("created_at") val createdAt: String
    ) {
        fun toDomain(): Attachment {
            return Attachment(
                id = id,
                trainingId = trainingId,
                testResultId = testResultId,
                uploadedBy = uploadedBy,
                fileName = fileName,
                fileUrl = fileUrl,
                fileType = AttachmentType.valueOf(fileType),
                fileSize = fileSize,
                mimeType = mimeType,
                createdAt = Instant.parse(createdAt)
            )
        }
    }

    @Serializable
    private data class AttachmentInsert(
        @SerialName("training_id") val trainingId: String?,
        @SerialName("test_result_id") val testResultId: String?,
        @SerialName("uploaded_by") val uploadedBy: String,
        @SerialName("file_name") val fileName: String,
        @SerialName("file_url") val fileUrl: String,
        @SerialName("file_type") val fileType: String,
        @SerialName("file_size") val fileSize: Long?,
        @SerialName("mime_type") val mimeType: String?
    )

    @Serializable
    private data class ProfileData(
        @SerialName("id") val id: String,
        @SerialName("name") val fullName: String? = null
    )
}
