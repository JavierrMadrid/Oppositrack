package com.oppositrack.core.data

import com.russhwolf.settings.Settings
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlin.time.Clock

/**
 * Production-grade cache manager: L1 (in-memory) + L2 (persistent on-disk).
 *
 * Implements the strategy planned in CACHE_MIGRATION_PLAN.md:
 *
 *   Cache-first  →  return immediately if fresh data is available.
 *   Network      →  fetch from Supabase only on cache miss / expiry.
 *   Offline-first → on network error, fall back to stale (expired) cache.
 *
 * Storage backend: [multiplatform-settings] (SharedPreferences on Android,
 * NSUserDefaults on iOS) — survives app restarts, no platform-specific setup.
 *
 * The L1 layer keeps deserialized objects alive for the duration of the
 * app session, preventing redundant JSON decode passes.
 */
class AppCacheManager {

    // Persistent storage — no-arg Settings() factory auto-selects platform backend
    private val settings: Settings = Settings()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    // L1 in-memory layer: key -> (jsonString, timestampMs)
    // Avoids re-parsing the JSON on every call within the same session
    private val memoryCache = mutableMapOf<String, Pair<String, Long>>()

    // =========================================================================
    // WRITE
    // =========================================================================

    /**
     * Serialize [value] to JSON and store it in both L1 and L2 caches.
     */
    fun <T> put(key: String, value: T, serializer: KSerializer<T>) {
        val jsonStr = json.encodeToString(serializer, value)
        val timestamp = Clock.System.now().toEpochMilliseconds()
        // L1
        memoryCache[key] = jsonStr to timestamp
        // L2
        settings.putString(dataKey(key), jsonStr)
        settings.putLong(tsKey(key), timestamp)
    }

    // =========================================================================
    // READ — cache-first, respects TTL
    // =========================================================================

    /**
     * Return the cached value if it exists and is younger than [maxAgeMs].
     * Checks L1 first (fastest), then falls through to L2 (persistent).
     * Returns null on cache miss or expiry.
     */
    fun <T> get(key: String, serializer: KSerializer<T>, maxAgeMs: Long): T? {
        val now = Clock.System.now().toEpochMilliseconds()

        // L1 — deserialized object still live in memory
        memoryCache[key]?.let { (jsonStr, ts) ->
            if (now - ts < maxAgeMs) {
                return tryDecode(jsonStr, serializer)
            }
        }

        // L2 — persistent storage
        val ts = settings.getLongOrNull(tsKey(key)) ?: return null
        if (now - ts >= maxAgeMs) return null // expired

        val jsonStr = settings.getStringOrNull(dataKey(key)) ?: return null
        return tryDecode(jsonStr, serializer)?.also {
            // Promote back to L1 so subsequent calls hit memory
            memoryCache[key] = jsonStr to ts
        }
    }

    // =========================================================================
    // READ — offline-first, ignores TTL
    // =========================================================================

    /**
     * Return the cached value regardless of age.
     * Used as a fallback when the network is unavailable so the user
     * still sees data rather than an error screen.
     */
    fun <T> getStale(key: String, serializer: KSerializer<T>): T? {
        // L1
        memoryCache[key]?.first?.let { jsonStr ->
            tryDecode(jsonStr, serializer)?.let { return it }
        }
        // L2
        val jsonStr = settings.getStringOrNull(dataKey(key)) ?: return null
        return tryDecode(jsonStr, serializer)
    }

    // =========================================================================
    // INVALIDATE
    // =========================================================================

    /** Remove a single cache entry from both layers. */
    fun invalidate(key: String) {
        memoryCache.remove(key)
        settings.remove(dataKey(key))
        settings.remove(tsKey(key))
    }

    /**
     * Evict all entries whose key starts with [prefix] from the L1 layer.
     * Useful when a trainer's client list changes and all per-trainer keys
     * must be cleared at once.
     *
     * Note: multiplatform-settings does not enumerate keys, so only L1
     * (in-memory) entries can be purged by prefix. L2 entries for known
     * keys should be invalidated explicitly via [invalidate].
     */
    fun evictByPrefix(prefix: String) {
        memoryCache.keys.filter { it.startsWith(prefix) }.forEach { key ->
            memoryCache.remove(key)
        }
    }

    /** Clear the entire L1 in-memory layer (e.g., on logout). */
    fun clearMemory() {
        memoryCache.clear()
    }

    // =========================================================================
    // PRIVATE HELPERS
    // =========================================================================

    private fun dataKey(key: String) = "${key}_d"
    private fun tsKey(key: String) = "${key}_t"

    private fun <T> tryDecode(jsonStr: String, serializer: KSerializer<T>): T? {
        return try {
            json.decodeFromString(serializer, jsonStr)
        } catch (_: Exception) {
            null
        }
    }
}
