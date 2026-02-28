# Arquitectura de Oppositrack

**Actualizado**: 2026-02-28
**Versión**: 4.0
**Estado**: MVP completado | Post-MVP en curso

---

## Tabla de Contenidos

1. [Visión General](#visión-general)
2. [Stack Tecnológico](#stack-tecnológico)
3. [Clean Architecture](#clean-architecture)
4. [Capa de Dominio](#capa-de-dominio)
5. [Capa de Datos](#capa-de-datos)
6. [Capa de Presentación](#capa-de-presentación)
7. [Autenticación](#autenticación)
8. [Base de Datos](#base-de-datos-supabase)
9. [Patrones de Diseño](#patrones-de-diseño)
10. [Navegación](#navegación)
11. [Optimizaciones de Rendimiento](#optimizaciones-de-rendimiento)

---

## Visión General

Oppositrack es una aplicación móvil multiplataforma (Android/iOS) para la preparación de oposiciones físicas en España.

### Estado Actual (Feb 2026)

**Módulo Cliente** — COMPLETO: inicio, calendario semanal/mensual, simulaciones de prueba, registro de resultados, estadísticas con gráficas, historial paginado, perfil con foto de perfil.

**Módulo Entrenador** — COMPLETO: calendario propio + clientes, lista/detalle de clientes, plantillas, creación de entrenamientos asignados, simulaciones para grupos, notas.

---

## Stack Tecnológico

### Core
- **Kotlin Multiplatform**: 2.3.0
- **Compose Multiplatform**: 1.8.0
- **Gradle**: 8.11.2

### Backend & Database
- **Supabase Kotlin SDK**: 3.3.0
  - `postgrest-kt` — queries a la BD
  - `auth-kt` — autenticación email/password + Google OAuth2
  - `storage-kt` — imágenes de perfil
  - `compose-auth` — Google Sign-In nativo Android (Credential Manager)

### Arquitectura & UI
- **Navigation Compose**: 2.9.1 (type-safe navigation)
- **Koin**: 4.1.0 (Dependency Injection)
- **Ktor**: 3.0.3 (HTTP client)
- **kotlinx.serialization**: 1.8.0 / **kotlinx.datetime**: 0.6.1
- **Coil**: 3.0.4 (carga de imágenes asíncrona)

### Android específico (Google Sign-In)
- `androidx.credentials:credentials:1.3.0`
- `androidx.credentials:credentials-play-services-auth:1.3.0`
- `com.google.android.libraries.identity.googleid:googleid:1.1.1`

---

## Clean Architecture

```
┌─────────────────────────────────────────────────┐
│         PRESENTATION LAYER (UI)                 │
│  ViewModels (MVI) + Compose Screens + Nav       │
└──────────────────┬──────────────────────────────┘
                   │ Uses
                   ▼
┌─────────────────────────────────────────────────┐
│         DOMAIN LAYER (Business Logic)           │
│  Entities + Use Cases (22+) + Repo Interfaces   │
└──────────────────┬──────────────────────────────┘
                   │ Implements
                   ▼
┌─────────────────────────────────────────────────┐
│         DATA LAYER (Data Access)                │
│  Repository Implementations + DTOs + Supabase  │
└─────────────────────────────────────────────────┘
```

---

## Capa de Dominio

**Paquete**: `com.oppositrack.domain`

### Entidades Principales

```kotlin
data class User(
    val id: String, val email: String, val name: String,
    val role: UserRole,          // CLIENT | TRAINER
    val profileImageUrl: String?,
    val trainerId: String?,      // CLIENT: entrenador asignado
    val oppositionId: String?,   // CLIENT: oposición seleccionada
    val gender: Gender?,
    // ...
)

data class Training(
    val id: String,
    val trainingType: TrainingType, // FREE | TRAINER_ASSIGNED | TEST_SIMULATION | NOTE
    val status: TrainingStatus,     // SCHEDULED | COMPLETED | CANCELLED
    val color: String?,             // Solo NOTE
    // ...
)
```

### Repository Interfaces (9)

1. **AuthRepository** — login email/password, Google OAuth2, logout, registro
2. **UserRepository** — perfil, foto de perfil, observación reactiva
3. **TrainingRepository** — CRUD + batch loading anti-N+1
4. **TestResultRepository** — resultados y progreso
5. **OppositionRepository** — oposiciones y pruebas (caché 10 min)
6. **GroupRepository** — grupos y membresías
7. **TrainerInvitationRepository** — invitaciones
8. **NotificationRepository** — notificaciones
9. **TrainingTemplateRepository** — plantillas

### Use Cases (22+)

| Categoría | Use Cases |
|-----------|-----------|
| Auth | LoginUseCase, RegisterUseCase, GetCurrentUserUseCase, **SignInWithGoogleUseCase** |
| User | UpdateProfileUseCase, GetUserByIdUseCase, UpdateUserOppositionUseCase |
| Training | GetMyTrainingsUseCase, CreateTrainingUseCase, CompleteTrainingUseCase, DeleteTrainingUseCase, UpdateTrainingUseCase, AddCommentUseCase |
| Progress | RecordTestResultUseCase, GetHistoricalResultsUseCase, GetAllTestsProgressUseCase, GetProgressForTestUseCase |
| Trainer | GetTrainerClientsUseCase, CreateTrainerInvitationUseCase, JoinTrainerByCodeUseCase, UnlinkFromTrainerUseCase, RemoveClientUseCase |
| Group | CreateGroupUseCase, GetGroupMembersUseCase, AddClientToGroupUseCase, RemoveClientFromGroupUseCase, ... |
| Template | GetTrainerTemplatesUseCase, CreateTemplateUseCase, AssignTemplateUseCase, CreateTrainingFromTemplateUseCase, ... |

---

## Capa de Datos

### Batch Loading (Anti N+1)

`TrainingRepositoryImp` usa 3 queries paralelas en lugar de N×3:

```kotlin
private suspend fun loadTrainingsWithDetailsBatch(
    trainingDataList: List<TrainingData>
): List<Training> = coroutineScope {
    val ids = trainingDataList.map { it.id }
    val exercisesDeferred = async { postgrest.from("training_exercises").select { filter { isIn("training_id", ids) } }.decodeList() }
    val commentsDeferred  = async { /* ... */ }
    val attachmentsDeferred = async { /* ... */ }
    // combinar resultados
}
```

### Cache Strategy

| Repositorio | TTL |
|------------|-----|
| TrainingRepository | 1 min |
| UserRepository (auth) | 2 min |
| OppositionRepository | 10 min |
| Calendarios mensuales | 5 min |

---

## Capa de Presentación

### Patrón MVI

```
User Action → Event → ViewModel.onEvent() → updateState() → UI recompone
```

### Pantallas — Cliente (14)

LoginScreen, RegisterScreen, HomeScreen, CalendarScreen, MonthlyCalendarScreen,
TrainingDetailScreen, CreateTrainingScreen, CreateTestSimulationScreen,
RecordResultScreen, StatsScreen, ResultHistoryScreen, TrainingHistoryScreen,
ProfileScreen, EditProfileScreen, SelectOppositionScreen, CreateNoteScreen

### Pantallas — Entrenador (11)

TrainerCalendarScreen, TrainerMonthlyCalendarScreen, TrainerClientsScreen,
ClientDetailScreen, TrainingHistoryScreen (por cliente), ResultHistoryScreen (por cliente),
TemplatesScreen, TemplateDetailScreen, CreateTrainerTrainingScreen,
CreateGroupTestSimulationScreen, TrainerInfoScreen

---

## Autenticación

### Email / Password

```kotlin
// SupabaseAuthRepositoryImp.login()
auth.signInWith(Email) { this.email = email; this.password = password }
```

### Google OAuth2 (Android — Credential Manager)

```
Botón "Continuar con Google"
        │
        ▼
rememberGoogleSignInLauncher() [androidMain]
   compose-auth + Credential Manager → One Tap selector de cuenta
        │  NativeSignInResult.Success (sesión ya establecida)
        ▼
LoginEvent.GoogleSignInSucceeded → LoginViewModel
        │
        ▼
SignInWithGoogleUseCase → SupabaseAuthRepositoryImp.signInWithGoogle()
   Lee sesión. Si es primer login → crea perfil (rol CLIENT, avatar de Google)
        │
        ▼
loginSuccess = true → NavGraph navega a Main
```

**Plataforma iOS**: stub que muestra mensaje informativo hasta configurar pod `GoogleSignIn`.

### Configuración Supabase client (expect/actual)

```kotlin
// commonMain
expect fun SupabaseClientBuilder.installPlatformAuth()

// androidMain
actual fun SupabaseClientBuilder.installPlatformAuth() {
    install(ComposeAuth) { googleNativeAuth(serverClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID) }
}

// iosMain — no-op
actual fun SupabaseClientBuilder.installPlatformAuth() { }
```

---

## Base de Datos (Supabase)

### Tablas (12)

```
profiles, opposition_types, physical_tests, trainer_groups,
group_memberships, training_templates, trainings, training_exercises,
test_results, comments, training_attachments, trainer_invitations
```

### Storage

| Bucket | Acceso | Contenido |
|--------|--------|-----------|
| `profile-images` | Público (read), auth (write) | Fotos de perfil `<userId>.jpg`, 5 MB máx |

### Tipos de Entrenamiento

| Tipo | Creado por |
|------|-----------|
| `FREE` | Cliente |
| `TRAINER_ASSIGNED` | Entrenador |
| `TEST_SIMULATION` | Cliente o Entrenador |
| `NOTE` | Cliente o Entrenador |

---

## Patrones de Diseño

### 1. Repository + Batch Loading
```kotlin
// Antes (N+1)
trainingsData.map { loadTrainingWithDetails(it) }  // N×3 queries
// Ahora (batch)
loadTrainingsWithDetailsBatch(trainingsData)        // 3 queries
```

### 2. Flujo reactivo con SharedFlow
```kotlin
private val _trainingUpdates = MutableSharedFlow<Pair<String, List<Training>>>(replay = 0)
override fun observeTrainings(clientId: String): Flow<Result<List<Training>>> =
    _trainingUpdates.filter { (id, _) -> id == clientId }.map { ... }.onStart { /* emit initial */ }
```

### 3. MVI unidireccional
```
User Action → Event → ViewModel.onEvent() → updateState() → UI recompone
```

### 4. expect/actual para código multiplataforma
```kotlin
// commonMain
expect fun rememberImagePickerLauncher(onImagePicked: (ByteArray) -> Unit): () -> Unit
expect fun rememberGoogleSignInLauncher(onSuccess: () -> Unit, onError: (String) -> Unit): () -> Unit
expect fun SupabaseClientBuilder.installPlatformAuth()
// androidMain / iosMain: implementaciones específicas
```

### 5. Dependency Injection (Koin)
```kotlin
singleOf(::SupabaseAuthRepositoryImp) bind AuthRepository::class
singleOf(::SignInWithGoogleUseCase)
viewModelOf(::LoginViewModel)
```

---

## Navegación

### Estructura

```
NavGraph
├── Splash (comprueba sesión)
├── Login (email/password + Google)
├── Register
├── SelectOpposition
└── Main (BottomNav)
    ├── Cliente: Home, Calendar, Stats, Profile
    └── Entrenador: Home, Calendar, Clients, Templates, Profile
```

---

## Optimizaciones de Rendimiento

- **Batch Loading**: 3 queries paralelas (exercises, comments, attachments)
- **Cache Multinivel**: TTL por repositorio, invalidación automática
- **Carga Paralela**: `coroutineScope { async { } + async { } }`
- **Paginación**: 10/20 items por página con infinite scroll

---

**Mantenido por**: Claude Code Agent
**Última revisión**: 2026-02-28
