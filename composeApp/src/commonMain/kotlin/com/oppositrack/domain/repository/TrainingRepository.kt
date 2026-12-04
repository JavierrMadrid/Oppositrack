package com.oppositrack.domain.repository

import com.oppositrack.core.util.PagedResult
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/**
 * Repository for training operations
 */
interface TrainingRepository {

    /**
     * Get trainings for a specific client with lightweight summaries.
     *
     * Los items traen [Training.exerciseCount] pero no [Training.exercises],
     * comentarios ni adjuntos. Usa [getTrainingById] para el detalle completo.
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
     * Get trainings created by a trainer (metadatos + exerciseCount, sin detalle).
     */
    suspend fun getTrainingsForTrainer(trainerId: String): Result<List<Training>>

    /**
     * Lightweight: get all trainings for a list of clients in a single batch query.
     * Includes self-created trainings (trainer_id IS NULL) and returns
     * [Training.exerciseCount] without full exercise/comment/attachment data.
     * Used by trainer calendar to show client self-assigned trainings.
     */
    suspend fun getTrainingsForClients(clientIds: List<String>): Result<List<Training>>

    /**
     * P-18 · versión ligera de [getTrainingsForClients]: entrenamientos de
     * varios clientes en **una sola consulta**, sin ejercicios, comentarios ni
     * adjuntos.
     *
     * Es la lectura que necesita el pulso de grupo para contar sesiones de hoy
     * y completadas del reto sin cargar el detalle de cada entrenamiento.
     * Lista vacía → éxito con lista vacía. Incluye las notas (NOTE); el
     * consumidor decide si las ignora.
     */
    suspend fun getTrainingsForClientsBasic(clientIds: List<String>): Result<List<Training>>

    /**
     * Página del historial de entrenamientos de un cliente.
     *
     * Ordena por fecha descendente y devuelve el total de filas que cumplen el
     * filtro. Cuando [trainingType] es null se excluyen las notas (NOTE).
     * [searchQuery] filtra por título (contiene, sin distinguir mayúsculas).
     *
     * Los items no traen [Training.exercises]; el contador viene en
     * [Training.exerciseCount].
     */
    suspend fun getTrainingsForClientHistoryPage(
        clientId: String,
        groupId: String? = null,
        trainingType: TrainingType? = null,
        searchQuery: String? = null,
        limit: Int = 10,
        offset: Int = 0
    ): Result<PagedResult<Training>>

    /**
     * P-15 · Todos los entrenamientos de un simulacro completo
     * (`simulation_group_id`), en orden de fecha, creacion e id.
     *
     * Devuelve la informacion basica de cada entrenamiento (sin ejercicios,
     * comentarios ni adjuntos). Sirve para resolver el cliente dueno del
     * simulacro antes de generar su informe post-simulacro. Lista vacia si el
     * grupo no existe o no es visible para la sesion; no es un error.
     */
    suspend fun getTrainingsForSimulationGroup(
        simulationGroupId: String
    ): Result<List<Training>>

    /**
     * Entrenamientos de un grupo cuya fecha cae en [start, endExclusive).
     *
     * Carga los ejercicios completos en una consulta batch: es la lectura que
     * necesita P-12 para duplicar una semana de grupo conservando sus
     * ejercicios. Devuelve lista vacía si el grupo no tiene entrenamientos en
     * el rango (no es un error).
     */
    suspend fun getTrainingsForGroupInRange(
        groupId: String,
        start: Instant,
        endExclusive: Instant
    ): Result<List<Training>>

    /**
     * Get training by ID
     */
    suspend fun getTrainingById(trainingId: String): Result<Training>

    /**
     * Create a new training.
     *
     * [simulationGroupId] groups the TEST_SIMULATION trainings of a full
     * simulation (F-03). Null for standalone trainings.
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
        color: String? = null,
        simulationGroupId: String? = null
    ): Result<Training>

    /**
     * Crea varios entrenamientos con un único insert (y sus ejercicios con
     * otro), pensado para P-12.
     *
     * Semántica:
     * - es todo o nada: si falla el insert, no se crea ninguna fila;
     * - respeta [NewTraining.status] (por defecto SCHEDULED);
     * - no copia sesión, feedback, comentarios, adjuntos ni resultados;
     * - no envía notificaciones in-app (el caso de uso decide si avisa).
     *
     * Lista vacía → éxito con lista vacía.
     */
    suspend fun createTrainingsBatch(trainings: List<NewTraining>): Result<List<Training>>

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
     * Update the post-session feedback of a training (F-09, P-04).
     *
     * All fields are written explicitly, so passing null clears them:
     * - [rpe]: effort 1-10, or null to clear.
     * - [sessionNotes]: wellness notes, or null to clear.
     * - [sleepQuality]: sleep 1-5 (1 = muy malo, 5 = muy bueno), or null.
     * - [painLevel]: pain 1-5 (1 = sin dolor, 5 = mucho dolor), or null.
     * - [energyLevel]: energy 1-5 (1 = agotado, 5 = con mucha energía), or null.
     *
     * The three check-in values default to null so existing callers keep
     * compiling.
     */
    suspend fun updateTrainingFeedback(
        trainingId: String,
        rpe: Int?,
        sessionNotes: String?,
        sleepQuality: Int? = null,
        painLevel: Int? = null,
        energyLevel: Int? = null
    ): Result<Training>

    /**
     * Start a training session (F-08). Sets status IN_PROGRESS and started_at
     * the first time; calling it again on an already started session is a no-op.
     * Completed/missed/cancelled trainings cannot be started.
     */
    suspend fun startTrainingSession(trainingId: String): Result<Training>

    /**
     * Mark/unmark one exercise as done during a session (F-08).
     * Updates only that row, so exercise ids stay stable while the session runs.
     */
    suspend fun setExerciseCompleted(
        trainingId: String,
        exerciseId: String,
        completed: Boolean
    ): Result<TrainingExercise>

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
     * Sube un adjunto a la sesión (P-17).
     *
     * El fichero va al bucket privado `training-attachments` con la ruta
     * `{trainingId}/{uuid}.{ext}`. Se guardan [mimeType], [durationSeconds] y
     * `storage_path`; el [Attachment.fileUrl] devuelto ya es una URL firmada
     * temporal (1 h), nunca una URL pública.
     *
     * [mimeType] permite validar y fijar el Content-Type del objeto; si es null
     * se deduce de la extensión. [durationSeconds] es la duración conocida del
     * audio o vídeo (1..60 s) o null si el cliente no la conoce.
     */
    suspend fun addAttachment(
        trainingId: String,
        uploadedBy: String,
        fileName: String,
        fileData: ByteArray,
        fileType: AttachmentType,
        mimeType: String? = null,
        durationSeconds: Int? = null
    ): Result<Attachment>

    /**
     * Adjuntos de una sesión con [Attachment.fileUrl] resuelta a URL firmada
     * (1 h). Lista vacía si la sesión no tiene adjuntos o no es visible.
     */
    suspend fun getAttachments(trainingId: String): Result<List<Attachment>>

    /**
     * Borra un adjunto (fila y objeto de Storage).
     *
     * La RLS solo permite al uploader o al entrenador del training; si la fila
     * no es visible o no se puede borrar, devuelve error. El borrado del objeto
     * es best-effort después de borrar la fila.
     */
    suspend fun deleteAttachment(attachmentId: String): Result<Unit>

    /**
     * Observe trainings for real-time updates (for clients).
     *
     * **No emite un valor inicial**: solo actualizaciones posteriores a
     * crear/editar/eliminar. Las pantallas que lo consumen deben hacer su carga
     * inicial con [getTrainingsForClient] o [getTrainingsForClientBasic].
     */
    fun observeTrainings(clientId: String): Flow<Result<List<Training>>>

    /**
     * Observe trainings for real-time updates (for trainers).
     *
     * **No emite un valor inicial**: solo actualizaciones posteriores. La carga
     * inicial corresponde a [getTrainingsForTrainer].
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
