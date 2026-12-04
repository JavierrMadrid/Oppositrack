package com.oppositrack.presentation.widget

import com.oppositrack.core.widget.WidgetSnapshot
import com.oppositrack.domain.util.APP_TIME_ZONE
import com.oppositrack.presentation.util.formatExamDateShort
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Textos que pinta el widget de inicio. Se calculan en shared para que el
 * `RemoteViews` de Android solo tenga que asignarlos a sus TextView.
 */
data class HomeWidgetText(
    val appLabel: String,
    val streakLabel: String,
    val trainingTitle: String,
    val trainingWhen: String,
    val countdownLabel: String
)

/** Texto de la notificación local del recordatorio diario. */
data class ReminderContent(
    val title: String,
    val body: String
)

/**
 * Instantánea → textos del widget. Con [snapshot] null (app recién instalada)
 * devuelve un estado vacío accionable en lugar de textos en blanco.
 */
fun buildHomeWidgetText(
    snapshot: WidgetSnapshot?,
    today: LocalDate = Clock.System.now().toLocalDateTime(APP_TIME_ZONE).date
): HomeWidgetText {
    if (snapshot == null) {
        return HomeWidgetText(
            appLabel = "Oppositrack",
            streakLabel = "Sin racha aún",
            trainingTitle = "Abre Oppositrack",
            trainingWhen = "Tu próximo entrenamiento aparecerá aquí",
            countdownLabel = ""
        )
    }

    val streak = snapshot.currentStreak.coerceAtLeast(0)
    val examDays = snapshot.daysUntilExam(today)
    val training = snapshot.nextTrainingAt
        ?.takeIf { snapshot.hasUpcomingTraining }
        ?.let { at ->
            WidgetTrainingText(
                title = snapshot.nextTrainingTitle.orEmpty(),
                whenLabel = formatWidgetTrainingWhen(at, today)
            )
        }

    return HomeWidgetText(
        appLabel = "Oppositrack",
        streakLabel = when (streak) {
            0 -> "Sin racha aún"
            1 -> "Racha: 1 día"
            else -> "Racha: $streak días"
        },
        trainingTitle = training?.title ?: "Sin entrenamientos próximos",
        trainingWhen = training?.whenLabel.orEmpty(),
        countdownLabel = when {
            examDays == null -> "Añade tu fecha de examen"
            examDays > 1 -> "Faltan $examDays días para el examen"
            examDays == 1 -> "Falta 1 día para el examen"
            examDays == 0 -> "¡Hoy es el examen!"
            else -> "El examen ya pasó"
        }
    )
}

/**
 * "Hoy · 19:00", "Mañana · 19:00" o "5 dic 2026 · 19:00" en la zona de la app.
 */
fun formatWidgetTrainingWhen(
    at: Instant,
    today: LocalDate,
    zone: TimeZone = APP_TIME_ZONE
): String {
    val local = at.toLocalDateTime(zone)
    val dateLabel = when (local.date) {
        today -> "Hoy"
        today.plus(1, DateTimeUnit.DAY) -> "Mañana"
        else -> formatExamDateShort(local.date)
    }
    return "$dateLabel · ${formatTime(local)}"
}

/** Recordatorio diario: entrenamiento próximo y cuenta atrás del examen. */
fun buildReminderContent(
    snapshot: WidgetSnapshot?,
    today: LocalDate = Clock.System.now().toLocalDateTime(APP_TIME_ZONE).date
): ReminderContent? {
    if (snapshot == null) return null

    val sentences = mutableListOf<String>()
    val trainingAt = snapshot.nextTrainingAt
    val trainingTitle = snapshot.nextTrainingTitle?.takeIf { it.isNotBlank() }

    var trainingDay: LocalDate? = null
    if (snapshot.hasUpcomingTraining && trainingTitle != null && trainingAt != null) {
        trainingDay = trainingAt.toLocalDateTime(APP_TIME_ZONE).date
        when {
            trainingDay == today -> sentences += "Hoy tienes $trainingTitle"
            trainingDay == today.plus(1, DateTimeUnit.DAY) -> sentences += "Mañana tienes $trainingTitle"
            trainingDay > today ->
                sentences += "Tu próximo entrenamiento es $trainingTitle " +
                    "el ${formatExamDateShort(trainingDay)}"
        }
    }

    snapshot.daysUntilExam(today)?.let { days ->
        when {
            days > 1 -> sentences += "Te quedan $days días para el examen"
            days == 1 -> sentences += "Te queda 1 día para el examen"
            days == 0 -> sentences += "¡Hoy es el examen!"
        }
    }

    if (sentences.isEmpty()) return null

    val title = when (trainingDay) {
        today -> "Entrenamiento de hoy"
        today.plus(1, DateTimeUnit.DAY) -> "Entrenamiento de mañana"
        // Un entrenamiento ya pasado no se anuncia; si hay fecha de examen, el
        // aviso habla solo de la cuenta atrás.
        else -> "Oppositrack"
    }

    return ReminderContent(
        title = title,
        body = sentences.joinToString(". ") + "."
    )
}

private data class WidgetTrainingText(
    val title: String,
    val whenLabel: String
)

private fun formatTime(local: LocalDateTime): String =
    "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
