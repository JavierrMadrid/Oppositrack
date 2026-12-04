package com.oppositrack.core.widget

import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.domain.util.APP_TIME_ZONE
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Datos mínimos que el widget de inicio necesita para pintarse sin abrir la app.
 *
 * Se guardan en un almacén local ligero ([WidgetCache]) cuando Inicio carga o
 * recibe cambios. El widget nunca consulta Supabase: si la caché está vacía,
 * muestra una invitación a abrir la app.
 *
 * [updatedAt] permite distinguir "no hay caché" de "hay caché sin
 * entrenamiento próximo". No entra en [contentEquals]: escrituras repetidas
 * del mismo contenido no deben refrescar el widget ni lanzar broadcasts.
 */
data class WidgetSnapshot(
    val nextTrainingTitle: String? = null,
    val nextTrainingAt: Instant? = null,
    val currentStreak: Int = 0,
    val examDate: LocalDate? = null,
    val updatedAt: Instant = Clock.System.now()
) {
    val hasUpcomingTraining: Boolean
        get() = !nextTrainingTitle.isNullOrBlank() && nextTrainingAt != null

    /** Días que faltan para el examen; negativo si ya pasó, null si no hay fecha. */
    fun daysUntilExam(today: LocalDate): Int? = examDate?.let { exam ->
        (exam.toEpochDays() - today.toEpochDays()).toInt()
    }

    /** Compara solo lo que se pinta, no la marca de tiempo de la escritura. */
    fun contentEquals(other: WidgetSnapshot): Boolean =
        nextTrainingTitle == other.nextTrainingTitle &&
            nextTrainingAt == other.nextTrainingAt &&
            currentStreak == other.currentStreak &&
            examDate == other.examDate

    companion object {
        /**
         * Construye la instantánea a partir de los entrenamientos que Inicio ya
         * tiene cargados. El "próximo" es el primero no-nota, pendiente o en
         * curso, con fecha local de hoy o posterior.
         */
        fun fromTrainings(
            trainings: List<Training>,
            currentStreak: Int,
            examDate: LocalDate?,
            now: Instant = Clock.System.now(),
            zone: TimeZone = APP_TIME_ZONE
        ): WidgetSnapshot {
            val today = now.toLocalDateTime(zone).date
            val next = trainings
                .asSequence()
                .filter { it.trainingType != TrainingType.NOTE }
                .filter {
                    it.status == TrainingStatus.IN_PROGRESS ||
                        (
                            it.status == TrainingStatus.SCHEDULED &&
                                it.scheduledDate >= now
                            )
                }
                .minByOrNull { it.scheduledDate }

            return WidgetSnapshot(
                nextTrainingTitle = next?.title?.takeIf { it.isNotBlank() },
                nextTrainingAt = next?.scheduledDate,
                currentStreak = currentStreak.coerceAtLeast(0),
                examDate = examDate,
                updatedAt = now
            )
        }
    }
}

/**
 * Racha actual en días consecutivos con al menos un entrenamiento completado.
 *
 * Si hoy aún no se ha completado nada, la racha se cuenta desde ayer: así no
 * desaparece a primera hora de la mañana antes de entrenar. Las notas no
 * cuentan como entrenamiento.
 */
fun currentStreakDays(
    trainings: List<Training>,
    today: LocalDate,
    zone: TimeZone = APP_TIME_ZONE
): Int {
    val completedDays = trainings
        .asSequence()
        .filter { it.status == TrainingStatus.COMPLETED }
        .filter { it.trainingType != TrainingType.NOTE }
        .map { it.scheduledDate.toLocalDateTime(zone).date }
        .toSet()

    var day = if (today in completedDays) today else today.minus(1, DateTimeUnit.DAY)
    var streak = 0
    while (day in completedDays) {
        streak++
        day = day.minus(1, DateTimeUnit.DAY)
    }
    return streak
}
