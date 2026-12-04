package com.oppositrack.core.widget

import com.oppositrack.domain.util.APP_TIME_ZONE
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Ajuste del recordatorio diario local (P-20).
 *
 * Es una preferencia del dispositivo, no del perfil: se guarda junto a la
 * caché del widget y el worker la lee en segundo plano.
 */
data class TrainingReminderSettings(
    val enabled: Boolean = false,
    val hour: Int = DEFAULT_HOUR,
    val minute: Int = DEFAULT_MINUTE
) {
    /** Normaliza valores fuera de rango (hora 0-23, minuto 0-59). */
    fun sanitized(): TrainingReminderSettings = copy(
        hour = hour.coerceIn(0, 23),
        minute = minute.coerceIn(0, 59)
    )

    /** Hora lista para pintar: "19:00". */
    val formattedTime: String
        get() = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

    companion object {
        const val DEFAULT_HOUR = 19
        const val DEFAULT_MINUTE = 0
    }
}

/**
 * Almacén del ajuste de recordatorio. Comparte el mismo almacén local que el
 * widget para que el worker y la UI lean siempre lo mismo.
 */
class TrainingReminderStore internal constructor(
    private val storeFactory: () -> WidgetKeyValueStore
) {
    constructor() : this(::platformWidgetStore)

    private val store: WidgetKeyValueStore by lazy(storeFactory)

    fun load(): TrainingReminderSettings = runCatching {
        TrainingReminderSettings(
            enabled = store.getBoolean(KEY_ENABLED, false),
            hour = store.getInt(KEY_HOUR, TrainingReminderSettings.DEFAULT_HOUR),
            minute = store.getInt(KEY_MINUTE, TrainingReminderSettings.DEFAULT_MINUTE)
        ).sanitized()
    }.getOrDefault(TrainingReminderSettings())

    fun save(settings: TrainingReminderSettings) {
        val safe = settings.sanitized()
        runCatching {
            store.putBoolean(KEY_ENABLED, safe.enabled)
            store.putInt(KEY_HOUR, safe.hour)
            store.putInt(KEY_MINUTE, safe.minute)
        }
    }

    private companion object {
        const val KEY_ENABLED = "reminder.training.enabled"
        const val KEY_HOUR = "reminder.training.hour"
        const val KEY_MINUTE = "reminder.training.minute"
    }
}

/**
 * Punto único que usa la UI: guarda el ajuste y avisa a la plataforma para
 * programar o cancelar el worker. [syncSchedule] se inyecta en tests.
 */
class TrainingReminderManager(
    private val store: TrainingReminderStore = TrainingReminderStore(),
    private val syncSchedule: () -> Unit = ::syncReminderSchedule
) {
    fun load(): TrainingReminderSettings = store.load()

    /** Guarda y devuelve el ajuste ya normalizado. */
    fun save(settings: TrainingReminderSettings): TrainingReminderSettings {
        val safe = settings.sanitized()
        store.save(safe)
        runCatching { syncSchedule() }
        return safe
    }
}

/**
 * Milisegundos hasta la próxima ocurrencia de la hora elegida.
 *
 * Si hoy ya pasó esa hora (o es exactamente ahora), se programa para mañana.
 * Es lógica pura para poder probar el horario sin WorkManager ni reloj real.
 */
fun delayUntilNextReminderMillis(
    settings: TrainingReminderSettings,
    now: Instant = Clock.System.now(),
    zone: TimeZone = APP_TIME_ZONE
): Long {
    val safe = settings.sanitized()
    val nowLocal = now.toLocalDateTime(zone)
    var targetDate = nowLocal.date
    var target = LocalDateTime(targetDate, LocalTime(safe.hour, safe.minute))
    if (target <= nowLocal) {
        targetDate = targetDate.plus(1, DateTimeUnit.DAY)
        target = LocalDateTime(targetDate, LocalTime(safe.hour, safe.minute))
    }
    return (target.toInstant(zone) - now).inWholeMilliseconds.coerceAtLeast(0L)
}
