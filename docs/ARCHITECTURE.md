# 🏗️ Arquitectura de Oppositrack

**Actualizado**: 2026-02-25
**Versión**: 3.0
**Estado**: MVP completo, Post-MVP en curso

---

## 📋 Tabla de Contenidos

1. [Visión General](#visión-general)
2. [Stack Tecnológico](#stack-tecnológico)
3. [Arquitectura Clean Architecture](#arquitectura-clean-architecture)
4. [Capa de Dominio (Domain Layer)](#capa-de-dominio-domain-layer)
5. [Capa de Datos (Data Layer)](#capa-de-datos-data-layer)
6. [Capa de Presentación (Presentation Layer)](#capa-de-presentación-presentation-layer)
7. [Base de Datos (Supabase)](#base-de-datos-supabase)
8. [Patrones de Diseño](#patrones-de-diseño)
9. [Navegación](#navegación)
10. [Optimizaciones de Rendimiento](#optimizaciones-de-rendimiento)

---

## Visión General

Oppositrack es una aplicación móvil multiplataforma (Android/iOS) para la preparación de oposiciones físicas en España. Permite a entrenadores gestionar grupos de clientes, crear entrenamientos personalizados, registrar resultados de pruebas físicas y hacer seguimiento del progreso.

### Estado Actual (Feb 2026)

#### ✅ Módulo Cliente — COMPLETO
- Pantalla de inicio con entrenamiento del día, racha semanal y estadísticas
- Calendario mensual y semanal de entrenamientos
- Simulaciones de pruebas físicas con navegación a RecordResult
- Registro de resultados con criterios M/F por oposición
- Historial de resultados con filtros por prueba y período
- Estadísticas con gráficas de progreso y regresión lineal
- Historial completo de entrenamientos con paginación
- 10 oposiciones predefinidas (Policía, Bomberos, Guardia Civil, etc.)
- 40+ pruebas físicas con criterios aprobado/suspenso
- Perfil de usuario con avatar, datos personales y notificaciones

#### ✅ Módulo Entrenador — COMPLETO
- Pantalla de inicio con resumen de actividad
- Calendario con entrenamientos propios + de clientes
- Calendario mensual del entrenador
- Lista de clientes con búsqueda y filtros
- Detalle de cliente (Info, Pagos, Estadísticas)
- Historial de entrenamientos por cliente
- Historial de resultados de pruebas por cliente
- Gestión de plantillas de entrenamiento
- Creación de entrenamientos: libre, simulación de prueba, nota
- Simulaciones de prueba para grupos
- Asignación de entrenamientos a clientes individuales o grupos
- Notas en el calendario (visibles para el entrenador)

---

## Stack Tecnológico

### Core
- **Kotlin Multiplatform**: 2.3.0
- **Compose Multiplatform**: 1.10.0
- **Gradle**: 8.14.3

### Backend & Database
- **Supabase Kotlin SDK**: 3.3.0
  - Postgrest (database queries)
  - Auth (authentication)
  - Storage (file uploads)

### Arquitectura & UI
- **Navigation Compose**: 2.9.1 (type-safe navigation)
- **Koin**: 4.1.0 (Dependency Injection)
- **Ktor**: 3.0.2 (HTTP client)
- **kotlinx.serialization**: 1.7.3
- **kotlinx.datetime**: 0.6.1

### Plataformas
- **Android**: Min SDK 24, Target SDK 36
- **iOS**: Via Xcode project

---

## Arquitectura Clean Architecture

La aplicación sigue el patrón **Clean Architecture** con 3 capas bien definidas:

```
┌─────────────────────────────────────────────────┐
│         PRESENTATION LAYER (UI)                 │
│  - ViewModels (MVI Pattern)                     │
│  - Compose Screens                              │
│  - Navigation                                    │
└──────────────────┬──────────────────────────────┘
                   │ Uses
                   ▼
┌─────────────────────────────────────────────────┐
│         DOMAIN LAYER (Business Logic)           │
│  - Entities/Models                              │
│  - Use Cases                                     │
│  - Repository Interfaces                        │
└──────────────────┬──────────────────────────────┘
                   │ Implements
                   ▼
┌─────────────────────────────────────────────────┐
│         DATA LAYER (Data Access)                │
│  - Repository Implementations                   │
│  - DTOs & Mappers                               │
│  - Supabase Client                              │
└─────────────────────────────────────────────────┘
```

---

## Capa de Dominio (Domain Layer)

### 📦 Paquete: `com.oppositrack.domain`

### Entidades Principales

#### **Training**
```kotlin
data class Training(
    val id: String,
    val clientId: String,
    val trainerId: String?,        // null = auto-asignado por cliente
    val groupId: String?,          // null = individual
    val trainingType: TrainingType, // FREE, TRAINER_ASSIGNED, TEST_SIMULATION, NOTE
    val title: String,
    val description: String?,
    val scheduledDate: Instant,
    val status: TrainingStatus,    // SCHEDULED, COMPLETED, CANCELLED
    val exercises: List<TrainingExercise>,
    val comments: List<Comment>,
    val attachments: List<Attachment>,
    val physicalTestId: String?,   // Solo para TEST_SIMULATION
    val color: String?             // Solo para NOTE (hex color)
)
```

#### **PhysicalTest**
```kotlin
data class PhysicalTest(
    val id: String,
    val oppositionTypeId: String,
    val name: String,
    val description: String?,
    val measurementUnit: TestUnit, // TIME, DISTANCE, REPETITIONS, etc.
    val maleCriteria: TestCriteria,
    val femaleCriteria: TestCriteria
)
```

#### **TestResult**
```kotlin
data class TestResult(
    val id: String,
    val clientId: String,
    val physicalTestId: String,
    val trainingId: String?,
    val value: Double,
    val passed: Boolean,
    val gender: Gender,
    val recordedDate: Instant,
    val notes: String?
)
```

### Repository Interfaces

1. **AuthRepository** — Autenticación y registro
2. **OppositionRepository** — Oposiciones y pruebas físicas
   - `getPhysicalTestsByIds(ids)` — batch load para evitar N+1
3. **TrainingRepository** — CRUD entrenamientos
   - `getTrainingsForClients(clientIds)` — batch load para entrenador
   - `observeTrainingsForTrainer(trainerId)` — stream reactivo
4. **TestResultRepository** — Resultados y progreso
5. **UserRepository** — Perfil, suscripciones, imágenes
6. **GroupRepository** — Grupos y membresías

---

## Capa de Datos (Data Layer)

### Carga por lotes (Batch Loading) — Anti N+1

`TrainingRepositoryImp` usa `loadTrainingsWithDetailsBatch()` para cargar ejercicios, comentarios y adjuntos de múltiples entrenamientos con **3 queries paralelas** (IN clause) en lugar de N×3:

```kotlin
private suspend fun loadTrainingsWithDetailsBatch(
    trainingDataList: List<TrainingData>
): List<Training> = coroutineScope {
    val ids = trainingDataList.map { it.id }
    val exercisesDeferred = async {
        postgrest.from("training_exercises").select {
            filter { isIn("training_id", ids) }
        }.decodeList<TrainingExerciseData>()
    }
    val commentsDeferred = async { /* ... */ }
    val attachmentsDeferred = async { /* ... */ }
    // ... combinar resultados
}
```

### Cache Strategy

| Repositorio | TTL | Clave |
|------------|-----|-------|
| TrainingRepository | 1 min | `clientId:status` |
| UserRepository | 2 min | `userId` |
| OppositionRepository | 10 min | `oppositionId` |
| TrainerMonthlyCalendarViewModel | 5 min | — |
| MonthlyCalendarViewModel | 5 min | — |

### Flujo Reactivo

```
create/update/delete Training
        │
        ▼
emitTrainingUpdate() → _trainingUpdates.emit(...)
        │
        ▼
observeTrainings() / observeTrainingsForTrainer()
        │
        ▼
ViewModel.collectLatest → updateState {}
        │
        ▼
UI recompone automáticamente
```

---

## Capa de Presentación (Presentation Layer)

### Patrón MVI (Model-View-Intent)

```kotlin
abstract class BaseViewModel<State : UiState, Event : UiEvent> : ViewModel() {
    protected abstract fun initialState(): State
    abstract fun onEvent(event: Event)

    protected fun updateState(update: State.() -> State) {
        _state.value = _state.value.update()
    }

    protected suspend fun <T> Result<T>.handleResult(
        onSuccess: suspend (T) -> Unit,
        onError: suspend (Throwable, String?) -> Unit = { _, _ -> }
    )
}
```

### Pantallas Implementadas — Cliente

| Pantalla | ViewModel | Descripción |
|----------|-----------|-------------|
| HomeScreen | HomeViewModel | Inicio, entrenamiento del día, racha, stats |
| CalendarScreen | CalendarViewModel | Vista semanal, selección de día |
| MonthlyCalendarScreen | MonthlyCalendarViewModel | Vista mensual |
| TrainingDetailScreen | TrainingDetailViewModel | Detalle, completar, comentarios |
| CreateTrainingScreen | CreateTrainingViewModel | Crear entrenamientos libres |
| CreateTestSimulationScreen | CreateTestSimulationViewModel | Simulación de prueba |
| RecordResultScreen | RecordResultViewModel | Registrar resultado numérico |
| StatsScreen | StatsViewModel | Estadísticas con gráficas |
| ResultHistoryScreen | ResultHistoryViewModel | Historial paginado con filtros |
| TrainingHistoryScreen | TrainingHistoryViewModel | Historial paginado con búsqueda |
| ProfileScreen | ProfileViewModel | Perfil y configuración |
| SelectOppositionScreen | SelectOppositionViewModel | Selección de oposición |
| CreateNoteScreen | CreateNoteViewModel | Notas en el calendario |
| NoteDetailScreen | NoteDetailViewModel | Detalle de nota |

### Pantallas Implementadas — Entrenador

| Pantalla | ViewModel | Descripción |
|----------|-----------|-------------|
| CalendarScreenTrainer | TrainerCalendarViewModel | Calendario con clientes y propios |
| TrainerMonthlyCalendarScreen | TrainerMonthlyCalendarViewModel | Vista mensual del entrenador |
| ClientsScreen | ClientsViewModel | Lista de clientes |
| ClientDetailScreen | ClientDetailViewModel | Info + Pagos + Estadísticas del cliente |
| TrainingHistoryScreen | TrainingHistoryViewModel | Historial entrenamientos por cliente |
| ResultHistoryScreen | ResultHistoryViewModel | Historial resultados por cliente |
| TemplatesScreen | TemplatesViewModel | Lista de plantillas |
| TemplateDetailScreen | TemplateDetailViewModel | Detalle y uso de plantilla |
| CreateTrainerTrainingScreen | CreateTrainerTrainingViewModel | Crear entrenamiento asignado |
| CreateTestSimulationScreen | CreateTestSimulationViewModel | Simulación para cliente |
| CreateGroupTestSimulationScreen | CreateGroupTestSimulationViewModel | Simulación para grupo |

---

## Base de Datos (Supabase)

### Tablas

```sql
1. profiles               -- Perfiles (clientes y entrenadores)
2. opposition_types       -- 10 oposiciones predefinidas
3. physical_tests         -- ~40 pruebas físicas con criterios M/F
4. trainer_groups         -- Grupos de entrenadores
5. group_memberships      -- Relación cliente-grupo
6. training_templates     -- Plantillas de entrenamientos
7. trainings              -- Entrenamientos (tipo: FREE, TRAINER_ASSIGNED, TEST_SIMULATION, NOTE)
8. training_exercises     -- Ejercicios por entrenamiento
9. test_results           -- Resultados de pruebas físicas
10. comments              -- Comentarios en entrenamientos
11. training_attachments  -- Archivos adjuntos (imágenes, PDFs, vídeos)
12. trainer_invitations   -- Invitaciones de entrenadores
```

### Tipos de Entrenamiento (TrainingType)

| Tipo | Descripción | Creado por |
|------|-------------|------------|
| `FREE` | Entrenamiento libre | Cliente |
| `TRAINER_ASSIGNED` | Asignado por entrenador | Entrenador |
| `TEST_SIMULATION` | Simulación de prueba física | Cliente o Entrenador |
| `NOTE` | Nota en el calendario | Cliente o Entrenador |

### Row Level Security (RLS)

- Clientes ven sus propios datos
- Entrenadores ven datos de todos sus clientes (via `group_memberships`)
- `trainings`: entrenadores pueden ver entrenamientos donde `trainer_id = auth.uid()` O `client_id` pertenece a sus clientes
- Oposiciones y pruebas son públicas (read-only)

### Migraciones Aplicadas

| Fecha | Archivo | Descripción |
|-------|---------|-------------|
| 2026-02-06 | add-gender | Campo género en perfiles |
| 2026-02-06 | fix-test-results-rls | RLS para resultados de pruebas |
| 2026-02-10 | add-trainer-invitations | Sistema de invitaciones |
| 2026-02-15 | fix-trainer-view-clients-rls | Entrenador ve clientes propios |
| 2026-02-16 | fix-group-memberships-rls | RLS para membresías de grupos |
| 2026-02-16 | training-templates | Tablas de plantillas |
| 2026-02-17 | remove-target-value | Eliminación campo obsoleto |
| 2026-02-17 | add-trainer-assigned-type | Tipo TRAINER_ASSIGNED |
| 2026-02-18 | add-training-template-fields | Campos extra en plantillas |
| 2026-02-20 | decouple-exercises-from-physical-tests | Ejercicios desacoplados |
| 2026-02-20 | fix-rls-training-completion | RLS para completar entrenamientos |
| 2026-02-25 | add-note-type-and-color | Tipo NOTE y campo color |
| 2026-02-25 | fix-trainer-view-client-own-trainings | Entrenador ve entrenamientos propios del cliente |

---

## Patrones de Diseño

### 1. Repository + Batch Loading
```kotlin
// Antes (N+1): 1 query + N×3 queries
trainingsData.map { loadTrainingWithDetails(it) }

// Ahora (batch): 4 queries total, independientemente de N
loadTrainingsWithDetailsBatch(trainingsData)
```

### 2. Flujo reactivo con SharedFlow
```kotlin
private val _trainingUpdates = MutableSharedFlow<Pair<String, List<Training>>>(replay = 0)

override fun observeTrainings(clientId: String): Flow<Result<List<Training>>> =
    _trainingUpdates
        .filter { (id, _) -> id == clientId }
        .map { (_, trainings) -> Result.success(trainings) }
        .onStart { /* emit initial */ }
```

### 3. MVI unidireccional
```
User Action → Event → ViewModel.onEvent() → updateState() → UI recompose
```

### 4. Dependency Injection (Koin)
```kotlin
// Repositories: singleton
single<TrainingRepository> { TrainingRepositoryImp() }

// ViewModels: factory (se crean al navegar, se destruyen al salir)
viewModelOf(::HomeViewModel)

// ViewModels con params: parametrized factory
factory { (clientId: String) -> ClientDetailViewModel(clientId, get(), get()) }
```

---

## Navegación

### Type-Safe Navigation

```kotlin
sealed interface Screen {
    @Serializable data object Main : Screen
    @Serializable data class TrainingDetail(val id: String, val canEdit: Boolean) : Screen
    @Serializable data class RecordResult(
        val physicalTestId: String,
        val testName: String,
        val testUnit: String,
        val trainingId: String?
    ) : Screen
    @Serializable data class MonthlyCalendar(val year: Int, val month: Int) : Screen
    @Serializable data class TrainerMonthlyCalendar(val year: Int, val month: Int) : Screen
    // ... 30+ rutas definidas
}
```

### Estructura de Navegación

```
NavGraph
├── Splash
├── Login
├── Register
├── SelectOpposition
└── Main (BottomNav)
    ├── Cliente: Home, Calendar, Stats, Profile
    └── Entrenador: Home, Calendar, Clients, Templates, Stats, Profile
        └── → ClientDetail
            ├── → TrainingHistory
            └── → ResultHistory
        └── → CreateTrainerTraining
        └── → CreateTestSimulation (cliente o grupo)
        └── → TrainerMonthlyCalendar
```

---

## Optimizaciones de Rendimiento

### Batch Loading (Anti N+1)
- `loadTrainingsWithDetailsBatch`: 3 queries paralelas (exercises, comments, attachments)
- `getTrainingsForClients(clientIds)`: 1 query con `isIn("client_id", clientIds)`
- `getPhysicalTestsByIds(ids)`: 1 query con `isIn("id", ids)` para nombres de pruebas

### Cache Multinivel
- Cache en memoria con TTL por repositorio
- Invalidación automática en create/update/delete
- 5 min cache para vistas de calendario mensual

### Carga Paralela
```kotlin
coroutineScope {
    val trainerDeferred = async { getTrainingsForTrainer(trainerId) }
    val clientsDeferred = async { getTrainerClientsUseCase(trainerId) }
    // Ambas queries en paralelo
}
```

### Paginación
- `TrainingHistoryScreen`: 10 items por página, infinite scroll
- `ResultHistoryScreen`: 20 results por página con filtros

---

**Mantenido por**: Claude Code Agent
**Última revisión**: 2026-02-25
