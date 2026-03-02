package com.oppositrack.data.cache

import com.russhwolf.settings.Settings
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlin.time.Clock

/**
 * Caché persistente multiplatforma basada en [Settings] (multiplatform-settings).
 *
 * - **Android**: usa SharedPreferences como backend
 * - **iOS**: usa NSUserDefaults como backend
 *
 * Los datos se serializan a JSON usando kotlinx.serialization.
 * Cada entrada incluye un timestamp para validar el TTL.
 *
 * ### Uso típico en un repositorio:
 * ```kotlin
 * // Leer (con TTL de 10 minutos)
 * val cached = settingsCache.get("my_key", serializer, ttlMs = 10 * 60_000L)
 *
 * // Escribir
 * settingsCache.put("my_key", data, serializer)
 *
 * // Invalidar una clave
 * settingsCache.invalidate("my_key")
 * ```
 *
 * @param settings Instancia de [Settings] inyectada por Koin.
 */
class SettingsCache(private val settings: Settings) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults    = true
    }

    /**
     * Lee un dato del caché si existe y está dentro del TTL.
     *
     * @param key    Clave única del dato.
     * @param serializer Serializador de kotlinx.serialization para el tipo [T].
     * @param ttlMs  Tiempo de vida máximo en milisegundos.
     * @return El dato cacheado o null si no existe / ha expirado.
     */
    fun <T> get(key: String, serializer: KSerializer<CacheEntry<T>>, ttlMs: Long): T? {
        val raw = settings.getStringOrNull(key) ?: return null
        return try {
            val entry = json.decodeFromString(serializer, raw)
            if (entry.isValid(ttlMs)) entry.data else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Escribe un dato en el caché con el timestamp actual.
     *
     * @param key        Clave única del dato.
     * @param value      Dato a cachear.
     * @param serializer Serializador de kotlinx.serialization para el tipo [T].
     */
    fun <T> put(key: String, value: T, serializer: KSerializer<CacheEntry<T>>) {
        val entry = CacheEntry(
            data       = value,
            cachedAtMs = Clock.System.now().toEpochMilliseconds()
        )
        settings.putString(key, json.encodeToString(serializer, entry))
    }

    /**
     * Intenta leer el caché ignorando el TTL (para fallback offline).
     * Devuelve el dato aunque esté expirado, o null si no existe.
     */
    fun <T> getExpired(key: String, serializer: KSerializer<CacheEntry<T>>): T? {
        val raw = settings.getStringOrNull(key) ?: return null
        return try {
            json.decodeFromString(serializer, raw).data
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Elimina una clave del caché.
     */
    fun invalidate(key: String) {
        settings.remove(key)
    }

    /**
     * Elimina todas las claves del caché.
     */
    fun invalidateAll() {
        settings.clear()
    }

    /**
     * Comprueba si una clave existe y está dentro del TTL.
     */
    fun <T> isValid(key: String, serializer: KSerializer<CacheEntry<T>>, ttlMs: Long): Boolean {
        val raw = settings.getStringOrNull(key) ?: return false
        return try {
            json.decodeFromString(serializer, raw).isValid(ttlMs)
        } catch (_: Exception) {
            false
        }
    }
}
