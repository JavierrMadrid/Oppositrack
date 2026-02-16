# 🏗️ Arquitectura de Oppositrack

**Actualizado**: 2026-02-10
**Versión**: 2.1
**Estado**: Backend 100% completado, UI Cliente 80% completado, UI Entrenador 0% (en desarrollo)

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

---

## Visión General

Oppositrack es una aplicación móvil multiplataforma (Android/iOS) para la preparación de oposiciones físicas en España. Permite a entrenadores gestionar grupos de clientes, crear entrenamientos personalizados, registrar resultados de pruebas físicas y hacer seguimiento del progreso.

### Características Principales

#### Módulo Cliente (80% completado)
- ✅ Gestión de entrenamientos personalizados
- ✅ Seguimiento de progreso y resultados
- ✅ 10 oposiciones predefinidas (Policía, Bomberos, Guardia Civil, etc.)
- ✅ Registro de pruebas físicas con 40+ tests predefinidos
- ✅ Estadísticas y tendencias de progreso con regresión lineal
- ✅ Sistema de comentarios en entrenamientos
- ✅ Upload de archivos adjuntos (imágenes, videos, PDFs)
- ✅ Cache inteligente (2 min User, 1 min Training, 10 min Opposition)
- ✅ Carga paralela de datos para optimización de rendimiento

#### Módulo Entrenador (En desarrollo - Fase 1)
- 🔄 Sistema de grupos para entrenadores
- 🔄 Invitación de clientes por email
- 🔄 Calendario con entrenamientos de todos los clientes
- 🔄 Listado de clientes con filtros
- 🔄 Detalle de cliente con estadísticas individuales
- ⏳ Sistema de plantillas de entrenamientos (Fase 2)
- ⏳ Asignación de entrenamientos a clientes/grupos (Fase 2)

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

### Testing
- **Kotlin Test**: Included
- **Fake Repositories**: In-memory implementations (0 DB cost)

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

### Ventajas de esta Arquitectura
- ✅ **Testabilidad**: Cada capa se puede testear independientemente
- ✅ **Mantenibilidad**: Cambios en una capa no afectan a las demás
- ✅ **Escalabilidad**: Fácil agregar nuevas features
- ✅ **Separación de Responsabilidades**: Cada capa tiene una función clara

---

## Capa de Dominio (Domain Layer)

### 📦 Paquete: `com.oppositrack.domain`

La capa de dominio contiene la lógica de negocio pura, independiente de frameworks.

### Entidades Principales (5)

#### 1. **User**
```kotlin
data class User(
    val id: String,
    val email: String,
    val name: String,
    val role: UserRole,                    // CLIENT o TRAINER
    val subscriptionType: SubscriptionType, // FREE, TRAINER_BASIC, TRAINER_PRO
    val profileImageUrl: String?,
    val phoneNumber: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
    val subscriptionExpiresAt: Instant?
)
```

#### 2. **Opposition** (Oposiciones y Pruebas Físicas)
```kotlin
data class OppositionType(
    val id: String,
    val name: String,
    val description: String?,
    val category: OppositionCategory,  // SECURITY_FORCES, FIREFIGHTERS, etc.
    val imageUrl: String?,
    val requirements: String?,
    val active: Boolean
)

data class PhysicalTest(
    val id: String,
    val oppositionTypeId: String,
    val name: String,
    val description: String,
    val unit: String,                  // "segundos", "metros", "repeticiones"
    val orderIndex: Int,
    val isEliminatory: Boolean,
    val maleCriteria: TestCriteria,
    val femaleCriteria: TestCriteria
)
```

#### 3. **Training** (Entrenamientos y Ejercicios)
```kotlin
data class Training(
    val id: String,
    val clientId: String,
    val trainerId: String?,
    val groupId: String?,
    val title: String,
    val description: String?,
    val scheduledDate: Instant,
    val status: TrainingStatus,        // SCHEDULED, IN_PROGRESS, COMPLETED, etc.
    val exercises: List<TrainingExercise>,
    val comments: List<Comment>,
    val attachments: List<Attachment>,
    val createdAt: Instant,
    val updatedAt: Instant,
    val completedAt: Instant?
)
```

#### 4. **TestResult** (Resultados y Progreso)
```kotlin
data class TestResult(
    val id: String,
    val clientId: String,
    val physicalTestId: String,
    val trainingId: String?,
    val value: Double,
    val passed: Boolean,
    val recordedDate: Instant,
    val notes: String?,
    val createdAt: Instant
)

data class ClientProgress(
    val clientId: String,
    val physicalTestId: String?,
    val oppositionTypeId: String?,
    val totalResults: Int,
    val passedResults: Int,
    val bestValue: Double?,
    val averageValue: Double,
    val trend: ProgressTrend,          // IMPROVING, STABLE, DECLINING
    val lastResult: TestResult?,
    val statistics: ProgressStatistics
)
```

#### 5. **Group** (Grupos de Entrenamiento)
```kotlin
data class TrainerGroup(
    val id: String,
    val trainerId: String,
    val name: String,
    val description: String?,
    val invitationCode: String,        // 6 caracteres únicos
    val maxMembers: Int?,
    val oppositionTypeId: String?,
    val isActive: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant
)

data class GroupMembership(
    val id: String,
    val groupId: String,
    val clientId: String,
    val oppositionTypeId: String?,
    val role: GroupRole,               // MEMBER, ADMIN
    val status: MembershipStatus,      // ACTIVE, INACTIVE, REMOVED
    val joinedAt: Instant,
    val leftAt: Instant?
)
```

### Repository Interfaces (6)

#### Estado: ✅ TODOS IMPLEMENTADOS

1. **AuthRepository** - Autenticación y registro
2. **OppositionRepository** - Oposiciones y pruebas físicas (solo lectura)
3. **TrainingRepository** - CRUD entrenamientos, ejercicios, comentarios, adjuntos
4. **TestResultRepository** - Registro de resultados, cálculo de progreso y tendencias
5. **UserRepository** - Gestión de perfil, suscripciones, upload de imágenes
6. **GroupRepository** - Gestión de grupos, membresías, códigos de invitación

### Use Cases (21)

#### Estado: ✅ TODOS IMPLEMENTADOS

**Auth (3):**
- `LoginUseCase`
- `RegisterUseCase`
- `GetCurrentUserUseCase`

**Opposition (5):**
- `GetAllOppositionsUseCase`
- `GetOppositionByIdUseCase`
- `SearchOppositionsUseCase`
- `GetPhysicalTestsForOppositionUseCase`
- `GetPhysicalTestByIdUseCase`

**Training (6):**
- `GetMyTrainingsUseCase`
- `CreateTrainingUseCase`
- `GetTrainingDetailUseCase`
- `CompleteTrainingUseCase`
- `AddCommentUseCase`
- `UpdateTrainingUseCase`

**Progress (4):**
- `RecordTestResultUseCase`
- `GetMyProgressUseCase`
- `GetProgressForTestUseCase`
- `GetHistoricalResultsUseCase`

**Group (2):**
- `JoinGroupByCodeUseCase`
- `GetMyGroupsUseCase`

#### Patrón de Use Case
```kotlin
abstract class ParamsUseCase<in Params, out T>(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default
) {
    suspend operator fun invoke(params: Params): Result<T> = withContext(dispatcher) {
        execute(params)
    }

    protected abstract suspend fun execute(params: Params): Result<T>
}
```

---

## Capa de Datos (Data Layer)

### 📦 Paquete: `com.oppositrack.data`

### Repositories Implementados (6)

Todos los repositorios siguen el patrón:
- DTOs para serialización con Supabase
- Mappers DTO → Domain
- Manejo de errores con `Result<T>`
- Queries optimizadas con Postgrest

#### Ejemplo: TrainingRepositoryImp
```kotlin
class TrainingRepositoryImp : TrainingRepository {
    private val supabase = SupabaseClientProvider.client
    private val postgrest = supabase.postgrest

    override suspend fun createTraining(...): Result<Training> {
        return try {
            val dto = TrainingInsert(...)
            val created = postgrest.from("trainings")
                .insert(dto)
                .decodeSingle<TrainingData>()
            Result.success(created.toDomain())
        } catch (e: Exception) {
            Result.error(e, "Error al crear entrenamiento")
        }
    }
}
```

### DTOs y Mappers

Cada entidad tiene:
- **Data class DTO** con `@SerialName` para mapeo con BD
- **Insert DTO** para inserciones (sin ID)
- **Mapper** `toDomain()` para conversión DTO → Domain

### SupabaseClient Provider

```kotlin
object SupabaseClientProvider {
    val client: SupabaseClient by lazy {
        createSupabaseClient(
            supabaseUrl = BuildKonfig.SUPABASE_URL,
            supabaseKey = BuildKonfig.SUPABASE_ANON_KEY
        ) {
            install(Postgrest)
            install(Auth)
            install(Storage)
        }
    }
}
```

---

## Capa de Presentación (Presentation Layer)

### 📦 Paquete: `com.oppositrack.presentation`

### Patrón MVI (Model-View-Intent)

Todos los ViewModels siguen el patrón MVI:

```kotlin
// State: UI state immutable
data class LoginState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val loginSuccess: Boolean = false,
    val errorMessage: String? = null
) : UiState

// Events: User intents
sealed class LoginEvent : UiEvent {
    data class EmailChanged(val email: String) : LoginEvent()
    data class PasswordChanged(val password: String) : LoginEvent()
    data object LoginClicked : LoginEvent()
}

// ViewModel
class LoginViewModel(
    private val loginUseCase: LoginUseCase
) : BaseViewModel<LoginState, LoginEvent>() {

    override fun initialState() = LoginState()

    override fun onEvent(event: LoginEvent) {
        when (event) {
            is LoginEvent.EmailChanged -> updateState {
                copy(email = event.email)
            }
            is LoginEvent.LoginClicked -> login()
        }
    }
}
```

### Screens Implementadas

#### ✅ Completadas:
1. **LoginScreen** - Autenticación
2. **RegisterScreen** - Registro de usuarios
3. **HomeScreen** - Pantalla principal
4. **ClientDashboardScreen** - Dashboard del cliente ⭐ **NUEVO**
   - Próximos entrenamientos (top 5)
   - Progreso general
   - Acciones rápidas
   - Navegación a detalles

#### ⏳ Pendientes:
5. **TrainingsListScreen** - Lista completa de entrenamientos
6. **TrainingDetailScreen** - Detalle y completar entrenamiento
7. **RecordResultScreen** - Registrar resultados
8. **ProgressScreen** - Gráficos y evolución
9. **GroupsScreen** - Gestión de grupos

---

## Base de Datos (Supabase)

### Tablas (11)

```sql
1. profiles              -- Perfiles de usuario
2. opposition_types      -- 10 oposiciones predefinidas
3. physical_tests        -- ~40 pruebas físicas
4. trainer_groups        -- Grupos de entrenadores
5. group_memberships     -- Relación cliente-grupo
6. trainings             -- Entrenamientos programados
7. training_exercises    -- Ejercicios por entrenamiento
8. test_results          -- Resultados de pruebas
9. comments              -- Comentarios en entrenamientos
10. attachments          -- Archivos adjuntos
11. notifications        -- Notificaciones (futuro)
```

### Row Level Security (RLS)

Todas las tablas tienen políticas RLS:
- Usuarios solo ven sus propios datos
- Entrenadores ven datos de sus clientes
- Oposiciones y pruebas son públicas (read-only)

---

## Patrones de Diseño

### 1. **Repository Pattern**
- Abstracción del acceso a datos
- Interfaces en Domain, implementaciones en Data

### 2. **Use Case Pattern**
- Cada acción del usuario = 1 Use Case
- Lógica de negocio encapsulada

### 3. **MVI Pattern**
- State unidireccional
- Events para intents del usuario
- Reactive UI con StateFlow

### 4. **Dependency Injection (Koin)**
```kotlin
val dataModule = module {
    singleOf(::TrainingRepositoryImp) bind TrainingRepository::class
}

val domainModule = module {
    singleOf(::GetMyTrainingsUseCase)
}

val presentationModule = module {
    viewModelOf(::ClientDashboardViewModel)
}
```

### 5. **Result Wrapper**
```kotlin
sealed class Result<out T> {
    data class Success<T>(val data: T) : Result<T>()
    data class Error(val exception: Throwable, val message: String?) : Result<Nothing>()
}
```

### 6. **Fake Repositories (Testing)**
- Implementaciones in-memory
- 0 costo de BD
- 29 tests funcionando

---

## Navegación

### Type-Safe Navigation con kotlinx.serialization

```kotlin
sealed interface Screen {
    @Serializable data object Login : Screen
    @Serializable data object ClientDashboard : Screen
    @Serializable data class TrainingDetail(val id: String) : Screen
}

// Navegación
navController.navigate(Screen.TrainingDetail(trainingId))
```

### Rutas Definidas (10)
- Login
- Register
- Home
- ClientDashboard ⭐
- TrainingsList ⭐
- TrainingDetail
- RecordResult ⭐
- Progress
- Groups
- Profile

---

## Convenciones de Código

### Nomenclatura
- **Packages**: `com.oppositrack.*`
- **Classes**: PascalCase
- **Functions**: camelCase
- **Use Cases**: `[Verbo][Recurso]UseCase`
- **ViewModels**: `[Pantalla]ViewModel`
- **Repositories**: `[Recurso]Repository` + `[Recurso]RepositoryImp`

### Estructura de Archivos
```
composeApp/src/commonMain/kotlin/com/oppositrack/
├── core/
│   ├── data/         -- SupabaseClient, base classes
│   ├── domain/       -- BaseUseCase
│   ├── presentation/ -- BaseViewModel, UiState, UiEvent
│   └── util/         -- Result, extensions
├── data/
│   └── repository/   -- Repository implementations
├── domain/
│   ├── model/        -- Entities
│   ├── repository/   -- Repository interfaces
│   └── usecase/      -- Use Cases
└── presentation/
    ├── auth/         -- Login, Register
    ├── dashboard/    -- ClientDashboard
    ├── home/         -- Home
    └── navigation/   -- NavGraph, Screen
```

---

## Métricas del Proyecto

### Backend Layer: ✅ 100%
- 6/6 Repositories implementados
- 21/21 Use Cases implementados
- 29 tests funcionando (0 costo BD)

### UI Layer: 🔄 20%
- 4/9 Screens completadas

### MVP Total: **~77% completado**

---

**Próxima actualización**: Cuando se complete TrainingsListScreen
**Mantenido por**: Claude Code Agent
**Última revisión**: 2026-02-04
