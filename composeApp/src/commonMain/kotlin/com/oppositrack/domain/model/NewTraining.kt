package com.oppositrack.domain.model

import kotlin.time.Instant

/**
 * Datos de entrada para crear un entrenamiento en lote.
 *
 * Es un modelo de dominio (no un DTO) que agrupa los mismos campos que
 * [com.oppositrack.domain.repository.TrainingRepository.createTraining], pero
 * sin id, estado de sesión ni feedback: el repositorio genera el id, fuerza
 * [status] y deja vacíos RPE, check-in, comentarios, adjuntos y resultados.
 *
 * Se usa en P-12 para duplicar una semana completa de un grupo con una sola
 * llamada a [com.oppositrack.domain.repository.TrainingRepository.createTrainingsBatch].
 */
data class NewTraining(
    val clientId: String,
    val trainerId: String? = null,
    val groupId: String? = null,
    val trainingType: TrainingType,
    val title: String,
    val description: String? = null,
    val physicalTestId: String? = null,
    val templateId: String? = null,
    val difficulty: TemplateDifficulty? = null,
    val category: TemplateCategory? = null,
    val estimatedDuration: Int? = null,
    val scheduledDate: Instant,
    val exercises: List<TrainingExercise> = emptyList(),
    val color: String? = null,
    val simulationGroupId: String? = null,
    val status: TrainingStatus = TrainingStatus.SCHEDULED
)
