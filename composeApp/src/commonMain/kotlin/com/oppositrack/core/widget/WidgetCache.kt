package com.oppositrack.core.widget

import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/**
 * Caché ligera que alimenta el widget de inicio (P-20).
 *
 * La escribe la app cuando Inicio carga el usuario y los entrenamientos; el
 * [AppWidgetProvider][android.appwidget.AppWidgetProvider] de Android la lee
 * sin red. La API pública no expone la librería de almacenamiento, así que el
 * proveedor del widget solo necesita este modelo.
 *
 * Todas las operaciones son tolerantes a fallos: si el almacén no está
 * disponible (tests, permisos, plataforma), se comportan como un no-op.
 */
class WidgetCache internal constructor(
    private val storeFactory: () -> WidgetKeyValueStore
) {
    constructor() : this(::platformWidgetStore)

    private val store: WidgetKeyValueStore by lazy(storeFactory)

    /** Devuelve null si nunca se ha escrito una instantánea. */
    fun load(): WidgetSnapshot? = runCatching {
        val updatedAtMillis = store.getLong(KEY_UPDATED_AT, 0L)
        if (updatedAtMillis <= 0L) return@runCatching null

        val examDate = store.getString(KEY_EXAM_DATE)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

        WidgetSnapshot(
            nextTrainingTitle = store.getString(KEY_TRAINING_TITLE)
                ?.takeIf { it.isNotBlank() },
            nextTrainingAt = store.getLong(KEY_TRAINING_AT, 0L)
                .takeIf { it > 0L }
                ?.let(Instant::fromEpochMilliseconds),
            currentStreak = store.getInt(KEY_STREAK, 0).coerceAtLeast(0),
            examDate = examDate,
            updatedAt = Instant.fromEpochMilliseconds(updatedAtMillis)
        )
    }.getOrNull()

    /**
     * Guarda la instantánea y devuelve true solo si el contenido visible
     * cambió. Así Inicio puede evitar refrescos y broadcasts redundantes.
     */
    fun save(snapshot: WidgetSnapshot): Boolean = runCatching {
        val current = load()
        if (current != null && current.contentEquals(snapshot)) return@runCatching false

        snapshot.nextTrainingTitle
            ?.takeIf { it.isNotBlank() }
            ?.let { store.putString(KEY_TRAINING_TITLE, it) }
            ?: store.remove(KEY_TRAINING_TITLE)

        snapshot.nextTrainingAt
            ?.let { store.putLong(KEY_TRAINING_AT, it.toEpochMilliseconds()) }
            ?: store.remove(KEY_TRAINING_AT)

        store.putInt(KEY_STREAK, snapshot.currentStreak.coerceAtLeast(0))

        snapshot.examDate
            ?.let { store.putString(KEY_EXAM_DATE, it.toString()) }
            ?: store.remove(KEY_EXAM_DATE)

        store.putLong(KEY_UPDATED_AT, snapshot.updatedAt.toEpochMilliseconds())
        true
    }.getOrDefault(false)

    /** Borra la caché (por ejemplo, al cerrar sesión). */
    fun clear() {
        runCatching {
            store.remove(KEY_TRAINING_TITLE)
            store.remove(KEY_TRAINING_AT)
            store.remove(KEY_STREAK)
            store.remove(KEY_EXAM_DATE)
            store.remove(KEY_UPDATED_AT)
        }
    }

    private companion object {
        const val KEY_TRAINING_TITLE = "widget.next_training.title"
        const val KEY_TRAINING_AT = "widget.next_training.at_millis"
        const val KEY_STREAK = "widget.streak"
        const val KEY_EXAM_DATE = "widget.exam_date"
        const val KEY_UPDATED_AT = "widget.updated_at_millis"
    }
}
