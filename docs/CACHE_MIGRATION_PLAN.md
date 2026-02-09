# Plan de Migración de Caché para Producción

## Estado Actual (MVP)

### Implementación
- **Caché en memoria** en `OppositionRepositoryImp`
- **TTL**: 10 minutos
- **Scope**: Lista de oposiciones con sus pruebas físicas
- **Invalidación**: Manual vía `invalidateCache()`

### Ventajas MVP
- ✅ Implementación rápida
- ✅ Mejora inmediata de rendimiento
- ✅ Reduce queries a Supabase
- ✅ Sin dependencias adicionales

### Limitaciones MVP
- ❌ No persiste entre reinicios de app
- ❌ Se pierde al liberar memoria
- ❌ No funciona offline

---

## Plan de Producción: Jetpack DataStore

### ¿Por qué DataStore?

**Jetpack DataStore** es la solución recomendada por Google para almacenamiento de datos estructurados:

- **Tipado seguro** con Protocol Buffers o Preferences DataStore
- **Asíncrono** por diseño (usa Kotlin Coroutines y Flow)
- **Consistente** - garantiza integridad de datos
- **Migración automática** desde SharedPreferences
- **Multiplataforma** - soporta Android, iOS, Desktop (Kotlin Multiplatform)

### Arquitectura Propuesta

```
┌─────────────────────────────────────────┐
│         UI Layer (ViewModels)           │
└────────────────┬────────────────────────┘
                 │
┌────────────────▼────────────────────────┐
│    Repository Layer (con caché)         │
│  - Check DataStore primero              │
│  - Fallback a Supabase si no hay cache  │
│  - Actualiza DataStore con datos frescos│
└────────────────┬────────────────────────┘
                 │
        ┌────────┴────────┐
        │                 │
┌───────▼──────┐  ┌──────▼────────┐
│  DataStore   │  │   Supabase    │
│  (Local)     │  │   (Remote)    │
└──────────────┘  └───────────────┘
```

### Implementación por Fases

#### Fase 1: Setup y Configuración

```kotlin
// build.gradle.kts
dependencies {
    implementation("androidx.datastore:datastore-preferences:1.0.0")
    // o para Proto DataStore:
    implementation("androidx.datastore:datastore:1.0.0")
}
```

#### Fase 2: Definir Schema con Proto (Recomendado)

```protobuf
// oppositions_cache.proto
syntax = "proto3";

option java_package = "com.oppositrack.data.cache";
option java_multiple_files = true;

message OppositionsCache {
  repeated Opposition oppositions = 1;
  int64 last_updated = 2;
  int32 version = 3;
}

message Opposition {
  string id = 1;
  string name = 2;
  string description = 3;
  string category = 4;
  repeated PhysicalTest physical_tests = 5;
}

message PhysicalTest {
  string id = 1;
  string name = 2;
  string measurement_unit = 3;
  bytes passing_criteria_json = 4; // JSON serializado
}
```

#### Fase 3: Crear DataStore Manager

```kotlin
class OppositionsCacheManager(
    private val context: Context
) {
    private val dataStore: DataStore<OppositionsCache> = context.createDataStore(
        fileName = "oppositions_cache.pb",
        serializer = OppositionsCacheSerializer
    )

    /**
     * Read cached oppositions
     */
    suspend fun getCachedOppositions(): OppositionsCache? {
        return try {
            dataStore.data.first()
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Save oppositions to cache
     */
    suspend fun cacheOppositions(
        oppositions: List<Opposition>,
        timestamp: Long = System.currentTimeMillis()
    ) {
        dataStore.updateData { current ->
            current.toBuilder()
                .clearOppositions()
                .addAllOppositions(oppositions.map { it.toProto() })
                .setLastUpdated(timestamp)
                .setVersion(current.version + 1)
                .build()
        }
    }

    /**
     * Check if cache is valid
     */
    suspend fun isCacheValid(maxAgeMillis: Long = 10 * 60 * 1000): Boolean {
        val cache = getCachedOppositions() ?: return false
        val now = System.currentTimeMillis()
        return (now - cache.lastUpdated) < maxAgeMillis
    }

    /**
     * Clear cache
     */
    suspend fun clearCache() {
        dataStore.updateData { current ->
            current.toBuilder().clear().build()
        }
    }
}
```

#### Fase 4: Integrar en Repository

```kotlin
class OppositionRepositoryImp(
    private val cacheManager: OppositionsCacheManager
) : OppositionRepository {

    override suspend fun getAllOppositions(): Result<List<Opposition>> {
        return try {
            // 1. Check DataStore cache
            if (cacheManager.isCacheValid()) {
                val cached = cacheManager.getCachedOppositions()
                if (cached != null) {
                    println("[CACHE-DS] Returning cached oppositions")
                    return Result.success(cached.oppositionsList.map { it.toDomain() })
                }
            }

            // 2. Fetch from Supabase
            println("[CACHE-DS] Fetching fresh oppositions")
            val oppositionsData = postgrest
                .from("opposition_types")
                .select { ... }
                .decodeList<OppositionTypeData>()

            val oppositions = oppositionsData.map { it.toDomain() }
            val oppositionsWithTests = oppositions.map {
                loadPhysicalTestsForOpposition(it)
            }

            // 3. Update cache
            cacheManager.cacheOppositions(oppositionsWithTests)
            println("[CACHE-DS] Oppositions cached to DataStore")

            Result.success(oppositionsWithTests)
        } catch (e: Exception) {
            // 4. Fallback to cache even if expired (offline mode)
            val cached = cacheManager.getCachedOppositions()
            if (cached != null) {
                println("[CACHE-DS] Using expired cache due to network error")
                return Result.success(cached.oppositionsList.map { it.toDomain() })
            }
            Result.error(e, "Error al cargar oposiciones")
        }
    }
}
```

#### Fase 5: Background Sync con WorkManager

```kotlin
class OppositionsSyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            // Refresh cache in background
            val repository = get<OppositionRepository>() // Koin DI
            repository.getAllOppositions(forceRefresh = true)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        fun schedulePeriodicSync(context: Context) {
            val syncRequest = PeriodicWorkRequestBuilder<OppositionsSyncWorker>(
                repeatInterval = 1,
                repeatIntervalTimeUnit = TimeUnit.HOURS
            )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()

            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(
                    "opposition_sync",
                    ExistingPeriodicWorkPolicy.KEEP,
                    syncRequest
                )
        }
    }
}
```

### Datos a Cachear (Prioridad)

1. **Alta Prioridad**:
   - ✅ Lista de oposiciones con pruebas físicas
   - ✅ Perfil de usuario
   - ✅ Configuración de la app

2. **Media Prioridad**:
   - Entrenamientos del último mes
   - Resultados de pruebas (últimos 50)

3. **Baja Prioridad**:
   - Estadísticas calculadas
   - Gráficos pre-renderizados

### Estrategia de Invalidación

```kotlin
sealed class CacheStrategy {
    // Usar siempre el cache si está disponible
    object CacheFirst : CacheStrategy()

    // Intentar red primero, fallback a cache
    object NetworkFirst : CacheStrategy()

    // Forzar actualización desde red
    object ForceRefresh : CacheStrategy()

    // TTL-based (usado en MVP actual)
    data class TimeToLive(val maxAgeMinutes: Int = 10) : CacheStrategy()
}
```

### Métricas y Monitoreo

```kotlin
class CacheMetrics {
    var cacheHits: Long = 0
    var cacheMisses: Long = 0
    var cacheSize: Long = 0
    var lastSyncTime: Long = 0

    fun hitRate(): Double =
        if (cacheHits + cacheMisses == 0L) 0.0
        else cacheHits.toDouble() / (cacheHits + cacheMisses)
}
```

### Testing

```kotlin
@Test
fun `cache returns fresh data when valid`() = runTest {
    // Arrange
    val mockOppositions = listOf(...)
    cacheManager.cacheOppositions(mockOppositions)

    // Act
    val result = repository.getAllOppositions()

    // Assert
    assertTrue(result is Result.Success)
    assertEquals(mockOppositions, result.data)
    verify(exactly = 0) { supabaseClient.from(...) } // No network call
}

@Test
fun `cache fetches from network when expired`() = runTest {
    // Arrange
    val oldCache = OppositionsCache.newBuilder()
        .setLastUpdated(System.currentTimeMillis() - 20 * 60 * 1000) // 20 min ago
        .build()

    // Act
    val result = repository.getAllOppositions()

    // Assert
    assertTrue(result is Result.Success)
    verify(exactly = 1) { supabaseClient.from(...) } // Network call made
}
```

---

## Timeline de Migración

### Semana 1-2: Preparación
- [ ] Añadir dependencias de DataStore
- [ ] Definir schema Proto
- [ ] Crear OppositionsCacheManager
- [ ] Unit tests para cache manager

### Semana 3-4: Integración
- [ ] Migrar OppositionRepositoryImp
- [ ] Migrar UserRepository (perfil)
- [ ] Integration tests
- [ ] Performance benchmarking

### Semana 5: Background Sync
- [ ] Implementar WorkManager sync
- [ ] Añadir métricas de cache
- [ ] Testing de sincronización

### Semana 6: QA y Release
- [ ] Testing E2E
- [ ] Documentación
- [ ] Rollout gradual (beta → producción)

---

## Beneficios Esperados

### Performance
- **Cache hit rate esperado**: ~80-90%
- **Reducción de queries**: 70-80%
- **Tiempo de carga**: <100ms (vs ~500ms actual)

### UX
- **Modo offline**: Datos disponibles sin conexión
- **Startup rápido**: App lista inmediatamente
- **Menos spinners**: Experiencia más fluida

### Costos
- **Ahorro Supabase**: ~50-60% menos queries
- **Bandwidth**: Reducción de transferencia de datos
- **Escalabilidad**: Mejor con más usuarios

---

## Referencias

- [DataStore Documentation](https://developer.android.com/topic/libraries/architecture/datastore)
- [Protocol Buffers Guide](https://developers.google.com/protocol-buffers)
- [WorkManager Guide](https://developer.android.com/topic/libraries/architecture/workmanager)
- [Kotlin Multiplatform DataStore](https://github.com/russhwolf/multiplatform-settings)

---

**Autor**: Claude
**Fecha**: 2026-02-09
**Versión**: 1.0
