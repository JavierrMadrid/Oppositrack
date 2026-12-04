package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/**
 * Repository for training template operations
 */
interface TrainingTemplateRepository {

    /**
     * Get all templates for a trainer
     */
    suspend fun getTemplatesForTrainer(trainerId: String): Result<List<TrainingTemplate>>

    /**
     * Get template by ID
     */
    suspend fun getTemplateById(templateId: String): Result<TrainingTemplate>

    /**
     * Create a new template
     */
    suspend fun createTemplate(
        trainerId: String,
        name: String,
        description: String,
        category: TemplateCategory,
        difficulty: TemplateDifficulty,
        estimatedDuration: Int,
        exercises: List<TemplateExercise>,
        tags: List<String>
    ): Result<TrainingTemplate>

    /**
     * Update template
     */
    suspend fun updateTemplate(
        templateId: String,
        name: String? = null,
        description: String? = null,
        category: TemplateCategory? = null,
        difficulty: TemplateDifficulty? = null,
        estimatedDuration: Int? = null,
        exercises: List<TemplateExercise>? = null,
        tags: List<String>? = null
    ): Result<TrainingTemplate>

    /**
     * Delete template
     */
    suspend fun deleteTemplate(templateId: String): Result<Unit>

    /**
     * Assign template to client(s) or group(s) by creating trainings directly
     */
    suspend fun assignTemplate(
        templateId: String,
        trainerId: String,
        clientIds: List<String>?,
        groupIds: List<String>?,
        scheduledDate: Instant,
        notes: String?
    ): Result<List<Training>>

    /**
     * Create training from template
     *
     * [groupId] etiqueta el entrenamiento con el grupo por el que se asignó
     * (P-12). Es null cuando la asignación es directa a un cliente.
     */
    suspend fun createTrainingFromTemplate(
        templateId: String,
        clientId: String,
        scheduledDate: Instant,
        notes: String?,
        groupId: String? = null
    ): Result<Training>

    /**
     * Observe templates for real-time updates
     */
    fun observeTemplates(trainerId: String): Flow<Result<List<TrainingTemplate>>>
}
