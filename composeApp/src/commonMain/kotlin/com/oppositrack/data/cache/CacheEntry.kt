package com.oppositrack.data.cache

import kotlinx.serialization.Serializable
import kotlin.time.Clock

/**
 * Contenedor serializable para cualquier dato que se quiera cachear con TTL.
 *
 * Se almacena en disco como JSON dentro de [SettingsCache].
 *
 * @param data       El dato a cachear (debe ser serializable).
 * @param cachedAtMs Timestamp de cuándo se guardó (ms desde epoch).
 */
@Serializable
data class CacheEntry<T>(
    val data: T,
    val cachedAtMs: Long
) {
    /**
     * Devuelve true si el dato sigue siendo válido según el TTL indicado.
     * @param ttlMs Tiempo de vida máximo en milisegundos.
     */
    fun isValid(ttlMs: Long): Boolean =
        Clock.System.now().toEpochMilliseconds() - cachedAtMs < ttlMs
}
