# Plan de Migración de Caché

**Autor:** Claude
**Última actualización:** 2026-03-02
**Versión:** 2.0

---

## Estado Actual — Caché en Memoria (MVP)

### Dónde está implementada

La caché en memoria está activa en **5 puntos** del proyecto:

| Clase | TTL | Qué cachea | Invalidación |
|-------|-----|------------|--------------|
| `OppositionRepositoryImp` | 10 min | Lista de oposiciones con pruebas físicas | `invalidateCache()` |
| `TrainingRepositoryImp` | 1 min | Entrenamientos por cliente y estado | Auto en create/update/delete |
| `SupabaseAuthRepositoryImp` | 2 min | Perfil del usuario actual | `invalidateUserCache()` |
| `UserRepositoryImp` | 2 min | Perfiles individuales + lista de clientes del entrenador | Auto en update |
| `MonthlyCalendarViewModel` | 5 min | Colección de entrenamientos del calendario | `invalidateCache()` (companion) |

### Implementación actual (patrón común)

```kotlin
// Patrón que usan todos los repositorios
private var cachedData: List<T>? = null
private var lastFetchTime: Instant? = null
private val cacheValidityDuration = N.minutes

// En cada función de lectura:
val now = Clock.System.now()
if (cachedData != null && lastFetchTime != null) {
    if ((now - lastFetchTime!!) < cacheValidityDuration) {
        cacheMetrics.recordHit()
        return Result.success(cachedData!!)
    }
}
cacheMetrics.recordMiss()
// ...fetch de Supabase...
cachedData = freshData
lastFetchTime = now
```

### Métricas implementadas (`CacheMetrics`)

```kotlin
data class CacheMetrics(var hits: Long = 0, var misses: Long = 0) {
    val hitRate: Double get() = hits.toDouble() / (hits + misses)
    fun recordHit() { hits++ }
    fun recordMiss() { misses++ }
    fun reset() { hits = 0; misses = 0 }
}
```

### Ventajas actuales
- ✅ Implementación rápida y funcionando
- ✅ Mejora notable de rendimiento (evita queries repetidas)
- ✅ Métricas de hit/miss en todos los repositorios
- ✅ Carga en batch (N+1 prevention en `OppositionRepositoryImp`)
- ✅ Dependencia `multiplatform-settings` ya añadida al proyecto

### Limitaciones actuales
- ❌ No persiste entre reinicios de la app
- ❌ Se pierde al liberar memoria (proceso eliminado por el SO)
- ❌ No funciona en modo offline
- ❌ Cada repositorio tiene su propia implementación sin abstracción común

---

## Tecnología elegida: Multiplatform Settings

En lugar de Jetpack DataStore (solo Android), se usa la librería
**`com.russhwolf:multiplatform-settings-no-arg`** ya añadida como dependencia,
que funciona en **Android e iOS** de forma nativa:

- **Android** → `SharedPreferences` como backend
- **iOS** → `NSUserDefaults` como backend
- **API** → key-value tipado, síncrono, sin Context
- **Serialización** → objetos complejos via `kotlinx.serialization` + JSON

```toml
# gradle/libs.versions.toml
multiplatformSettings = "1.1.1"
multiplatform-settings = { module = "com.russhwolf:multiplatform-settings-no-arg", ... }
```

### Arquitectura objetivo

```
┌─────────────────────────────────────────┐
│         UI Layer (ViewModels)           │
└────────────────┬────────────────────────┘
                 │
┌────────────────▼────────────────────────┐
│    Repository Layer                     │
│  1. Consulta SettingsCache              │
│  2. Si válido → devuelve datos          │
│  3. Si expirado → fetch a Supabase      │
│  4. Actualiza SettingsCache             │
│  5. Si error red → devuelve cache       │  ← modo offline
└────────────────┬────────────────────────┘
                 │
        ┌────────┴────────┐
        │                 │
┌───────▼──────┐  ┌──────▼────────┐
│SettingsCache │  │   Supabase    │
│ (Persistente)│  │   (Remoto)    │
└──────────────┘  └───────────────┘
```

---

## Plan de Implementación por Fases

### ✅ Fase 1: Preparación (COMPLETADA)

- [x] Caché en memoria funcional en los 5 repositorios
- [x] `CacheMetrics` implementado
- [x] Dependencia `multiplatform-settings-no-arg` añadida al `build.gradle.kts`
- [x] Patrón de caché validado en producción

### 🔄 Fase 2: Infraestructura de Caché Persistente (EN CURSO)

Crear la abstracción común que usarán todos los repositorios.

**Archivos nuevos:**
- `composeApp/src/commonMain/.../cache/SettingsCache.kt`
- `composeApp/src/commonMain/.../cache/CacheEntry.kt`

```kotlin
// CacheEntry.kt — entrada con TTL serializable
@Serializable
data class CacheEntry<T>(
    val data: T,
    val cachedAtMs: Long   // System.currentTimeMillis()
) {
    fun isValid(ttlMs: Long): Boolean =
        System.currentTimeMillis() - cachedAtMs < ttlMs
}

// SettingsCache.kt — caché persistente multiplatforma
class SettingsCache(private val settings: Settings) {

    inline fun <reified T> get(key: String, ttlMs: Long): T? {
        val json = settings.getStringOrNull(key) ?: return null
        return try {
            val entry = Json.decodeFromString<CacheEntry<T>>(json)
            if (entry.isValid(ttlMs)) entry.data else null
        } catch (_: Exception) { null }
    }

    inline fun <reified T> put(key: String, value: T) {
        val entry = CacheEntry(data = value, cachedAtMs = System.currentTimeMillis())
        settings.putString(key, Json.encodeToString(entry))
    }

    fun invalidate(key: String) = settings.remove(key)
    fun invalidateAll()         = settings.clear()
}
```

**Registro en DI (`AppModule.kt`):**
```kotlin
single { Settings() }
single { SettingsCache(get()) }
```

### ⏳ Fase 3: Migración de Repositorios

Migrar los repositorios de uno en uno, **sin romper el funcionamiento actual**.
Estrategia: la caché persistente actúa como primera capa; la caché en memoria
permanece como segunda capa (más rápida para la misma sesión).

**Orden recomendado** (de menor a mayor frecuencia de cambio):

1. **`OppositionRepositoryImp`** — datos casi estáticos, TTL 10 min → 24 h
2. **`UserRepositoryImp`** — perfiles, TTL 2 min → 5 min
3. **`SupabaseAuthRepositoryImp`** — perfil propio, TTL 2 min → 5 min
4. **`TrainingRepositoryImp`** — entrenamientos, TTL 1 min → 2 min
5. **`MonthlyCalendarViewModel`** — mover la caché al repositorio

**Patrón de migración (ejemplo para OppositionRepository):**

```kotlin
class OppositionRepositoryImp(
    private val settingsCache: SettingsCache
) : OppositionRepository {

    private val cacheKey = "oppositions_list"
    private val cacheTtl = 24 * 60 * 60 * 1000L   // 24 horas

    // La caché en memoria sigue como capa L1 (rápida, misma sesión)
    private var memoryCache: List<Opposition>? = null
    private var memoryCacheTime: Instant? = null
    private val memoryTtl = 10.minutes

    override suspend fun getAllOppositions(): Result<List<Opposition>> {
        // L1: memoria (muy rápido)
        val now = Clock.System.now()
        memoryCacheTime?.let { t ->
            if (now - t < memoryTtl && memoryCache != null) {
                cacheMetrics.recordHit()
                return Result.success(memoryCache!!)
            }
        }

        // L2: disco (persistente, sobrevive reinicios)
        settingsCache.get<List<Opposition>>(cacheKey, cacheTtl)?.let { cached ->
            cacheMetrics.recordHit()
            memoryCache = cached      // Calentar L1
            memoryCacheTime = now
            return Result.success(cached)
        }

        // L3: red (Supabase)
        cacheMetrics.recordMiss()
        return try {
            val fresh = fetchFromSupabase()
            settingsCache.put(cacheKey, fresh)     // Actualizar L2
            memoryCache = fresh                    // Actualizar L1
            memoryCacheTime = now
            Result.success(fresh)
        } catch (e: Exception) {
            // Fallback offline: intentar L2 aunque esté expirado
            settingsCache.get<List<Opposition>>(cacheKey, Long.MAX_VALUE)
                ?.let { Result.success(it) }
                ?: Result.error(e, "Sin datos y sin conexión")
        }
    }
}
```

### ⏳ Fase 4: Datos a Cachear (Prioridad)

| Prioridad | Dato | Repository | TTL propuesto |
|-----------|------|------------|---------------|
| Alta | Oposiciones + pruebas físicas | `OppositionRepositoryImp` | 24 h |
| Alta | Perfil del usuario propio | `SupabaseAuthRepositoryImp` | 5 min |
| Alta | Lista de clientes (entrenador) | `UserRepositoryImp` | 5 min |
| Media | Entrenamientos del mes actual | `TrainingRepositoryImp` | 2 min |
| Media | Resultados de pruebas | `TestResultRepositoryImp` | 5 min |
| Baja | Plantillas del entrenador | `TrainingTemplateRepositoryImp` | 30 min |

### ⏳ Fase 5: QA y Estabilización

- [ ] Tests unitarios para `SettingsCache`
- [ ] Verificar que `invalidateCache()` borra también la caché persistente
- [ ] Verificar funcionamiento offline (modo avión + reabrir app)
- [ ] Medir tiempos de carga con y sin caché persistente
- [ ] Revisar consumo de espacio en disco

---

## Estrategias de Caché Disponibles

```kotlin
sealed class CacheStrategy {
    /** Devolver siempre la caché si existe (incluso expirada). */
    object CacheFirst : CacheStrategy()

    /** Intentar red primero; caché como fallback. */
    object NetworkFirst : CacheStrategy()

    /** Ignorar caché, siempre ir a la red. */
    object ForceRefresh : CacheStrategy()

    /** Caché válida durante el TTL indicado (estrategia actual). */
    data class TimeToLive(val ttlMs: Long) : CacheStrategy()
}
```

---

## Beneficios Esperados tras la Migración

### Rendimiento
- Cache hit rate esperado: **~80–90%**
- Reducción de queries a Supabase: **~70%**
- Tiempo de carga en arranque: **< 100 ms** (vs ~500 ms actuales)

### UX
- **Modo offline**: datos disponibles sin conexión
- **Arranque instantáneo**: datos del día anterior disponibles al instante
- **Menos spinners**: experiencia más fluida

### Costes operativos
- Ahorro estimado en Supabase: **~50% menos queries**

---

## Datos NO adecuados para caché persistente

Estos datos siempre deben ir a la red (cambios frecuentes o críticos):
- Invitaciones de entrenador (estado cambia rápido)
- Notificaciones (deben ser en tiempo real)
- Pagos / suscripciones

---

## Referencias

- [Multiplatform Settings](https://github.com/russhwolf/multiplatform-settings)
- [kotlinx.serialization](https://kotlinlang.org/docs/serialization.html)
- [Kotlin Multiplatform](https://www.jetbrains.com/kotlin-multiplatform/)
