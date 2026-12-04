package com.oppositrack.data.repository.fake

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.TemplateExercise
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingTemplate
import com.oppositrack.domain.repository.TrainingTemplateRepository
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Fake in-memory minimo de TrainingTemplateRepository.
 *
 * Solo implementa de verdad la lectura que necesitan los tests de P-09
 * (plantillas de un entrenador). El resto devuelve un error de "no soportado"
 * para que una dependencia accidental se note en test.
 */
class FakeTrainingTemplateRepository : TrainingTemplateRepository {

    private val templates = mutableListOf<TrainingTemplate>()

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
    ): Result<List<Training>> = unsupported()

    override suspend fun createTrainingFromTemplate(
        templateId: String,
        clientId: String,
        scheduledDate: Instant,
        notes: String?
    ): Result<Training> = unsupported()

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
    }
}
